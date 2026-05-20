package Delinquency_Collections_NPAModule.client;

import Delinquency_Collections_NPAModule.config.FeignClientConfig;
import Delinquency_Collections_NPAModule.dto.LoanAccountInfo;
import Delinquency_Collections_NPAModule.dto.LoanAccountStatusRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@FeignClient(
        name = "loanaccountanddisbursement",
        configuration = FeignClientConfig.class
)
public interface LoanAccountClient {

    @PostMapping("/loanaccount/internal/{id}/status")
    void updateLoanStatus(@PathVariable Long id,
                          @RequestBody LoanAccountStatusRequest request);

    // Read-only lookup used to enrich delinquency responses with customerName
    // and to walk to the application that owns this loan (for notifications
    // and for cross-loan NPA propagation).
    @GetMapping("/loanaccount/internal/{id}")
    LoanAccountInfo getLoanAccountInternal(@PathVariable Long id);

    // Cross-loan NPA propagation: when one of a customer's loans goes NPA,
    // we fetch every other loan they hold and flip those too. The endpoint
    // is authenticated() in loan-account-and-disburse-service - no extra
    // role grant needed since this Feign call propagates the inbound JWT.
    @GetMapping("/loanaccount/internal/by-customer/{customerId}")
    List<LoanAccountInfo> getLoansByCustomerInternal(@PathVariable Long customerId);

    // End-of-day sweep: every loan in the system. The delinquency service
    // walks this list, recomputes DPD against each loan's schedule, and
    // flips NPAs / propagates to siblings where appropriate.
    @GetMapping("/loanaccount/internal/all")
    List<LoanAccountInfo> getAllLoansInternal();
}
