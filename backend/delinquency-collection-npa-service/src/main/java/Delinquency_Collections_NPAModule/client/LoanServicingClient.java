package Delinquency_Collections_NPAModule.client;

import Delinquency_Collections_NPAModule.config.FeignClientConfig;
import Delinquency_Collections_NPAModule.dto.RepaymentScheduleResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;

@FeignClient(
        name = "loan-servicing-service",
        configuration = FeignClientConfig.class
)
public interface LoanServicingClient {

    @GetMapping("/api/v1/schedules/internal/loan/{loanAccountId}")
    List<RepaymentScheduleResponse> getSchedule(@PathVariable Long loanAccountId);
}
