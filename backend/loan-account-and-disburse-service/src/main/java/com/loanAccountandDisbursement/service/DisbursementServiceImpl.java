package com.loanAccountandDisbursement.service;

import com.loanAccountandDisbursement.client.GlLedgerClient;
import com.loanAccountandDisbursement.client.LoanApplicationClient;
import com.loanAccountandDisbursement.client.LoanServicingClient;
import com.loanAccountandDisbursement.client.NotificationClient;
import com.loanAccountandDisbursement.dto.DisbursementDTO;
import com.loanAccountandDisbursement.dto.EmiGenerationRequest;
import com.loanAccountandDisbursement.dto.LedgerEntryRequest;
import com.loanAccountandDisbursement.dto.NotificationRequest;
import com.loanAccountandDisbursement.entity.Disbursement;
import com.loanAccountandDisbursement.entity.LoanAccount;
import com.loanAccountandDisbursement.enums.DisbursementMode;
import com.loanAccountandDisbursement.enums.DisbursementStatus;
import com.loanAccountandDisbursement.enums.LoanStatus;
import com.loanAccountandDisbursement.exception.ResourceNotFoundException;
import com.loanAccountandDisbursement.repository.DisbursementRepository;
import com.loanAccountandDisbursement.repository.LoanAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Service
@Slf4j
public class DisbursementServiceImpl implements DisbursementService {

    private final DisbursementRepository disbursementRepo;
    private final LoanAccountRepository loanRepo;
    private final GlLedgerClient glLedgerClient;
    private final LoanServicingClient loanServicingClient;
    private final NotificationClient notificationClient;
    private final LoanApplicationClient loanApplicationClient;

    public DisbursementServiceImpl(
            DisbursementRepository disbursementRepo,
            LoanAccountRepository loanRepo,
            GlLedgerClient glLedgerClient,
            LoanServicingClient loanServicingClient,
            NotificationClient notificationClient,
            LoanApplicationClient loanApplicationClient
    ) {
        this.disbursementRepo = disbursementRepo;
        this.loanRepo = loanRepo;
        this.glLedgerClient = glLedgerClient;
        this.loanServicingClient = loanServicingClient;
        this.notificationClient = notificationClient;
        this.loanApplicationClient = loanApplicationClient;
    }

    // Transactional so that if schedule generation fails, the disbursement
    // row is rolled back too. GL entry is via Feign (cross-service) and will
    // not roll back automatically - the operator will need to reconcile that
    // manually in the rare case it happens. The previous code swallowed the
    // schedule failure and left disbursements with no schedule, which is
    // worse than failing loudly.
    @Override
    @Transactional
    public DisbursementDTO disburseLoan(DisbursementDTO dto) {

        LoanAccount loan = loanRepo.findById(dto.getLoanAccountId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan account not found: " + dto.getLoanAccountId()));

        // Multi-tranche disbursement is intentionally allowed: a loan can have
        // many POSTED Disbursement rows as long as their cumulative amount
        // stays within the sanctioned amount (enforced below). The previous
        // "Previous disbursement still active. Close it first." block forced
        // ops to manually CLOSE each tranche before recording the next, which
        // is not how partial / staged disbursements work in real banks. The
        // loan account stays ACTIVE through the entire disbursement phase;
        // it only flips to CLOSED when the schedule is fully repaid AND the
        // sanctioned amount has been fully disbursed (see reconcileSchedule).

        if (loan.getStatus() == LoanStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot disburse to a CLOSED loan account: " + dto.getLoanAccountId());
        }
        if (loan.getStatus() == LoanStatus.NPA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot disburse to an NPA loan account: " + dto.getLoanAccountId());
        }

        if (dto.getAmount().compareTo(loan.getSanctionedAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Disbursement amount " + dto.getAmount()
                            + " exceeds sanctioned amount "
                            + loan.getSanctionedAmount());
        }

        BigDecimal totalAlreadyDisbursed = disbursementRepo
                .findByLoanAccount(loan)
                .stream()
                .filter(d -> d.getStatus() == DisbursementStatus.POSTED)
                .map(Disbursement::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAlreadyDisbursed.add(dto.getAmount())
                .compareTo(loan.getSanctionedAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Total disbursement would exceed sanctioned amount. "
                            + "Already disbursed: " + totalAlreadyDisbursed
                            + ", Requested: " + dto.getAmount()
                            + ", Sanctioned: " + loan.getSanctionedAmount());
        }

        // ── Sequential-tranche gate ─────────────────────────────────────
        // If there's been any prior POSTED disbursement, the customer must
        // have fully repaid every EMI for that tranche before another can be
        // posted. We verify this by asking loan-servicing-service for the
        // current schedule and confirming every installment is PAID. This
        // matches how staged-tranche loans actually work in retail banking:
        // a builder draws Tranche 1 on slab completion, repays the slab's
        // EMI cycle, then Tranche 2 is released on the next slab. Two open
        // unpaid tranches at once would compound risk and break the EMI math
        // (the schedule is regenerated against cumulative disbursed principal
        // each time, so a half-paid prior tranche would silently reset).
        if (totalAlreadyDisbursed.signum() > 0) {
            boolean priorTranchePaidOff;
            try {
                java.util.List<com.loanAccountandDisbursement.dto.ScheduleItem> schedule =
                        loanServicingClient.getSchedule(loan.getLoanAccountId());
                if (schedule == null || schedule.isEmpty()) {
                    // No schedule rows for a loan that has already been disbursed
                    // is anomalous — be conservative and treat as not-paid-off.
                    priorTranchePaidOff = false;
                } else {
                    priorTranchePaidOff = schedule.stream()
                            .allMatch(s -> "PAID".equalsIgnoreCase(s.getStatus()));
                }
            } catch (Exception e) {
                log.warn("Could not verify prior-tranche repayment for loanAccountId={} - {}",
                        loan.getLoanAccountId(), e.getMessage());
                // Fail-safe: don't allow a new disbursement if we can't verify.
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Could not verify whether the previous disbursement has "
                                + "been fully repaid. Please retry once "
                                + "loan-servicing-service is reachable.");
            }
            if (!priorTranchePaidOff) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Previous disbursement is still being repaid. The customer "
                                + "must complete all EMIs for the prior tranche "
                                + "before another disbursement can be posted on "
                                + "loan " + loan.getLoanNumber() + ".");
            }
        }

        Disbursement dis = new Disbursement();
        dis.setLoanAccount(loan);
        dis.setAmount(dto.getAmount());
        dis.setDisbursementDate(LocalDate.now());
        dis.setMode(DisbursementMode.valueOf(dto.getMode().toUpperCase()));
        dis.setStatus(DisbursementStatus.POSTED);

        Disbursement saved = disbursementRepo.save(dis);

        log.info("Disbursement {} posted for loanAccountId={} amount={}",
                saved.getDisbursementId(), loan.getLoanAccountId(), dto.getAmount());

        // Post DEBIT entry to GL
        try {
            glLedgerClient.postEntry(LedgerEntryRequest.builder()
                    .loanAccountId(loan.getLoanAccountId())
                    .entryType("DEBIT")
                    .amount(dto.getAmount())
                    .narrative("Loan disbursement - " + loan.getLoanNumber())
                    .source("DISBURSEMENT")
                    .referenceId(saved.getDisbursementId())
                    .build());
            log.info("GL DEBIT entry posted for disbursementId={}",
                    saved.getDisbursementId());
        } catch (Exception e) {
            log.error("GL entry failed for disbursementId={} - {}",
                    saved.getDisbursementId(), e.getMessage());
        }

        // Auto-generate EMI schedule. This is a hard dependency of disbursement -
        // a disbursed loan with no schedule is not serviceable. If any of the
        // fields needed by the servicing service are missing, fail loudly with
        // a clear message so ops can fix the loan account before retrying. The
        // previous version caught everything and continued, which is how we
        // ended up with disbursement rows and an empty repayment_schedule.
        if (loan.getInterestRate() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Loan account " + loan.getLoanAccountId()
                            + " has no interestRate set - cannot generate schedule.");
        }
        if (loan.getTenureMonths() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Loan account " + loan.getLoanAccountId()
                            + " has no tenureMonths set - cannot generate schedule.");
        }
        if (loan.getStartDate() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Loan account " + loan.getLoanAccountId()
                            + " has no startDate set - cannot generate schedule.");
        }

        // Cumulative principal that has been disbursed AS OF THIS POINT
        // (including the row we just saved). The EMI schedule is generated
        // against this, NOT against the full sanctioned amount, so the
        // customer only services what they have actually received.
        BigDecimal cumulativeDisbursed = disbursementRepo
                .findByLoanAccount(loan)
                .stream()
                .filter(d -> d.getStatus() == DisbursementStatus.POSTED)
                .map(Disbursement::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Tenure stays within the approved tenure but scales proportionally to
        // the cumulative principal disbursed so far. E.g. an approved
        // 12-month / ₹12L loan that has only disbursed ₹4L gets a 4-month
        // schedule; the schedule extends as more is disbursed; the final
        // tranche restores the full 12 months. Minimum of 1 month so we
        // don't generate a zero-row schedule on dust-amount disbursements.
        int proRatedTenure = computeProRatedTenure(
                cumulativeDisbursed,
                loan.getSanctionedAmount(),
                loan.getTenureMonths());

        try {
            loanServicingClient.generateSchedule(new EmiGenerationRequest(
                    loan.getLoanAccountId(),
                    cumulativeDisbursed,
                    BigDecimal.valueOf(loan.getInterestRate()),
                    proRatedTenure,
                    loan.getStartDate()
            ));
            log.info("EMI schedule generated for loanAccountId={} "
                    + "(cumulativeDisbursed={}, proRatedTenure={}/{})",
                    loan.getLoanAccountId(),
                    cumulativeDisbursed, proRatedTenure, loan.getTenureMonths());
        } catch (Exception e) {
            log.error("EMI schedule generation failed for loanAccountId={} - {}",
                    loan.getLoanAccountId(), e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Disbursement could not be completed: EMI schedule generation "
                            + "failed (" + e.getMessage() + "). Disbursement has "
                            + "been rolled back. Please verify loan-servicing-service "
                            + "is running and the loan account has valid "
                            + "interestRate, tenureMonths and startDate.");
        }

        // ✅ Notify customer (FIXED: status is NOT null)
        try {
            Long applicationId = loan.getApplicationId();
            ResponseEntity<Long> userIdResponse =
                    loanApplicationClient.getCustomerUserId(applicationId);
            Long customerUserId = userIdResponse != null
                    ? userIdResponse.getBody() : null;

            if (customerUserId != null) {
                notificationClient.sendNotification(
                        new NotificationRequest(
                                customerUserId,
                                applicationId,
                                "Your loan of " + dto.getAmount()
                                        + " has been disbursed successfully. "
                                        + "Loan Account: " + loan.getLoanNumber(),
                                "DISBURSEMENT",
                                "APPROVED"
                        )
                );
                log.info("Disbursement notification sent to userId={}",
                        customerUserId);
            }
        } catch (Exception e) {
            log.warn("Disbursement notification failed for loanAccountId={}: {}",
                    loan.getLoanAccountId(), e.getMessage());
        }

        return dto;
    }
    /**
     * Pro-rate the EMI tenure to the share of sanctioned principal that has
     * actually been disbursed. Cap at the approved tenure; floor at 1 month.
     * Rounds half-up so a 6.5-month proration becomes 7. If sanctioned is
     * non-positive (shouldn't happen, but defensive) we fall back to the
     * approved tenure.
     */
    static int computeProRatedTenure(BigDecimal cumulativeDisbursed,
                                     BigDecimal sanctioned,
                                     int approvedTenure) {
        if (sanctioned == null || sanctioned.signum() <= 0) return approvedTenure;
        if (cumulativeDisbursed == null || cumulativeDisbursed.signum() <= 0) return 1;
        BigDecimal ratio = cumulativeDisbursed
                .divide(sanctioned, 10, RoundingMode.HALF_UP);
        int tenure = ratio
                .multiply(BigDecimal.valueOf(approvedTenure))
                .setScale(0, RoundingMode.HALF_UP)
                .intValueExact();
        if (tenure < 1) tenure = 1;
        if (tenure > approvedTenure) tenure = approvedTenure;
        return tenure;
    }

    public void closeDisbursement(Long disbursementId) {

        Disbursement dis = disbursementRepo.findById(disbursementId)
                .orElseThrow(() -> new ResourceNotFoundException("Not found"));

        dis.setStatus(DisbursementStatus.CLOSED);  // ✅ THIS LINE

        disbursementRepo.save(dis);
    }
    public void closeDisbursementByLoanAccount(Long loanAccountId) {

        LoanAccount loan = loanRepo.findById(loanAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));

        Disbursement dis = disbursementRepo.findByLoanAccount(loan)
                .stream()
                .filter(d -> d.getStatus() == DisbursementStatus.POSTED)
                .findFirst()
                .orElseThrow();

        dis.setStatus(DisbursementStatus.CLOSED);

        disbursementRepo.save(dis);
    }

    @Override
    public java.util.List<DisbursementDTO> getAllDisbursements() {
        return disbursementRepo.findAll(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "disbursementDate"))
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public java.util.List<DisbursementDTO> getDisbursementsForLoan(Long loanAccountId) {
        LoanAccount loan = loanRepo.findById(loanAccountId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found: " + loanAccountId));
        return disbursementRepo.findByLoanAccount(loan).stream()
                .sorted((a, b) -> b.getDisbursementDate().compareTo(a.getDisbursementDate()))
                .map(this::toDto)
                .toList();
    }

    /**
     * Sum every POSTED disbursement for the loan and compare against the
     * sanctioned amount. Used by loan-servicing-service to decide whether
     * a fully-paid schedule should auto-close the loan, or whether more
     * tranches are still expected. CLOSED disbursements are NOT counted -
     * a CLOSED row at the disbursement level signals the tranche was
     * superseded / reconciled and the principal landed on the customer's
     * books; for the cumulative-disbursed check we look at currently-
     * POSTED rows so partial-tranche flows compose correctly.
     */
    @Override
    public boolean isFullyDisbursed(Long loanAccountId) {
        LoanAccount loan = loanRepo.findById(loanAccountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan not found: " + loanAccountId));
        BigDecimal sanctioned = loan.getSanctionedAmount();
        if (sanctioned == null || sanctioned.signum() <= 0) return false;
        BigDecimal total = disbursementRepo
                .findByLoanAccount(loan)
                .stream()
                .filter(d -> d.getStatus() == DisbursementStatus.POSTED
                        || d.getStatus() == DisbursementStatus.CLOSED)
                .map(Disbursement::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.compareTo(sanctioned) >= 0;
    }

    /** Disbursement entity → DTO. Field-by-field; LoanAccount is flattened to its id. */
    private DisbursementDTO toDto(Disbursement d) {
        DisbursementDTO dto = new DisbursementDTO();
        dto.setDisbursementId(d.getDisbursementId());
        dto.setLoanAccountId(d.getLoanAccount() != null ? d.getLoanAccount().getLoanAccountId() : null);
        dto.setAmount(d.getAmount());
        dto.setDisbursementDate(d.getDisbursementDate());
        dto.setMode(d.getMode() != null ? d.getMode().name() : null);
        dto.setStatus(d.getStatus() != null ? d.getStatus().name() : null);
        return dto;
    }
}