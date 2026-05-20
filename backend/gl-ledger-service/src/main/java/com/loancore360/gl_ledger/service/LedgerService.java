package com.loancore360.gl_ledger.service;

import com.loancore360.gl_ledger.dto.request.LedgerEntryRequest;
import com.loancore360.gl_ledger.dto.response.LedgerEntryResponse;
import com.loancore360.gl_ledger.enums.EntryType;

import java.math.BigDecimal;
import java.util.List;

public interface LedgerService {

    LedgerEntryResponse postEntry(LedgerEntryRequest request);

    List<LedgerEntryResponse> getEntriesForAccount(Long loanAccountId);

    List<LedgerEntryResponse> getEntriesByType(Long loanAccountId, EntryType entryType);

    List<LedgerEntryResponse> getEntriesBySource(String source);

    BigDecimal getBalanceForAccount(Long loanAccountId);
}
