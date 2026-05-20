package com.loanAccountandDisbursement.client;

import com.loanAccountandDisbursement.config.FeignClientConfig;
import com.loanAccountandDisbursement.dto.LoanAppApiResponse;
import com.loanAccountandDisbursement.dto.LoanAppListApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "loancore360-m22",
        configuration = FeignClientConfig.class
)
public interface LoanApplicationClient {

    @GetMapping("/api/v1/applications/internal/{id}")
    LoanAppApiResponse getApplication(@PathVariable Long id);

    @GetMapping("/api/v1/applications/internal/{id}/customer-user-id")
    ResponseEntity<Long> getCustomerUserId(@PathVariable("id") Long applicationId);

    /**
     * List every application owned by a given customer. We bounce through
     * this so we can find which LoanAccount rows belong to a customer -
     * LoanAccount itself only stores applicationId, not customerId.
     *
     * The inbound JWT is forwarded by FeignClientConfig, so the call is
     * authenticated as the user who originated the request - and the
     * downstream security on this endpoint allows CUSTOMER / BRANCH_OFFICER /
     * APPROVER / OPERATIONS / ADMIN.
     */
    @GetMapping("/api/v1/applications/customer/{customerId}")
    LoanAppListApiResponse getApplicationsByCustomer(@PathVariable Long customerId);

    // Cheap status probe used before booking a loan account. Returns one of
    // "ACTIVE" / "BLACKLISTED" / "CLOSED". A BLACKLISTED customer
    // (typically post-NPA) cannot have new loan accounts created even from
    // previously-approved applications - createLoanAccount throws 422 if
    // the status comes back BLACKLISTED.
    @GetMapping("/api/v1/customers/internal/{id}/status")
    String getCustomerStatus(@PathVariable("id") Long customerId);
}
