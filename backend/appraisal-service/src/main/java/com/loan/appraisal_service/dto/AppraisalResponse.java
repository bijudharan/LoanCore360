package com.loan.appraisal_service.dto;

import com.loan.appraisal_service.enums.RiskLevel;

import java.time.LocalDate;

public class AppraisalResponse {

    private Long appraisalId;
    private Long applicationId;
    private Long analystId;
    private Integer score;
    private String remarks;
    private LocalDate appraisedDate;
    private RiskLevel riskLevel;

    public AppraisalResponse(Long appraisalId, Long applicationId, Long analystId,
                              Integer score, String remarks, LocalDate appraisedDate,
                              RiskLevel riskLevel) {
        this.appraisalId = appraisalId;
        this.applicationId = applicationId;
        this.analystId = analystId;
        this.score = score;
        this.remarks = remarks;
        this.appraisedDate = appraisedDate;
        this.riskLevel = riskLevel;
    }

    public Long getAppraisalId() { return appraisalId; }
    public Long getApplicationId() { return applicationId; }
    public Long getAnalystId() { return analystId; }
    public Integer getScore() { return score; }
    public String getRemarks() { return remarks; }
    public LocalDate getAppraisedDate() { return appraisedDate; }
    public RiskLevel getRiskLevel() { return riskLevel; }
}
