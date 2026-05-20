package com.loanAccountandDisbursement.service;

import com.loanAccountandDisbursement.dto.LoanAccountDTO;
import com.loanAccountandDisbursement.entity.LoanAccount;

import java.util.List;

public interface LoanAccountService {
    LoanAccount createLoanAccount(LoanAccountDTO dto);
    LoanAccount getLoanAccount(Long id);
    List<LoanAccount> getAllLoans();
    List<LoanAccount> getLoansByCustomer(Long customerId);
    LoanAccount updateStatus(Long id, String status); // ← Chain 5 & 7
    /** True iff the customer has at least one loan_account row with status = NPA. */
    boolean customerHasAnyNpaLoan(Long customerId);
}