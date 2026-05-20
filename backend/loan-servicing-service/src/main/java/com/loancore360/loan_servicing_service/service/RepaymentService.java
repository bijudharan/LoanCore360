package com.loancore360.loan_servicing_service.service;

import com.loancore360.loan_servicing_service.client.GlLedgerClient;
import com.loancore360.loan_servicing_service.client.LoanAccountClient;
import com.loancore360.loan_servicing_service.client.NotificationClient;
import com.loancore360.loan_servicing_service.dto.*;
import com.loancore360.loan_servicing_service.entity.Repayment;
import com.loancore360.loan_servicing_service.entity.RepaymentSchedule;
import com.loancore360.loan_servicing_service.enums.RepaymentComponent;
import com.loancore360.loan_servicing_service.enums.RepaymentStatus;
import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import com.loancore360.loan_servicing_service.exception.ResourceNotFoundException;
import com.loancore360.loan_servicing_service.repository.RepaymentRepository;
import com.loancore360.loan_servicing_service.repository.RepaymentScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RepaymentService {

    private final RepaymentRepository repaymentRepository;
    private final RepaymentScheduleRepository scheduleRepository;
    private final GlLedgerClient glLedgerClient;
    private final LoanAccountClient loanAccountClient;
    private final NotificationClient notificationClient;

    @Transactional
    public RepaymentResponse recordRepayment(RepaymentRequest request) {

        validateLoanAccount(request.getLoanAccountId());

        Repayment repayment = Repayment.builder()
                .loanAccountId(request.getLoanAccountId())
                .paidDate(request.getPaidDate())
                .amount(request.getAmount())
                .mode(request.getMode())
                .component(request.getComponent())
                .status(RepaymentStatus.SUCCESS)
                .build();

        Repayment saved = repaymentRepository.save(repayment);

        if (request.getComponent() == RepaymentComponent.PRINCIPAL
                || request.getComponent() == RepaymentComponent.INTEREST) {
            reconcileSchedule(request.getLoanAccountId(), request.getAmount());
        }

        try {
            glLedgerClient.postEntry(LedgerEntryRequest.builder()
                    .loanAccountId(request.getLoanAccountId())
                    .entryType("CREDIT")
                    .amount(request.getAmount())
                    .narrative("EMI repayment - " + request.getComponent().name()
                            + " via " + request.getMode().name())
                    .source("REPAYMENT")
                    .referenceId(saved.getRepaymentId())
                    .build());

            log.info("GL CREDIT entry posted for repaymentId={} loanAccountId={} amount={}",
                    saved.getRepaymentId(), request.getLoanAccountId(), request.getAmount());

        } catch (Exception e) {
            log.error("GL entry failed for repaymentId={} - {}",
                    saved.getRepaymentId(), e.getMessage());
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> getRepaymentsByLoan(Long loanAccountId) {
        return repaymentRepository
                .findByLoanAccountIdOrderByPaidDateDesc(loanAccountId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepaymentResponse getRepaymentById(Long repaymentId) {
        Repayment repayment = repaymentRepository.findById(repaymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Repayment not found with id: " + repaymentId));
        return toResponse(repayment);
    }

    @Transactional
    public RepaymentResponse updateStatus(Long repaymentId, RepaymentStatusUpdateRequest request) {
        Repayment repayment = repaymentRepository.findById(repaymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Repayment not found with id: " + repaymentId));
        repayment.setStatus(request.getStatus());
        return toResponse(repaymentRepository.save(repayment));
    }

    @Transactional(readOnly = true)
    public BigDecimal getTotalRepaidAmount(Long loanAccountId) {
        return repaymentRepository.sumSuccessfulRepaymentsByLoan(loanAccountId);
    }

    /**
     * Reconcile the schedule using cumulative-paid vs cumulative-due, and
     * trigger auto-close only when the loan is BOTH fully disbursed AND fully
     * repaid.
     *
     * The old logic compared each single repayment against the next
     * installment's totalDue. That broke whenever the customer split an EMI
     * across components (e.g. 8610 PRINCIPAL + 5 INTEREST). Neither payment
     * individually exceeded 8615, so the installment was never marked PAID
     * even though the bank had collected the full EMI. Now we sum every
     * SUCCESS repayment for the loan and walk the schedule installment by
     * installment, marking each PAID once the cumulative-paid covers the
     * cumulative-due through that installment.
     *
     * Auto-close gating: a fully-paid schedule does NOT close the loan if
     * the loan has more tranches still to be disbursed. The schedule is
     * generated against cumulative-disbursed-so-far (see
     * DisbursementServiceImpl); if the customer pays off that partial
     * schedule, the loan stays ACTIVE waiting for the next disbursement,
     * which extends the schedule again. Only when sanctioned == fully
     * disbursed AND schedule fully PAID does the loan close.
     */
    private void reconcileSchedule(Long loanAccountId, BigDecimal newPaymentAmount) {
        BigDecimal totalPaid = repaymentRepository
                .sumSuccessfulRepaymentsByLoan(loanAccountId);
        if (totalPaid == null) totalPaid = BigDecimal.ZERO;

        List<RepaymentSchedule> ordered = scheduleRepository
                .findByLoanAccountIdOrderByInstallmentNo(loanAccountId)
                .stream()
                .sorted(Comparator.comparing(RepaymentSchedule::getInstallmentNo))
                .toList();

        BigDecimal cumulativeDue = BigDecimal.ZERO;
        for (RepaymentSchedule s : ordered) {
            cumulativeDue = cumulativeDue.add(s.getTotalDue());
            if (s.getStatus() == ScheduleStatus.PAID) {
                continue;
            }
            if (totalPaid.compareTo(cumulativeDue) >= 0) {
                s.setStatus(ScheduleStatus.PAID);
                scheduleRepository.save(s);
                log.info("Installment {} of loanAccountId={} marked PAID "
                        + "(cumulativePaid={} >= cumulativeDue={})",
                        s.getInstallmentNo(), loanAccountId,
                        totalPaid, cumulativeDue);
            } else {
                // Once we hit an installment the cumulative-paid can't yet
                // cover, every later installment is also unreachable - stop.
                break;
            }
        }

        boolean scheduleFullyPaid = scheduleRepository
                .findByLoanAccountIdOrderByInstallmentNo(loanAccountId)
                .stream()
                .allMatch(s -> s.getStatus() == ScheduleStatus.PAID);

        if (!scheduleFullyPaid) {
            return;
        }

        // Schedule has nothing left to chase. But before closing the loan,
        // confirm there are no more disbursement tranches expected. If the
        // loan is only partially disbursed and customer paid off the partial
        // schedule, leave the loan ACTIVE - the next tranche will regenerate
        // the schedule with more installments.
        boolean fullyDisbursed;
        try {
            fullyDisbursed = loanAccountClient.isFullyDisbursed(loanAccountId);
        } catch (Exception e) {
            log.warn("Could not determine disbursement completeness for "
                    + "loanAccountId={} - leaving loan ACTIVE to be safe. {}",
                    loanAccountId, e.getMessage());
            return;
        }
        if (!fullyDisbursed) {
            log.info("Loan {} schedule fully paid but more disbursement "
                    + "tranches expected - loan stays ACTIVE.", loanAccountId);
            return;
        }

        try {
            // STEP 1: close every still-POSTED Disbursement for this loan
            //         (operationally signals "tranche phase complete").
            try {
                loanAccountClient.closeDisbursement(loanAccountId);
                log.info("Disbursement closed for loan {}", loanAccountId);
            } catch (Exception e) {
                throw new RuntimeException("Disbursement closure FAILED", e);
            }

            // STEP 2: close the loan account itself.
            loanAccountClient.updateLoanStatus(
                    loanAccountId,
                    new LoanStatusUpdateRequest("CLOSED")
            );

            // STEP 3: notify the customer.
            notificationClient.sendNotification(
                    new NotificationRequest(
                            null,
                            null,
                            "Your loan has been fully repaid and is now closed.",
                            "EMI",
                            "CLOSED"
                    )
            );

            log.info("Loan {} fully disbursed + fully repaid - closed.",
                    loanAccountId);

        } catch (Exception e) {
            log.error("Failed to complete repayment closure for loan {} - {}",
                    loanAccountId, e.getMessage());
        }
    }

    private RepaymentResponse toResponse(Repayment repayment) {
        return RepaymentResponse.builder()
                .repaymentId(repayment.getRepaymentId())
                .loanAccountId(repayment.getLoanAccountId())
                .paidDate(repayment.getPaidDate())
                .amount(repayment.getAmount())
                .mode(repayment.getMode())
                .component(repayment.getComponent())
                .status(repayment.getStatus())
                .build();
    }

    private void validateLoanAccount(Long loanAccountId) {
        LoanAccountResponse loanAccount;
        try {
            loanAccount = loanAccountClient.getLoanAccount(loanAccountId);
        } catch (Exception e) {
            throw new ResourceNotFoundException(
                    "Loan account not found: " + loanAccountId);
        }

        if ("CLOSED".equals(loanAccount.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot record repayment for CLOSED loan account: " + loanAccountId);
        }
        if ("NPA".equals(loanAccount.getStatus())) {
            throw new IllegalArgumentException(
                    "Cannot record repayment for NPA loan account: " + loanAccountId);
        }
    }
}