package com.loanAccountandDisbursement.service;

import com.loanAccountandDisbursement.dto.DisbursementDTO;

import java.util.List;

public interface DisbursementService {
    DisbursementDTO disburseLoan(DisbursementDTO dto);
    void closeDisbursement(Long disbursementId);
    void closeDisbursementByLoanAccount(Long loanAccountId);

    /** Every disbursement, newest first - Operations history page. */
    List<DisbursementDTO> getAllDisbursements();

    /** Disbursements for one loan account, newest first. */
    List<DisbursementDTO> getDisbursementsForLoan(Long loanAccountId);

    /** True iff cumulative POSTED disbursement >= sanctioned amount. */
    boolean isFullyDisbursed(Long loanAccountId);
}
