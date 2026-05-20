package com.loancore360.m22.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Feign client to loan-account-and-disburse-service.
 *
 * Used by LoanApplicationServiceImpl.createApplication as a defense-in-depth
 * check: even if customer.customerStatus is still ACTIVE in our local DB
 * (the BLACKLIST propagation is async and may lag), this hop queries the
 * live loan portfolio. If the customer has any NPA loan, we block the
 * application AND heal the local BLACKLIST flag in the same call.
 *
 * The target endpoint is authenticated()-only and lives under /internal/**,
 * so the inbound JWT propagated by FeignClientConfig is sufficient.
 */
@FeignClient(name = "loanaccountanddisbursement")
public interface LoanAccountClient {

    @GetMapping("/loanaccount/internal/customer/{customerId}/has-npa")
    Boolean customerHasNpa(@PathVariable("customerId") Long customerId);
}
