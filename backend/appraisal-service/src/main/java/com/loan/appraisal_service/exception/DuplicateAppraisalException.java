package com.loan.appraisal_service.exception;

public class DuplicateAppraisalException extends RuntimeException {
    public DuplicateAppraisalException(Long applicationId) {
        super("Appraisal already exists for applicationId: " + applicationId);
    }
}
