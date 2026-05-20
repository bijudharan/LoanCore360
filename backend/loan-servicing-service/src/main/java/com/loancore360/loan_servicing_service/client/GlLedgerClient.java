package com.loancore360.loan_servicing_service.client;

import com.loancore360.loan_servicing_service.config.FeignClientConfig;
import com.loancore360.loan_servicing_service.dto.LedgerEntryRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "gl-ledger-service",
        configuration = FeignClientConfig.class
)
public interface GlLedgerClient {

    @PostMapping("/api/v1/ledger/entries")
    void postEntry(@RequestBody LedgerEntryRequest request);
}
