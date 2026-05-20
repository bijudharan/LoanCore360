package com.loancore360.gl_ledger.controller;

import com.loancore360.gl_ledger.dto.request.LedgerEntryRequest;
import com.loancore360.gl_ledger.dto.response.ApiResponse;
import com.loancore360.gl_ledger.dto.response.LedgerEntryResponse;
import com.loancore360.gl_ledger.enums.EntryType;
import com.loancore360.gl_ledger.service.LedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
@Slf4j
public class LedgerController {

    private final LedgerService ledgerService;


    @PostMapping("/entries")
    public ResponseEntity<ApiResponse<LedgerEntryResponse>> postEntry(
            @Valid @RequestBody LedgerEntryRequest request) {

        log.info("POST /entries - loanAccountId={} type={} amount={}",
                request.getLoanAccountId(),
                request.getEntryType(),
                request.getAmount());

        LedgerEntryResponse response = ledgerService.postEntry(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("GL entry posted successfully", response));
    }

    // ─────────────────────────────────────────────────────────────
    // GET /api/v1/ledger/account/{loanAccountId}
    // Get all entries for a loan account
    //
    // @PathVariable - extracts loanAccountId from the URL
    // Example: GET /api/v1/ledger/account/42 → loanAccountId = 42
    // ─────────────────────────────────────────────────────────────
    @GetMapping("/account/{loanAccountId}")
    public ResponseEntity<ApiResponse<List<LedgerEntryResponse>>> getEntriesForAccount(
            @PathVariable Long loanAccountId) {

        log.info("GET /account/{} - fetching all entries", loanAccountId);

        List<LedgerEntryResponse> entries = ledgerService.getEntriesForAccount(loanAccountId);
        return ResponseEntity.ok(ApiResponse.success(entries));
    }

    // ─────────────────────────────────────────────────────────────
    // GET /api/v1/ledger/account/{loanAccountId}/type?entryType=DEBIT
    // Get entries filtered by DEBIT or CREDIT
    //
    // @RequestParam - reads from URL query string: ?entryType=DEBIT
    // Spring automatically converts "DEBIT" string → EntryType.DEBIT enum
    // ─────────────────────────────────────────────────────────────
    @GetMapping("/account/{loanAccountId}/type")
    public ResponseEntity<ApiResponse<List<LedgerEntryResponse>>> getEntriesByType(
            @PathVariable Long loanAccountId,
            @RequestParam EntryType entryType) {

        log.info("GET /account/{}/type?entryType={}", loanAccountId, entryType);

        List<LedgerEntryResponse> entries = ledgerService.getEntriesByType(loanAccountId, entryType);
        return ResponseEntity.ok(ApiResponse.success(entries));
    }

    // ─────────────────────────────────────────────────────────────
    // GET /api/v1/ledger/source?source=DISBURSEMENT
    // Get all entries from a specific source
    // ─────────────────────────────────────────────────────────────
    @GetMapping("/source")
    public ResponseEntity<ApiResponse<List<LedgerEntryResponse>>> getEntriesBySource(
            @RequestParam String source) {

        log.info("GET /source?source={}", source);

        List<LedgerEntryResponse> entries = ledgerService.getEntriesBySource(source);
        return ResponseEntity.ok(ApiResponse.success(entries));
    }

    @GetMapping("/account/{loanAccountId}/balance")
    public ResponseEntity<ApiResponse<BigDecimal>> getBalance(
            @PathVariable Long loanAccountId) {

        log.info("GET /account/{}/balance", loanAccountId);

        BigDecimal balance = ledgerService.getBalanceForAccount(loanAccountId);
        return ResponseEntity.ok(ApiResponse.success("Balance calculated successfully", balance));
    }
}