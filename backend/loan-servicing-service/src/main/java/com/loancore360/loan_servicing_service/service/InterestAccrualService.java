package com.loancore360.loan_servicing_service.service;

import com.loancore360.loan_servicing_service.client.GlLedgerClient;
import com.loancore360.loan_servicing_service.client.LoanAccountClient;
import com.loancore360.loan_servicing_service.dto.InterestAccrualRequest;
import com.loancore360.loan_servicing_service.dto.InterestAccrualResponse;
import com.loancore360.loan_servicing_service.dto.LedgerEntryRequest;
import com.loancore360.loan_servicing_service.dto.LoanAccountResponse;
import com.loancore360.loan_servicing_service.entity.InterestAccrual;
import com.loancore360.loan_servicing_service.exception.ResourceNotFoundException;
import com.loancore360.loan_servicing_service.repository.InterestAccrualRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class InterestAccrualService {

    private final InterestAccrualRepository accrualRepository;
    private final GlLedgerClient glLedgerClient;
    private final LoanAccountClient loanAccountClient;
    @Transactional
    public InterestAccrualResponse recordAccrual(InterestAccrualRequest request) {

        // ── Chain 4: Validate LoanAccount EXISTS and is ACTIVE ────────────────
        validateLoanAccount(request.getLoanAccountId());

        // ── Validate period dates ─────────────────────────────────────────────
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new IllegalArgumentException(
                    "Period end date must be after period start date");
        }

        if (accrualRepository.existsByLoanAccountIdAndPeriodStartAndPeriodEnd(
                request.getLoanAccountId(),
                request.getPeriodStart(),
                request.getPeriodEnd())) {
            throw new IllegalStateException(
                    "Accrual already exists for loan account " + request.getLoanAccountId()
                            + " for period " + request.getPeriodStart()
                            + " to " + request.getPeriodEnd());
        }
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new IllegalArgumentException(
                    "Period end date must be after period start date");
        }

        if (accrualRepository.existsByLoanAccountIdAndPeriodStartAndPeriodEnd(
                request.getLoanAccountId(),
                request.getPeriodStart(),
                request.getPeriodEnd())) {
            throw new IllegalStateException(
                    "Accrual already exists for loan account " + request.getLoanAccountId()
                            + " for period " + request.getPeriodStart()
                            + " to " + request.getPeriodEnd());
        }

        InterestAccrual accrual = InterestAccrual.builder()
                .loanAccountId(request.getLoanAccountId())
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .interestAmount(request.getInterestAmount())
                .postedDate(request.getPostedDate())
                .build();

        InterestAccrual saved = accrualRepository.save(accrual);

        try {
            glLedgerClient.postEntry(LedgerEntryRequest.builder()
                    .loanAccountId(request.getLoanAccountId())
                    .entryType("DEBIT")
                    .amount(request.getInterestAmount())
                    .narrative("Interest accrual " + request.getPeriodStart()
                            + " to " + request.getPeriodEnd())
                    .source("ACCRUAL")
                    .referenceId(saved.getAccrualId())
                    .build());

            log.info("GL DEBIT entry posted for accrualId={} loanAccountId={} amount={}",
                    saved.getAccrualId(), request.getLoanAccountId(),
                    request.getInterestAmount());

        } catch (Exception e) {
            // GL failure must NOT roll back accrual
            log.error("GL entry failed for accrualId={} - {}",
                    saved.getAccrualId(), e.getMessage());
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InterestAccrualResponse> getAccrualsByLoan(Long loanAccountId) {
        return accrualRepository
                .findByLoanAccountIdOrderByPeriodStartDesc(loanAccountId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InterestAccrualResponse getAccrualById(Long accrualId) {
        InterestAccrual accrual = accrualRepository.findById(accrualId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Interest accrual not found with id: " + accrualId));
        return toResponse(accrual);
    }

    @Transactional(readOnly = true)
    public BigDecimal getTotalAccruedInterest(Long loanAccountId) {
        return accrualRepository.sumAccruedInterestByLoan(loanAccountId);
    }

    @Transactional
    public void deleteAccrual(Long accrualId) {
        if (!accrualRepository.existsById(accrualId)) {
            throw new ResourceNotFoundException(
                    "Interest accrual not found with id: " + accrualId);
        }
        accrualRepository.deleteById(accrualId);
    }

    private InterestAccrualResponse toResponse(InterestAccrual accrual) {
        return InterestAccrualResponse.builder()
                .accrualId(accrual.getAccrualId())
                .loanAccountId(accrual.getLoanAccountId())
                .periodStart(accrual.getPeriodStart())
                .periodEnd(accrual.getPeriodEnd())
                .interestAmount(accrual.getInterestAmount())
                .postedDate(accrual.getPostedDate())
                .build();
    }
    private void validateLoanAccount(Long loanAccountId) {
        LoanAccountResponse loanAccount;
        try {
            loanAccount = loanAccountClient.getLoanAccount(loanAccountId);
        } catch (feign.FeignException.NotFound e) {
            throw new ResourceNotFoundException(
                    "Loan account not found: " + loanAccountId);
        } catch (Exception e) {
            log.error("Failed to verify loan account {} - {}", loanAccountId, e.getMessage());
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