package com.loancore360.m22.service.impl;

import com.loancore360.m22.client.AppraisalServiceClient;
import com.loancore360.m22.client.LoanAccountClient;
import com.loancore360.m22.client.NotificationClient;
import com.loancore360.m22.client.ProductServiceClient;
import com.loancore360.m22.constant.*;
import com.loancore360.m22.dto.request.*;
import com.loancore360.m22.dto.response.*;
import com.loancore360.m22.entity.Customer;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.exception.BusinessException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.repository.CustomerRepository;
import com.loancore360.m22.repository.LoanApplicationRepository;
import com.loancore360.m22.repository.LoanDocumentRepository;
import com.loancore360.m22.service.LoanApplicationService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanApplicationServiceImpl implements LoanApplicationService {

    private static final String SERVICE_NAME = "loanApplicationService";
    private final ProductServiceClient productServiceClient;
    private final LoanApplicationRepository applicationRepository;
    private final CustomerRepository customerRepository;
    private final LoanDocumentRepository documentRepository;
    private final AppraisalServiceClient appraisalServiceClient;
    private final NotificationClient notificationClient;
    private final LoanAccountClient loanAccountClient;

    @Override
    @Transactional
    public LoanApplicationResponse createApplication(LoanApplicationRequest request) {

        // ── Customer validation ────────────────────────────────────────────────
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found: " + request.customerId()));

        // ── Ownership check: CUSTOMER can only apply for their own profile ─────
        // BRANCH_OFFICER and ADMIN are allowed to create on behalf of any customer.
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String requestingRole   = (String) attrs.getRequest().getAttribute("role");
            Long   requestingUserId = (Long)   attrs.getRequest().getAttribute("userId");

            if ("CUSTOMER".equals(requestingRole)) {
                if (requestingUserId == null || !requestingUserId.equals(customer.getUserId())) {
                    throw new BusinessException(
                            "You can only create loan applications for your own customer profile");
                }
            }
        }

        if (customer.getCustomerStatus() == CustomerStatus.BLACKLISTED) {
            throw new BusinessException("Blacklisted customer cannot apply for loans");
        }
        if (customer.getCustomerStatus() == CustomerStatus.CLOSED) {
            throw new BusinessException("Closed customer account cannot apply for loans");
        }

        // ── Defense in depth: live loan-portfolio check ──────────────────────
        //
        // The BLACKLIST flag above is set asynchronously by the NPA cascade
        // (CollectionsService.propagateNpaAcrossCustomerLoans + the
        // BLACKLIST-reconciliation pass inside getAllOverdue). For demo data
        // that went NPA before that propagation code existed, the flag stays
        // ACTIVE and customers can keep drafting new applications - that's
        // exactly the bug we hit.
        //
        // To make this gate bulletproof we also hop to loan-account-and-
        // disburse-service and ask "does this customer have any NPA loan?".
        // The loan-account table is the source of truth for NPA - if it says
        // yes, we block AND self-heal the local BLACKLIST flag so every other
        // gate (the picker filter, the customer-dashboard banner, the
        // createLoanAccount fast path) catches up immediately on the next
        // read. A transient Feign failure logs a warning and lets the
        // application proceed - prefer false negatives (rare race) over
        // locking the customer out during an outage.
        try {
            Boolean hasNpa = loanAccountClient.customerHasNpa(customer.getCustomerId());
            if (Boolean.TRUE.equals(hasNpa)) {
                customer.setCustomerStatus(CustomerStatus.BLACKLISTED);
                customerRepository.save(customer);
                log.info("Auto-BLACKLISTED customer {} during createApplication "
                        + "(live portfolio reports an NPA exposure).",
                        customer.getCustomerId());
                throw new BusinessException(
                        "Customer has at least one NPA loan and cannot apply "
                                + "for new loans. Resolve the existing NPA "
                                + "exposure before re-attempting.");
            }
        } catch (BusinessException be) {
            throw be;
        } catch (Exception e) {
            log.warn("Could not verify NPA portfolio for customerId={} - "
                    + "letting application proceed. {}",
                    customer.getCustomerId(), e.getMessage());
        }

        // ── Product validation ─────────────────────────────────────────────────
        ProductResponse product;
        try {
            ProductApiResponse apiResponse = productServiceClient.getProduct(request.productId());
            product = apiResponse.getData();
            if (product == null) {
                throw new ResourceNotFoundException(
                        "Loan product not found: " + request.productId());
            }
        } catch (feign.FeignException.NotFound e) {
            throw new ResourceNotFoundException(
                    "Loan product not found: " + request.productId());
        } catch (Exception e) {
            log.error("Product-service call failed for productId={} - {}",
                    request.productId(), e.getMessage());
            throw new BusinessException(
                    "Unable to verify loan product. Try again later.");
        }

        if (!"ACTIVE".equals(product.getStatus())) {
            throw new BusinessException(
                    "Loan product '" + product.getName()
                            + "' is not available. Status: " + product.getStatus());
        }
        if (request.requestedAmount().compareTo(product.getMinAmount()) < 0) {
            throw new BusinessException(
                    "Requested amount " + request.requestedAmount()
                            + " is below the minimum " + product.getMinAmount()
                            + " for product '" + product.getName() + "'");
        }
        if (request.requestedAmount().compareTo(product.getMaxAmount()) > 0) {
            throw new BusinessException(
                    "Requested amount " + request.requestedAmount()
                            + " exceeds the maximum " + product.getMaxAmount()
                            + " for product '" + product.getName() + "'");
        }
        if (request.tenureMonths() < product.getMinTenure()) {
            throw new BusinessException(
                    "Tenure " + request.tenureMonths()
                            + " months is below the minimum "
                            + product.getMinTenure()
                            + " months for product '" + product.getName() + "'");
        }
        if (request.tenureMonths() > product.getMaxTenure()) {
            throw new BusinessException(
                    "Tenure " + request.tenureMonths()
                            + " months exceeds the maximum "
                            + product.getMaxTenure()
                            + " months for product '" + product.getName() + "'");
        }

        // ── Build and save ─────────────────────────────────────────────────────
        LoanApplication app = LoanApplication.builder()
                .customer(customer)
                .productId(request.productId())
                .requestedAmount(request.requestedAmount())
                .tenureMonths(request.tenureMonths())
                .applicationDate(LocalDateTime.now())
                .status(LoanApplicationStatus.DRAFT)
                .remarks(request.remarks())
                .build();

        LoanApplication saved = applicationRepository.save(app);
        log.info("Created loan application {} for customer {}",
                saved.getApplicationId(), request.customerId());
        return toResponse(saved);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getAllApplicationsFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getAllApplications() {
        return applicationRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationByIdFallback")
    @Retry(name = SERVICE_NAME)
    public LoanApplicationResponse getApplicationById(Long id) {
        return toResponse(findById(id));
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByCustomerFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByCustomer(Long customerId) {
        customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        return applicationRepository.findByCustomerOrderByDateDesc(customerId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByStatusFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByStatus(LoanApplicationStatus status) {
        return applicationRepository.findByStatus(status).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByProductFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByProduct(Long productId) {
        return applicationRepository.findByProductId(productId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByDateRangeFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByDateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BusinessException("'from' date must not be after 'to' date");
        }
        return applicationRepository.findByApplicationDateBetween(
                        from.atStartOfDay(), to.atTime(LocalTime.MAX))
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationsByAmountRangeFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanApplicationResponse> getApplicationsByAmountRange(BigDecimal min, BigDecimal max) {
        if (min.compareTo(max) > 0) {
            throw new BusinessException("min amount must not exceed max amount");
        }
        return applicationRepository.findByRequestedAmountBetween(min, max).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateApplicationFallback")
    public LoanApplicationResponse updateApplication(Long id, LoanApplicationUpdateRequest request) {
        LoanApplication app = findById(id);
        if (app.getStatus() != LoanApplicationStatus.DRAFT) {
            throw new BusinessException("Only DRAFT applications can be updated. Current status: " + app.getStatus());
        }
        if (request.productId() != null) app.setProductId(request.productId());
        if (request.requestedAmount() != null) app.setRequestedAmount(request.requestedAmount());
        if (request.tenureMonths() != null) app.setTenureMonths(request.tenureMonths());
        if (request.remarks() != null) app.setRemarks(request.remarks());
        // Editing the application does NOT automatically clear the
        // awaitingCustomerResponse flag - the customer might still be in
        // the middle of addressing the branch officer's request. They have
        // to explicitly hit "Mark as Ready for Review" when they're done.
        return toResponse(applicationRepository.save(app));
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "submitApplicationFallback")
    public LoanApplicationResponse submitApplication(Long id) {
        LoanApplication app = findById(id);
        if (app.getStatus() != LoanApplicationStatus.DRAFT) {
            throw new BusinessException(
                    "Only DRAFT applications can be submitted. Current status: "
                            + app.getStatus());
        }
        app.setStatus(LoanApplicationStatus.SUBMITTED);
        // Moving past DRAFT - no longer waiting on the customer for anything.
        app.setAwaitingCustomerResponse(Boolean.FALSE);
        LoanApplication saved = applicationRepository.save(app);
        log.info("Application {} submitted", id);

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        Long analystId = (attrs != null)
                ? (Long) attrs.getRequest().getAttribute("userId")
                : null;
        if (analystId == null) {
            log.warn("userId missing from request context for application {}", id);
        }

        final Long finalAnalystId = analystId;
        final Long customerUserId = saved.getCustomer().getUserId();
        final Long applicationId = saved.getApplicationId();

        org.springframework.transaction.support.TransactionSynchronizationManager
                .registerSynchronization(
                        new org.springframework.transaction.support.TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                try {
                                    appraisalServiceClient.triggerAppraisal(
                                            new AppraisalTriggerRequest(id, finalAnalystId));
                                    log.info("Appraisal auto-triggered for application {}", id);
                                } catch (Exception e) {
                                    log.error("Appraisal trigger failed for application {} - {}",
                                            id, e.getMessage());
                                }
                                try {
                                    if (customerUserId != null) {
                                        notificationClient.sendNotification(
                                                new NotificationRequest(
                                                        customerUserId,
                                                        applicationId,
                                                        "Your loan application #" + applicationId
                                                                + " has been submitted successfully.",
                                                        "APPLICATION_STATUS",
                                                        "SUBMITTED"
                                                ));
                                    }
                                } catch (Exception e) {
                                    log.warn("Notification failed for application {}: {}",
                                            applicationId, e.getMessage());
                                }
                            }
                        }
                );

        return toResponse(saved);
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateApplicationStatusFallback")
    public LoanApplicationResponse updateApplicationStatus(Long id, StatusUpdateRequest request) {
        LoanApplication app = findById(id);
        LoanApplicationStatus current = app.getStatus();
        LoanApplicationStatus next = request.status();

        validateTransition(current, next);

        // ── Auto-trigger appraisal when moving to UNDER_REVIEW ────────────────
        if (next == LoanApplicationStatus.UNDER_REVIEW) {
            try {
                ServletRequestAttributes attrs =
                        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                Long analystId = (attrs != null)
                        ? (Long) attrs.getRequest().getAttribute("userId")
                        : null;
                if (analystId == null) {
                    throw new BusinessException("Cannot determine analyst - userId missing from request context.");
                }
                appraisalServiceClient.triggerAppraisal(
                        new AppraisalTriggerRequest(id, analystId));
                log.info("Appraisal auto-triggered for application {} by analyst {}", id, analystId);
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("Appraisal trigger failed for application {} - {}", id, e.getMessage());
                throw new BusinessException(
                        "Failed to trigger appraisal. Cannot move to UNDER_REVIEW.");
            }
        }

        // ── Block APPROVED if no Approved decision in ApprovalStage ──────────
        if (next == LoanApplicationStatus.APPROVED) {
            try {
                Boolean approved = appraisalServiceClient.isApproved(id);
                if (approved == null || !approved) {
                    throw new BusinessException(
                            "Cannot approve application " + id +
                                    " - no Approved decision found in appraisal stages.");
                }
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("Appraisal approval check failed for application {} - {}", id, e.getMessage());
                throw new BusinessException(
                        "Unable to verify appraisal decision. Cannot approve.");
            }
        }

        app.setStatus(next);
        if (request.remarks() != null) app.setRemarks(request.remarks());
        log.info("Application {} status changed from {} to {}", id, current, next);
        return toResponse(applicationRepository.save(app));
    }

    /**
     * Customer's confirmation that they've addressed the branch officer's
     * request for more info. Clearing the awaitingCustomerResponse flag
     * sends the application back into the branch officer's active DRAFT queue.
     *
     * Ownership is enforced: a CUSTOMER can only mark their own application.
     * BRANCH_OFFICER and ADMIN can also call this (e.g. if they spoke to the
     * customer over the phone and want to pull the app back themselves).
     */
    @Override
    @Transactional
    public LoanApplicationResponse markReadyForReview(Long id) {
        LoanApplication app = findById(id);

        if (app.getStatus() != LoanApplicationStatus.DRAFT) {
            throw new BusinessException(
                    "Only DRAFT applications can be marked ready for review. Current status: "
                            + app.getStatus());
        }

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String role = (String) attrs.getRequest().getAttribute("role");
            Long requestingUserId = (Long) attrs.getRequest().getAttribute("userId");
            if ("CUSTOMER".equals(role)) {
                Long ownerUserId = app.getCustomer().getUserId();
                if (requestingUserId == null
                        || ownerUserId == null
                        || !ownerUserId.equals(requestingUserId)) {
                    throw new BusinessException(
                            "You can only mark your own application as ready for review");
                }
            }
        }

        if (!Boolean.TRUE.equals(app.getAwaitingCustomerResponse())) {
            throw new BusinessException(
                    "Nothing to confirm - the branch officer isn't waiting for additional info on this application.");
        }

        app.setAwaitingCustomerResponse(Boolean.FALSE);
        LoanApplication saved = applicationRepository.save(app);
        log.info("Customer marked application {} as ready for review", id);
        return toResponse(saved);
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "updateRemarksFallback")
    public LoanApplicationResponse updateRemarks(Long id, String remarks) {
        LoanApplication app = findById(id);
        app.setRemarks(remarks);
        return toResponse(applicationRepository.save(app));
    }

    /**
     * Branch officer asks the customer for more information before submitting the
     * application for credit appraisal - typically when KYC/income docs are missing
     * or insufficient. The application stays in DRAFT (still the customer's to edit);
     * we just overwrite the remarks with the reason and fire a customer notification
     * carrying the same text. History lives in the notification stream, not in remarks.
     */
    @Override
    @Transactional
    public LoanApplicationResponse requestMoreInfoFromCustomer(Long id, String reason) {
        LoanApplication app = findById(id);
        if (app.getStatus() != LoanApplicationStatus.DRAFT) {
            throw new BusinessException(
                    "Can only request more info on DRAFT applications. Current status: "
                            + app.getStatus());
        }
        app.setRemarks(reason);
        app.setAwaitingCustomerResponse(Boolean.TRUE);
        LoanApplication saved = applicationRepository.save(app);
        log.info("Branch officer requested more info for application {}: {}", id, reason);

        // Fire customer notification. If the customer has no portal account
        // (userId is null - typically a branch-officer-created customer who
        // hasn't registered for the customer portal), the notification cannot
        // be delivered. We surface that loudly in the logs so the branch
        // officer knows to follow up by phone/email instead of relying on
        // the customer seeing the in-app notification.
        Long customerUserId = saved.getCustomer().getUserId();
        if (customerUserId == null) {
            log.warn("Application {} returned to customer {}, but that customer has no "
                            + "portal account (userId is null). Notification was NOT sent. "
                            + "Branch officer must follow up out-of-band.",
                    id, saved.getCustomer().getCustomerId());
        } else {
            try {
                notificationClient.sendNotification(new NotificationRequest(
                        customerUserId,
                        id,
                        "Your loan application #" + id
                                + " needs additional information from you before it can be submitted. "
                                + reason,
                        "APPLICATION_STATUS",
                        "DRAFT"
                ));
            } catch (Exception e) {
                log.warn("Notification failed for request-info on application {}: {}",
                        id, e.getMessage());
            }
        }

        return toResponse(saved);
    }

    @Override
    @Transactional
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "deleteApplicationFallback")
    public void deleteApplication(Long id) {
        LoanApplication app = findById(id);
        if (app.getStatus() != LoanApplicationStatus.DRAFT) {
            throw new BusinessException("Only DRAFT applications can be deleted. Current status: " + app.getStatus());
        }
        applicationRepository.delete(app);
        log.info("Deleted application {}", id);
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "checkEligibilityFallback")
    @Retry(name = SERVICE_NAME)
    public EligibilityResponse checkEligibility(Long id) {
        LoanApplication app = findById(id);
        Customer customer = app.getCustomer();
        List<String> failures = new ArrayList<>();

        if (customer.getCustomerStatus() == CustomerStatus.BLACKLISTED) {
            failures.add("Customer is blacklisted");
        }
        if (customer.getCustomerStatus() == CustomerStatus.CLOSED) {
            failures.add("Customer account is closed");
        }
        if (customer.getKycStatus() != KYCStatus.VERIFIED) {
            failures.add("KYC not verified (status: " + customer.getKycStatus() + ")");
        }
        int age = Period.between(customer.getDob(), LocalDate.now()).getYears();
        if (age < 18) failures.add("Customer must be 18+ years old");
        if (age > 70) failures.add("Customer exceeds maximum eligible age of 70");
        if (app.getRequestedAmount().compareTo(BigDecimal.valueOf(1000)) < 0) {
            failures.add("Requested amount is below minimum threshold of 1000");
        }
        if (app.getTenureMonths() < 1 || app.getTenureMonths() > 360) {
            failures.add("Tenure must be between 1 and 360 months");
        }
        long docCount = documentRepository.countByLoanApplicationApplicationId(id);
        if (docCount == 0) {
            failures.add("At least one supporting document must be uploaded");
        }

        boolean eligible = failures.isEmpty();
        return new EligibilityResponse(eligible, failures,
                eligible ? "Application is eligible for processing" : "Application has eligibility issues");
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getApplicationStatisticsFallback")
    @Retry(name = SERVICE_NAME)
    public Map<String, Object> getApplicationStatistics() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", applicationRepository.count());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (LoanApplicationStatus s : LoanApplicationStatus.values()) {
            byStatus.put(s.name(), applicationRepository.countByStatus(s));
        }
        stats.put("byStatus", byStatus);
        return stats;
    }

    @Override
    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "getDocumentsByApplicationFallback")
    @Retry(name = SERVICE_NAME)
    public List<LoanDocumentResponse> getDocumentsByApplication(Long id) {
        findById(id);
        return documentRepository.findByLoanApplicationApplicationId(id).stream()
                .map(doc -> new LoanDocumentResponse(
                        doc.getDocumentId(),
                        doc.getLoanApplication().getApplicationId(),
                        doc.getDocumentType().name(),
                        doc.getFileUri(),
                        doc.getOriginalFileName(),
                        doc.getContentType(),
                        doc.getFileSize(),
                        doc.getUploadedDate(),
                        doc.getVerificationStatus().name(),
                        doc.getVerificationRemarks(),
                        doc.getVerifiedDate()
                ))
                .collect(Collectors.toList());
    }

    private LoanApplication findById(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Loan application not found: " + id));
    }

    private void validateTransition(LoanApplicationStatus current, LoanApplicationStatus next) {
        Map<LoanApplicationStatus, List<LoanApplicationStatus>> allowed = Map.of(
                LoanApplicationStatus.DRAFT, List.of(LoanApplicationStatus.SUBMITTED),
                LoanApplicationStatus.SUBMITTED, List.of(LoanApplicationStatus.UNDER_REVIEW, LoanApplicationStatus.REJECTED),
                // UNDER_REVIEW → DRAFT happens when approver clicks "Return for More Info":
                // ownership goes back to the customer to add the missing details.
                LoanApplicationStatus.UNDER_REVIEW, List.of(LoanApplicationStatus.APPROVED, LoanApplicationStatus.REJECTED, LoanApplicationStatus.DRAFT),
                LoanApplicationStatus.APPROVED, Collections.emptyList(),
                LoanApplicationStatus.REJECTED, Collections.emptyList()
        );
        List<LoanApplicationStatus> permittedNextStates = allowed.getOrDefault(current, Collections.emptyList());
        if (!permittedNextStates.contains(next)) {
            throw new BusinessException("Invalid status transition from " + current + " to " + next +
                    ". Allowed: " + permittedNextStates);
        }
    }

    private LoanApplicationResponse toResponse(LoanApplication app) {
        return new LoanApplicationResponse(
                app.getApplicationId(),
                app.getCustomer().getCustomerId(),
                app.getCustomer().getName(),
                app.getCustomer().getContactInfo(),
                app.getCustomer().getCustomerStatus() != null
                        ? app.getCustomer().getCustomerStatus().name()
                        : null,
                app.getProductId(),
                app.getRequestedAmount(),
                app.getTenureMonths(),
                app.getApplicationDate(),
                app.getStatus().name(),
                app.getRemarks(),
                app.getDocuments().size(),
                Boolean.TRUE.equals(app.getAwaitingCustomerResponse())
        );
    }

    // ─── CIRCUIT BREAKER FALLBACK METHODS ────────────────────────────────────

    private LoanApplicationResponse createApplicationFallback(LoanApplicationRequest request, Throwable t) {
        log.error("Circuit breaker triggered for createApplication: {}", t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private List<LoanApplicationResponse> getAllApplicationsFallback(Throwable t) {
        log.error("Circuit breaker triggered for getAllApplications: {}", t.getMessage());
        return Collections.emptyList();
    }

    private LoanApplicationResponse getApplicationByIdFallback(Long id, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationById [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private List<LoanApplicationResponse> getApplicationsByCustomerFallback(Long customerId, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationsByCustomer [{}]: {}", customerId, t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanApplicationResponse> getApplicationsByStatusFallback(LoanApplicationStatus status, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationsByStatus [{}]: {}", status, t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanApplicationResponse> getApplicationsByProductFallback(Long productId, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationsByProduct [{}]: {}", productId, t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanApplicationResponse> getApplicationsByDateRangeFallback(LocalDate from, LocalDate to, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationsByDateRange: {}", t.getMessage());
        return Collections.emptyList();
    }

    private List<LoanApplicationResponse> getApplicationsByAmountRangeFallback(BigDecimal min, BigDecimal max, Throwable t) {
        log.error("Circuit breaker triggered for getApplicationsByAmountRange: {}", t.getMessage());
        return Collections.emptyList();
    }

    private LoanApplicationResponse updateApplicationFallback(Long id, LoanApplicationUpdateRequest request, Throwable t) {
        log.error("Circuit breaker triggered for updateApplication [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private LoanApplicationResponse submitApplicationFallback(Long id, Throwable t) {
        log.error("Circuit breaker triggered for submitApplication [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private LoanApplicationResponse updateApplicationStatusFallback(Long id, StatusUpdateRequest request, Throwable t) {
        log.error("Circuit breaker triggered for updateApplicationStatus [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private LoanApplicationResponse updateRemarksFallback(Long id, String remarks, Throwable t) {
        log.error("Circuit breaker triggered for updateRemarks [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private void deleteApplicationFallback(Long id, Throwable t) {
        log.error("Circuit breaker triggered for deleteApplication [{}]: {}", id, t.getMessage());
        throw new BusinessException("Loan application service is temporarily unavailable. Please try again later.");
    }

    private EligibilityResponse checkEligibilityFallback(Long id, Throwable t) {
        log.error("Circuit breaker triggered for checkEligibility [{}]: {}", id, t.getMessage());
        throw new BusinessException("Eligibility check is temporarily unavailable. Please try again later.");
    }

    private Map<String, Object> getApplicationStatisticsFallback(Throwable t) {
        log.error("Circuit breaker triggered for getApplicationStatistics: {}", t.getMessage());
        return Map.of("error", "Statistics temporarily unavailable");
    }

    private List<LoanDocumentResponse> getDocumentsByApplicationFallback(Long id, Throwable t) {
        log.error("Circuit breaker triggered for getDocumentsByApplication [{}]: {}", id, t.getMessage());
        return Collections.emptyList();
    }

    public LoanApplicationResponse getApplicationByIdInternal(Long id) {
        return toResponse(findById(id));
    }
    @Override
    @Transactional
    public LoanApplicationResponse updateApplicationStatusInternal(
            Long id, InternalStatusUpdateRequest request) {
        LoanApplication app = findById(id);
        LoanApplicationStatus next = LoanApplicationStatus.valueOf(request.status());
        LoanApplicationStatus current = app.getStatus();

        // Allowed internal transitions (called by other services, never by humans):
        //   • UNDER_REVIEW    → set by appraisal-service when it auto-triggers
        //   • APPROVED        → set by appraisal-service on Approved decision
        //   • REJECTED        → set by appraisal-service on Rejected decision
        //   • DRAFT           → set by appraisal-service on SentBack decision
        //                       (rewinds UNDER_REVIEW back to the customer)
        if (next != LoanApplicationStatus.APPROVED
                && next != LoanApplicationStatus.REJECTED
                && next != LoanApplicationStatus.UNDER_REVIEW
                && next != LoanApplicationStatus.DRAFT) {
            throw new BusinessException(
                    "Internal status update only supports APPROVED, REJECTED, UNDER_REVIEW or DRAFT");
        }

        validateTransition(current, next);

        // ── Capture BEFORE save while customer is definitely loaded ──────────
        Long customerUserId = app.getCustomer().getUserId();
        log.info("DEBUG NT-2 - customerUserId={} next={}", customerUserId, next);
        app.setStatus(next);
        if (request.remarks() != null) app.setRemarks(request.remarks());
        log.info("Application {} internally updated from {} to {}", id, current, next);
        applicationRepository.save(app);

        // ── Notify customer ───────────────────────────────────────────────────
        // Note: when next == DRAFT we send a richer "returned for more info" message
        // that includes the approver's remarks (passed in InternalStatusUpdateRequest).
        try {
            if (customerUserId != null) {
                String reason = (request.remarks() != null && !request.remarks().isBlank())
                        ? request.remarks() : null;
                String msg = switch (next) {
                    case UNDER_REVIEW -> "Your loan application #" + id
                            + " is now under review by the credit approver.";
                    case APPROVED -> "Congratulations! Your loan application #"
                            + id + " has been approved by the credit approver."
                            + (reason != null ? " Remarks: " + reason : "");
                    case REJECTED -> "Your loan application #" + id
                            + " has been rejected by the credit approver."
                            + (reason != null ? " Reason: " + reason : "");
                    case DRAFT -> "Your loan application #" + id
                            + " was returned for more info by the credit approver. "
                            + (reason != null ? reason
                                : "Please review and resubmit with additional info.");
                    default -> null;
                };
                if (msg != null) {
                    notificationClient.sendNotification(new NotificationRequest(
                            customerUserId, id, msg, "APPLICATION_STATUS", next.name()
                    ));
                }
            }
        } catch (Exception e) {
            log.warn("Notification failed for application {}: {}", id, e.getMessage());
        }

        return toResponse(findById(id));
    }
    @Override
    public Long getCustomerUserIdByApplication(Long applicationId) {
        return findById(applicationId).getCustomer().getUserId();
    }

    @Override
    public Long getCustomerIdByApplication(Long applicationId) {
        return findById(applicationId).getCustomer().getCustomerId();
    }
}
