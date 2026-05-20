package com.loan.appraisal_service.dto;

public class InternalStatusUpdateRequest {
    private String status;
    private String remarks;

    public InternalStatusUpdateRequest() {}

    public InternalStatusUpdateRequest(String status, String remarks) {
        this.status = status;
        this.remarks = remarks;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
