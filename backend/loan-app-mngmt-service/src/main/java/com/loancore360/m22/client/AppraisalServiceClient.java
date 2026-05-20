package com.loancore360.m22.client;

import com.loancore360.m22.dto.request.AppraisalTriggerRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "appraisal-service")
public interface AppraisalServiceClient {

    @PostMapping("/appraisal/internal/trigger")
    void triggerAppraisal(@RequestBody AppraisalTriggerRequest request);

    @GetMapping("/appraisal/internal/{applicationId}/approved")
    Boolean isApproved(@PathVariable Long applicationId);
}