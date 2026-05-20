package com.loan.appraisal_service.dto;

import com.loan.appraisal_service.enums.Decision;

import java.time.LocalDateTime;

public class ApprovalResponse {

    private Long stageId;
    private Long applicationId;
    private Long approverId;
    private String stageName;
    private Decision decision;
    private LocalDateTime decisionDate;
    private String notes;

    public ApprovalResponse(Long stageId, Long applicationId, Long approverId,
                             String stageName, Decision decision,
                             LocalDateTime decisionDate, String notes) {
        this.stageId = stageId;
        this.applicationId = applicationId;
        this.approverId = approverId;
        this.stageName = stageName;
        this.decision = decision;
        this.decisionDate = decisionDate;
        this.notes = notes;
    }

    public Long getStageId() { return stageId; }
    public Long getApplicationId() { return applicationId; }
    public Long getApproverId() { return approverId; }
    public String getStageName() { return stageName; }
    public Decision getDecision() { return decision; }
    public LocalDateTime getDecisionDate() { return decisionDate; }
    public String getNotes() { return notes; }
}
