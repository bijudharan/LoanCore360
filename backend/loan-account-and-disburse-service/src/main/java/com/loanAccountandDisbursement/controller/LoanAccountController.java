package com.loanAccountandDisbursement.controller;

import com.loanAccountandDisbursement.dto.DisbursementDTO;
import com.loanAccountandDisbursement.dto.LoanAccountDTO;
import com.loanAccountandDisbursement.dto.StatusUpdateRequest;
import com.loanAccountandDisbursement.entity.LoanAccount;
import com.loanAccountandDisbursement.service.LoanAccountService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/loanaccount")
public class LoanAccountController {

    private final LoanAccountService service;

    public LoanAccountController(
            LoanAccountService service) {

        this.service = service;
    }

    @PostMapping("/create")
    public LoanAccount createLoan(@RequestBody LoanAccountDTO dto) {

        return service.createLoanAccount(dto);
    }

    // List all loan accounts - used by the Operations dashboard and Loan Accounts page.
    @GetMapping
    public List<LoanAccount> getAllLoans() {
        return service.getAllLoans();
    }

    // Loan accounts belonging to a single customer. Powers the customer's
    // "My Loans" page; also useful to branch / ops / approver when reviewing
    // a customer's history.
    @GetMapping("/customer/{customerId}")
    public List<LoanAccount> getLoansByCustomer(@PathVariable Long customerId) {
        return service.getLoansByCustomer(customerId);
    }

    @GetMapping("/{id}")
    public LoanAccount getLoan(@PathVariable Long id) {

        return service.getLoanAccount(id);
    }

    // ── Chain 5 & 7 - auto-close and NPA flip ────────────────────────────────
    @PostMapping("/{id}/status")
    public LoanAccount updateStatus(@PathVariable Long id,
                                    @RequestBody StatusUpdateRequest request) {
        return service.updateStatus(id, request.getStatus());
    }
    // ── Chain 7 - internal NPA flip from delinquency-service ─────────────────
    @PostMapping("/internal/{id}/status")
    public LoanAccount updateStatusInternal(@PathVariable Long id,
                                            @RequestBody StatusUpdateRequest request) {
        return service.updateStatus(id, request.getStatus());
    }

    @GetMapping("/internal/{id}")
    public LoanAccount getLoanAccountInternal(@PathVariable Long id) {
        return service.getLoanAccount(id);
    }

    // Internal: list every loan account belonging to a customer. Used by
    // delinquency-collection-npa-service to propagate NPA across all loans of
    // a single customer when one of them defaults. authenticated() only - no
    // role check - same pattern as the rest of /internal/**.
    @GetMapping("/internal/by-customer/{customerId}")
    public List<LoanAccount> getLoansByCustomerInternal(@PathVariable Long customerId) {
        return service.getLoansByCustomer(customerId);
    }

    // Internal: list every loan account in the system. Used by the
    // delinquency service's sync-all sweep so it can iterate, recompute
    // DPD for each loan, and flip NPAs where appropriate. authenticated()
    // only - same pattern as the rest of /internal/**.
    @GetMapping("/internal/all")
    public List<LoanAccount> getAllLoansInternal() {
        return service.getAllLoans();
    }

    // Internal: cheap boolean probe - true iff the customer has at least
    // one loan_account row with status = NPA. Used by loan-app-mngmt-service's
    // createApplication as a defense-in-depth check that doesn't rely on
    // the (potentially stale) customer.customerStatus BLACKLIST flag.
    // Cheaper than returning the whole list when the caller only wants the
    // verdict.
    @GetMapping("/internal/customer/{customerId}/has-npa")
    public Boolean customerHasAnyNpaLoan(@PathVariable Long customerId) {
        return service.customerHasAnyNpaLoan(customerId);
    }
}
