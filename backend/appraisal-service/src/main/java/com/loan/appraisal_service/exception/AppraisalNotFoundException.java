package com.loan.appraisal_service.exception;

public class AppraisalNotFoundException extends RuntimeException {
    public AppraisalNotFoundException(Long applicationId) {
        super("Appraisal not found for applicationId: " + applicationId);
    }
}
