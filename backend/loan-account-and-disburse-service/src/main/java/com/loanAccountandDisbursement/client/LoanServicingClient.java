package com.loanAccountandDisbursement.client;

import com.loanAccountandDisbursement.config.FeignClientConfig;
import com.loanAccountandDisbursement.dto.EmiGenerationRequest;
import com.loanAccountandDisbursement.dto.ScheduleItem;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

@FeignClient(
        name = "loan-servicing-service",
        configuration = FeignClientConfig.class
)
public interface LoanServicingClient {

    @PostMapping("/api/v1/schedules/generate")
    void generateSchedule(@RequestBody EmiGenerationRequest request);

    @GetMapping("/api/v1/schedules/internal/loan/{loanAccountId}")
    List<ScheduleItem> getSchedule(@PathVariable("loanAccountId") Long loanAccountId);

    // Returns { "principalRepaidByLoan": { "<loanAccountId>": <amount>, ... } }
    // - total successful PRINCIPAL-component repayments per loan. Used by
    // LoanAnalyticsService to compute outstanding principal without joining
    // to the repayment table (which lives in loan_servicing_db).
    @GetMapping("/api/v1/servicing/internal/analytics/principal-repaid-by-loan")
    Map<String, Object> getPrincipalRepaidByLoan();
}
