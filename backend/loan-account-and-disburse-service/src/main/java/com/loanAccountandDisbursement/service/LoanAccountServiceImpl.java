package com.loanAccountandDisbursement.service;

import com.loanAccountandDisbursement.client.LoanApplicationClient;
import com.loanAccountandDisbursement.client.LoanServicingClient;
import com.loanAccountandDisbursement.dto.LoanAccountDTO;
import com.loanAccountandDisbursement.dto.LoanAppApiResponse;
import com.loanAccountandDisbursement.dto.LoanAppListApiResponse;
import com.loanAccountandDisbursement.dto.LoanAppResponse;
import com.loanAccountandDisbursement.dto.ScheduleItem;
import com.loanAccountandDisbursement.entity.LoanAccount;
import com.loanAccountandDisbursement.enums.LoanStatus;
import com.loanAccountandDisbursement.exception.ResourceNotFoundException;
import com.loanAccountandDisbursement.repository.LoanAccountRepository;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;

@Service
@Slf4j
public class LoanAccountServiceImpl implements LoanAccountService {

    private final LoanAccountRepository loanRepo;
    private final LoanApplicationClient loanApplicationClient;
    private final LoanServicingClient loanServicingClient;

    public LoanAccountServiceImpl(LoanAccountRepository loanRepo,
                                  LoanApplicationClient loanApplicationClient,
                                  LoanServicingClient loanServicingClient) {
        this.loanRepo = loanRepo;
        this.loanApplicationClient = loanApplicationClient;
        this.loanServicingClient = loanServicingClient;
    }

    @Override
    public LoanAccount createLoanAccount(LoanAccountDTO dto) {

        // ── Validate: Application must exist ──────────────────────────────────
        LoanAppResponse application = fetchApplication(dto.getApplicationId());

        // ── Validate: Application must be APPROVED ────────────────────────────
        if (!"APPROVED".equals(application.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Loan account can only be created for APPROVED applications. " +
                            "Current status: " + application.getStatus());
        }

        // ── Validate: Customer must not be BLACKLISTED ───────────────────────
        // A customer who has any NPA loan is BLACKLISTED in loan-app-mngmt-service
        // (set automatically during NPA propagation; see CollectionsService.
        // propagateNpaAcrossCustomerLoans). Such a customer cannot have new
        // loan accounts booked even from older approved applications - the
        // approval was for a customer who was creditworthy at the time, and
        // they no longer are. The Operations Create-Loan-Account picker
        // also filters these client-side; this is the defense-in-depth.
        //
        // Best-effort: a Feign failure on the freshly-added /internal/{id}/status
        // endpoint logs a warning and lets booking proceed, since the
        // outage path is more harmful than the rare race window. The
        // 422 fires the moment we have a definitive BLACKLISTED answer.
        String customerStatus = application.getCustomerStatus();
        if (customerStatus == null && application.getCustomerId() != null) {
            try {
                customerStatus = loanApplicationClient
                        .getCustomerStatus(application.getCustomerId());
            } catch (Exception e) {
                log.warn("Could not fetch customer status for customerId={} - "
                        + "letting booking proceed. {}",
                        application.getCustomerId(), e.getMessage());
            }
        }
        if ("BLACKLISTED".equalsIgnoreCase(customerStatus)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Customer is BLACKLISTED (typically due to an NPA loan) and "
                            + "cannot have new loan accounts booked. Resolve the "
                            + "underlying NPA before re-attempting.");
        }
        if ("CLOSED".equalsIgnoreCase(customerStatus)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Customer account is CLOSED and cannot have new loan accounts booked.");
        }

        // Defense in depth: the BLACKLISTED flag is set async by
        // CollectionsService.propagateNpaAcrossCustomerLoans, which means
        // there's a window between "first loan went NPA" and "customer flag
        // updated" where an ACTIVE customer could be booked into ANOTHER
        // loan even though they're already in default. The flag check above
        // misses that race. So we ALSO query the customer's loan-account
        // portfolio directly: if any existing loan is NPA, refuse the new
        // booking. This is the bulletproof check; the flag is the fast path.
        if (application.getCustomerId() != null) {
            try {
                List<LoanAccount> existingLoans =
                        getLoansByCustomer(application.getCustomerId());
                boolean anyNpa = existingLoans != null
                        && existingLoans.stream().anyMatch(l ->
                                l != null && l.getStatus() == LoanStatus.NPA);
                if (anyNpa) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Customer already has at least one NPA loan and "
                                    + "cannot have new loan accounts booked. "
                                    + "Resolve the existing NPA exposure first.");
                }
            } catch (ResponseStatusException rse) {
                throw rse;
            } catch (Exception e) {
                log.warn("Could not check customer NPA portfolio for "
                        + "customerId={} - letting booking proceed. {}",
                        application.getCustomerId(), e.getMessage());
            }
        }
        if (dto.getSanctionedAmount()
                .compareTo(application.getRequestedAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Sanctioned amount " + dto.getSanctionedAmount()
                            + " cannot exceed requested amount "
                            + application.getRequestedAmount()
                            + " for application: " + dto.getApplicationId());
        }
        // ── Validate: No duplicate account for same application ───────────────
        if (loanRepo.findByApplicationId(dto.getApplicationId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A loan account already exists for application: "
                            + dto.getApplicationId());
        }

        // ── Create loan account ───────────────────────────────────────────────
        // Loan number is server-generated, NOT client-supplied. We deliberately
        // ignore dto.getLoanNumber() to prevent collisions and bad formats.
        LoanAccount loan = new LoanAccount();
        loan.setApplicationId(dto.getApplicationId());
        loan.setSanctionedAmount(dto.getSanctionedAmount());
        loan.setInterestRate(dto.getInterestRate());
        loan.setTenureMonths(dto.getTenureMonths());
        loan.setEmiAmount(dto.getEmiAmount());
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setStartDate(LocalDate.now());

        // First save to get the auto-generated loanAccountId, then format the
        // human-readable loan number from it and save again. Example: LN-2026-000042
        LoanAccount saved = loanRepo.save(loan);
        saved.setLoanNumber(String.format("LN-%d-%06d", Year.now().getValue(),
                saved.getLoanAccountId()));
        saved = loanRepo.save(saved);

        // Populate transient customerName from the application we already fetched
        saved.setCustomerName(application.getCustomerName());

        log.info("Loan account {} created (loanNumber={}) for applicationId={}",
                saved.getLoanAccountId(), saved.getLoanNumber(),
                dto.getApplicationId());

        return saved;
    }

    @Override
    public List<LoanAccount> getAllLoans() {
        List<LoanAccount> loans = loanRepo.findAll();
        loans.forEach(loan -> {
            enrichCustomerName(loan);
            enrichOutstanding(loan);
        });
        return loans;
    }

    /**
     * Resolve every loan account that belongs to a customer.
     *
     * LoanAccount itself only stores applicationId, not customerId - so we
     * bounce through loan-app-mngmt-service: fetch the customer's
     * applications, take their IDs, then read every LoanAccount whose
     * applicationId is in that set. One Feign hop, one IN-query, no N+1.
     *
     * Returns an empty list if the customer has no applications, no loans,
     * or if the cross-service call fails (we log; we don't blow up the
     * caller).
     */
    @Override
    public List<LoanAccount> getLoansByCustomer(Long customerId) {
        List<Long> applicationIds;
        try {
            LoanAppListApiResponse resp =
                    loanApplicationClient.getApplicationsByCustomer(customerId);
            if (resp == null || resp.getData() == null) {
                return List.of();
            }
            applicationIds = resp.getData().stream()
                    .map(LoanAppResponse::getApplicationId)
                    .filter(java.util.Objects::nonNull)
                    .toList();
        } catch (FeignException.NotFound nf) {
            // No applications for this customer - perfectly normal first-time state.
            return List.of();
        } catch (FeignException fe) {
            log.warn("Failed to fetch applications for customer {}: {}",
                    customerId, fe.getMessage());
            return List.of();
        }

        if (applicationIds.isEmpty()) {
            return List.of();
        }

        List<LoanAccount> loans = loanRepo.findByApplicationIdIn(applicationIds);
        loans.forEach(loan -> {
            enrichCustomerName(loan);
            enrichOutstanding(loan);
        });
        return loans;
    }

    @Override
    public LoanAccount getLoanAccount(Long id) {
        LoanAccount loan = loanRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Loan account not found: " + id));
        enrichCustomerName(loan);
        enrichOutstanding(loan);
        return loan;
    }

    // Best-effort enrichment - never fail the request if upstream is unavailable.
    private void enrichCustomerName(LoanAccount loan) {
        try {
            LoanAppApiResponse apiResponse =
                    loanApplicationClient.getApplication(loan.getApplicationId());
            if (apiResponse != null && apiResponse.getData() != null) {
                loan.setCustomerName(apiResponse.getData().getCustomerName());
            }
        } catch (Exception e) {
            log.warn("Could not fetch customerName for loanAccountId={} applicationId={}: {}",
                    loan.getLoanAccountId(), loan.getApplicationId(), e.getMessage());
        }
    }

    // Sum DUE + OVERDUE installments → outstanding. Best-effort: defaults to 0
    // (not null) so the field always serializes for the UI.
    private void enrichOutstanding(LoanAccount loan) {
        try {
            List<ScheduleItem> schedule =
                    loanServicingClient.getSchedule(loan.getLoanAccountId());
            BigDecimal outstanding = schedule == null ? BigDecimal.ZERO :
                    schedule.stream()
                            .filter(s -> "DUE".equals(s.getStatus())
                                    || "OVERDUE".equals(s.getStatus()))
                            .map(ScheduleItem::getTotalDue)
                            .filter(v -> v != null)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
            loan.setOutstandingAmount(outstanding);
        } catch (Exception e) {
            log.warn("Could not fetch outstanding for loanAccountId={}: {}",
                    loan.getLoanAccountId(), e.getMessage());
            loan.setOutstandingAmount(BigDecimal.ZERO);
        }
    }

    // ── Private helper - clean separation of Feign logic ─────────────────────
    private LoanAppResponse fetchApplication(Long applicationId) {
        try {
            LoanAppApiResponse apiResponse =
                    loanApplicationClient.getApplication(applicationId);

            if (apiResponse == null || apiResponse.getData() == null) {
                throw new ResourceNotFoundException(
                        "Loan application not found: " + applicationId);
            }
            return apiResponse.getData();

        } catch (ResourceNotFoundException e) {
            throw e; // rethrow as-is → 404

        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException(
                    "Loan application not found: " + applicationId); // → 404

        } catch (FeignException e) {
            log.error("Feign error verifying application {} - status={} message={}",
                    applicationId, e.status(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to verify application. Try again later."); // → 503

        } catch (Exception e) {
            log.error("Unexpected error verifying application {} - {}",
                    applicationId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to verify application. Try again later."); // → 503
        }
    }

    @Override
    public boolean customerHasAnyNpaLoan(Long customerId) {
        if (customerId == null) return false;
        try {
            return getLoansByCustomer(customerId).stream()
                    .anyMatch(l -> l != null && l.getStatus() == LoanStatus.NPA);
        } catch (Exception e) {
            log.warn("Could not determine NPA status for customerId={}: {}",
                    customerId, e.getMessage());
            return false;
        }
    }

    @Override
    public LoanAccount updateStatus(Long id, String status) {
        LoanAccount loan = loanRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan account not found: " + id));

        LoanStatus currentStatus = loan.getStatus();
        LoanStatus newStatus;

        try {
            newStatus = LoanStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid loan status: " + status);
        }

        // ── Validate: only ACTIVE loans can be transitioned ──────────────────
        if (currentStatus != LoanStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot update status of a " + currentStatus + " loan account: " + id
                            + ". Only ACTIVE loans can be transitioned.");
        }

        // ── Validate: only valid target statuses allowed ──────────────────────
        if (newStatus != LoanStatus.CLOSED && newStatus != LoanStatus.NPA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid status transition. ACTIVE loan can only move to CLOSED or NPA.");
        }

        loan.setStatus(newStatus);
        LoanAccount updated = loanRepo.save(loan);
        log.info("Loan account {} status updated from {} to {}",
                id, currentStatus, newStatus);
        return updated;
    }
}