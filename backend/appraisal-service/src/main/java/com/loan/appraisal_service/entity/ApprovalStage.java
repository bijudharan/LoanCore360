package com.loan.appraisal_service.entity;

import com.loan.appraisal_service.enums.Decision;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Entity
@Table(name = "ApprovalStage")
public class ApprovalStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "StageID")
    private Long stageId;

    @NotNull(message = "ApplicationID is required")
    @Column(name = "ApplicationID", nullable = false)
    private Long applicationId;

    @NotNull(message = "ApproverID is required")
    @Column(name = "ApproverID", nullable = false)
    private Long approverId;

    @NotBlank(message = "StageName is required")
    @Size(max = 50, message = "StageName must not exceed 50 characters")
    @Column(name = "StageName", nullable = false, length = 50)
    private String stageName;

    @Enumerated(EnumType.STRING)
    @Column(name = "Decision", nullable = false)
    private Decision decision = Decision.Pending;

    @Column(name = "DecisionDate")
    private LocalDateTime decisionDate;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    @Column(name = "Notes", length = 500)
    private String notes;

    public ApprovalStage() {}

    public ApprovalStage(Long stageId, Long applicationId, Long approverId,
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
    public void setStageId(Long stageId) { this.stageId = stageId; }

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }

    public String getStageName() { return stageName; }
    public void setStageName(String stageName) { this.stageName = stageName; }

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }

    public LocalDateTime getDecisionDate() { return decisionDate; }
    public void setDecisionDate(LocalDateTime decisionDate) { this.decisionDate = decisionDate; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
