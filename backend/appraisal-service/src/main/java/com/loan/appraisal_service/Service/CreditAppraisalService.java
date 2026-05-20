package com.loan.appraisal_service.Service;

import com.loan.appraisal_service.dto.AppraisalResponse;
import com.loan.appraisal_service.dto.InternalStatusUpdateRequest;
import com.loan.appraisal_service.entity.CreditAppraisal;
import com.loan.appraisal_service.enums.RiskLevel;
import com.loan.appraisal_service.exception.AppraisalNotFoundException;
import com.loan.appraisal_service.exception.DuplicateAppraisalException;
import com.loan.appraisal_service.repository.CreditAppraisalRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Service
@Slf4j
public class CreditAppraisalService {

    private final CreditAppraisalRepository creditAppraisalRepository;
    private final RestClient restClient;
    private final LoadBalancerClient loadBalancerClient;

    public CreditAppraisalService(CreditAppraisalRepository creditAppraisalRepository,
                                  RestClient restClient,
                                  LoadBalancerClient loadBalancerClient) {
        this.creditAppraisalRepository = creditAppraisalRepository;
        this.restClient = restClient;
        this.loadBalancerClient = loadBalancerClient;
    }

    private String resolveBaseUrl(String serviceId) {
        ServiceInstance instance = loadBalancerClient.choose(serviceId);
        if (instance == null) throw new IllegalStateException("No instance for: " + serviceId);
        return instance.getUri().toString();
    }

    /**
     * Reads the JWT from the inbound request so we can forward it on any
     * outbound RestClient call. Returns null when no servlet request is in
     * scope (e.g. afterCommit callback that fires after the response, or a
     * scheduled task).
     */
    private String currentBearerToken() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) return null;
        String h = attrs.getRequest().getHeader("Authorization");
        return (h != null && !h.isBlank()) ? h : null;
    }

    @Transactional
    public AppraisalResponse submitAppraisal(CreditAppraisal appraisal) {
        if (creditAppraisalRepository.findByApplicationId(appraisal.getApplicationId()).isPresent()) {
            throw new DuplicateAppraisalException(appraisal.getApplicationId());
        }
        appraisal.setAppraisedDate(LocalDate.now());
        CreditAppraisal saved = creditAppraisalRepository.save(appraisal);
        return toResponse(saved);
    }

    public AppraisalResponse getAppraisalByApplicationId(Long applicationId) {
        CreditAppraisal appraisal = creditAppraisalRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new AppraisalNotFoundException(applicationId));
        return toResponse(appraisal);
    }

    /**
     * Called by loan-app-mngmt-service after the branch officer submits an application.
     *
     * Responsibility: flip the loan application's status from SUBMITTED to UNDER_REVIEW
     * so the approver sees it in their queue.
     *
     * Previously this method also created a placeholder appraisal row with score=0
     * and remarks="Pending review", but that caused two problems:
     *   1. The placeholder occupied the unique (applicationId) slot, so the approver's
     *      subsequent POST /appraisal/submit failed with "Appraisal already exists".
     *   2. The real score/remarks never got persisted (no PUT endpoint to update).
     *
     * Now the real appraisal row is only created when the approver actually submits it.
     */
    @Transactional
    public AppraisalResponse triggerAppraisal(Long applicationId, Long analystId) {
        // Flip the application to UNDER_REVIEW via loan-app-mngmt-service.
        // That service is the single source of truth for customer-facing
        // status-change notifications - it will send the UNDER_REVIEW
        // message itself (see updateApplicationStatusInternal). We must NOT
        // send a parallel notification from here; doing so was the
        // duplicate "branch officer" / "credit approver" bell entry that
        // confused customers earlier.
        //
        // If the patch fails (loan-app-mngmt down, JWT invalid, validation
        // refusal, etc) we surface a 502 - silently swallowing it left the
        // approver's queue empty with no clue why.
        try {
            String baseUrl = resolveBaseUrl("loancore360-m22");
            String bearer = currentBearerToken();
            var spec = restClient.patch()
                    .uri(baseUrl + "/api/v1/applications/internal/" + applicationId + "/status");
            if (bearer != null) spec = spec.header("Authorization", bearer);
            spec.body(new InternalStatusUpdateRequest("UNDER_REVIEW", "Appraisal initiated"))
                    .retrieve()
                    .toBodilessEntity();
            log.info("Application {} moved to UNDER_REVIEW", applicationId);
        } catch (Exception e) {
            log.error("Failed to move application {} to UNDER_REVIEW: {}",
                    applicationId, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not move application " + applicationId
                            + " to UNDER_REVIEW (" + e.getMessage() + "). "
                            + "Verify loan-app-mngmt-service is reachable.");
        }

        // No appraisal row is created here on purpose - that's the approver's job
        // when they hit POST /appraisal/submit. Return an empty placeholder response
        // so the trigger caller has a non-null reply.
        return new AppraisalResponse(null, applicationId, analystId, null, null, null, null);
    }

    private AppraisalResponse toResponse(CreditAppraisal appraisal) {
        return new AppraisalResponse(
                appraisal.getAppraisalId(),
                appraisal.getApplicationId(),
                appraisal.getAnalystId(),
                appraisal.getScore(),
                appraisal.getRemarks(),
                appraisal.getAppraisedDate(),
                calculateRiskLevel(appraisal.getScore())
        );
    }

    /**
     * Risk band classification for a credit score on the 0-1000 scale.
     * Thresholds mirror the conventions of bureau scores (e.g. CIBIL/Experian):
     *   - 750 and above:        LOW risk (good/excellent borrower)
     *   - 500 to 749 inclusive: MEDIUM risk (fair, requires careful review)
     *   - Below 500:            HIGH risk (poor history, recommend caution)
     */
    private RiskLevel calculateRiskLevel(int score) {
        if (score >= 750) return RiskLevel.LOW;
        if (score >= 500) return RiskLevel.MEDIUM;
        return RiskLevel.HIGH;
    }
}