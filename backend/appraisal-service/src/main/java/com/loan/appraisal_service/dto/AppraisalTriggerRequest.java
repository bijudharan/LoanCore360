package com.loan.appraisal_service.dto;

public class AppraisalTriggerRequest {
    private Long applicationId;
    private Long analystId;

    public AppraisalTriggerRequest() {}

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public Long getAnalystId() { return analystId; }
    public void setAnalystId(Long analystId) { this.analystId = analystId; }
}