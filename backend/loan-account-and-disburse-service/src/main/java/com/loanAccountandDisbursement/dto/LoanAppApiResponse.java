package com.loanAccountandDisbursement.dto;

import lombok.Data;

@Data
public class LoanAppApiResponse {
    private boolean success;
    private String message;
    private LoanAppResponse data;
}