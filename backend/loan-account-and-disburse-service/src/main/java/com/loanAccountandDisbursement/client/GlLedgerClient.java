package com.loanAccountandDisbursement.client;

import com.loanAccountandDisbursement.config.FeignClientConfig;
import com.loanAccountandDisbursement.dto.LedgerEntryRequest;
import com.loanAccountandDisbursement.dto.LedgerEntryResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "gl-ledger-service",
        configuration = FeignClientConfig.class
)
public interface GlLedgerClient {

    @PostMapping("/api/v1/ledger/entries")
    LedgerEntryResponse postEntry(@RequestBody LedgerEntryRequest request);
}