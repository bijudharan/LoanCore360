package com.loanAccountandDisbursement.dto;

import lombok.Data;

import java.util.List;

/**
 * Mirror of loan-app-mngmt-service's ApiResponse envelope when the payload
 * is a list. Used by LoanApplicationClient.getApplicationsByCustomer().
 */
@Data
public class LoanAppListApiResponse {
    private boolean success;
    private String message;
    private List<LoanAppResponse> data;
}
