package com.loan.appraisal_service.Service;

import com.loan.appraisal_service.dto.ApprovalResponse;
import com.loan.appraisal_service.dto.InternalStatusUpdateRequest;
import com.loan.appraisal_service.entity.ApprovalStage;
import com.loan.appraisal_service.enums.Decision;
import com.loan.appraisal_service.exception.InvalidDecisionException;
import com.loan.appraisal_service.repository.ApprovalStageRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ApprovalStageService {

    private final ApprovalStageRepository approvalStageRepository;
    private final RestClient restClient;
    private final LoadBalancerClient loadBalancerClient;

    public ApprovalStageService(ApprovalStageRepository approvalStageRepository,
                                RestClient restClient,
                                LoadBalancerClient loadBalancerClient) {
        this.approvalStageRepository = approvalStageRepository;
        this.restClient = restClient;
        this.loadBalancerClient = loadBalancerClient;
    }

    private String resolveBaseUrl(String serviceId) {
        ServiceInstance instance = loadBalancerClient.choose(serviceId);
        if (instance == null) throw new IllegalStateException("No instance for: " + serviceId);
        return instance.getUri().toString();
    }

    /**
     * Reads the JWT off the inbound request so we can forward it on any
     * outbound RestClient call. Returns null when no servlet request is in
     * scope (e.g. an async or scheduled task) - callers should fall back
     * gracefully in that case.
     */
    private String currentBearerToken() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) return null;
        String h = attrs.getRequest().getHeader("Authorization");
        return (h != null && !h.isBlank()) ? h : null;
    }

    /**
     * Calls loan-app-mngmt-service's internal status-update endpoint with the
     * caller's JWT forwarded. The downstream's GatewayHeaderFilter parses the
     * token and reconstructs the SecurityContext as the original user - which
     * is essential so the downstream notification (also a service-to-service
     * Feign hop) carries the same identity and isn't 401'd by
     * notification-service.
     */
    private void patchInternalStatus(Long applicationId, String status, String remarks) {
        String baseUrl = resolveBaseUrl("loancore360-m22");
        String bearer = currentBearerToken();
        var spec = restClient.patch()
                .uri(baseUrl + "/api/v1/applications/internal/"
                        + applicationId + "/status");
        if (bearer != null) spec = spec.header("Authorization", bearer);
        spec.body(new InternalStatusUpdateRequest(status, remarks))
                .retrieve()
                .toBodilessEntity();
    }

    @Transactional
    public ApprovalResponse recordDecision(ApprovalStage stage) {
        Optional<ApprovalStage> existing = approvalStageRepository
                .findByApplicationIdAndStageName(
                        stage.getApplicationId(), stage.getStageName());

        ApprovalStage saved;

        if (existing.isPresent()) {
            ApprovalStage current = existing.get();
            if (current.getDecision() == Decision.Approved
                    || current.getDecision() == Decision.Rejected) {
                throw new InvalidDecisionException(
                        "Decision already finalized as " + current.getDecision() +
                                " for stage: " + stage.getStageName() +
                                ". Cannot be changed.");
            }
            current.setDecision(stage.getDecision());
            current.setNotes(stage.getNotes());
            current.setApproverId(stage.getApproverId());
            current.setDecisionDate(LocalDateTime.now());
            saved = approvalStageRepository.save(current);
        } else {
            stage.setDecisionDate(LocalDateTime.now());
            saved = approvalStageRepository.save(stage);
        }

        // For every terminal decision (Approved / Rejected / SentBack) we
        // flip the loan application's status through loan-app-mngmt-service's
        // internal endpoint. That service is the single source of truth for
        // customer-facing status-change notifications - it picks the right
        // message per status (APPROVED / REJECTED / DRAFT) and includes the
        // approver's remarks where relevant. We do NOT send a parallel
        // notification from here; that's what caused the duplicate
        // "approved by the branch officer" message in the bell.
        //
        // The patch call used to be wrapped in catch+log+continue, which is
        // why the approver would see a green toast but the customer's app
        // state never changed: the approver had no way to know the downstream
        // hop failed. We now propagate as 502 so the UI shows the real error.
        String targetStatus;
        String fallbackReason;
        if (saved.getDecision() == Decision.Approved) {
            targetStatus = "APPROVED";
            fallbackReason = "Approved by credit approver";
        } else if (saved.getDecision() == Decision.SentBack) {
            // "Return for More Info" → DRAFT; ownership returns to the customer.
            targetStatus = "DRAFT";
            fallbackReason = "Please review and resubmit with additional info.";
        } else if (saved.getDecision() == Decision.Rejected) {
            targetStatus = "REJECTED";
            fallbackReason = "Rejected by credit approver";
        } else {
            // Pending / unknown - no status flip needed.
            return toResponse(saved);
        }

        String reason = (saved.getNotes() != null && !saved.getNotes().isBlank())
                ? saved.getNotes()
                : fallbackReason;
        try {
            patchInternalStatus(saved.getApplicationId(), targetStatus, reason);
            log.info("Application {} moved to {}", saved.getApplicationId(), targetStatus);
        } catch (Exception e) {
            log.error("Failed to move application {} to {}: {}",
                    saved.getApplicationId(), targetStatus, e.getMessage(), e);
            // @Transactional on this method means the ApprovalStage row
            // ALSO rolls back, so the approver can retry the decision
            // cleanly instead of being stuck with a half-recorded state.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not update application " + saved.getApplicationId()
                            + " to " + targetStatus + " (" + e.getMessage()
                            + "). Decision was NOT recorded. Please retry; if "
                            + "the issue persists, verify loan-app-mngmt-service "
                            + "is reachable.");
        }

        return toResponse(saved);
    }

    public boolean hasApprovedDecision(Long applicationId) {
        return approvalStageRepository
                .existsByApplicationIdAndDecision(applicationId, Decision.Approved);
    }

    public List<ApprovalResponse> getStagesByApplicationId(Long applicationId) {
        return approvalStageRepository.findByApplicationId(applicationId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private ApprovalResponse toResponse(ApprovalStage stage) {
        return new ApprovalResponse(
                stage.getStageId(),
                stage.getApplicationId(),
                stage.getApproverId(),
                stage.getStageName(),
                stage.getDecision(),
                stage.getDecisionDate(),
                stage.getNotes()
        );
    }
}