package com.loancore360.gl_ledger.service.impl;

import com.loancore360.gl_ledger.dto.request.LedgerEntryRequest;
import com.loancore360.gl_ledger.dto.response.LedgerEntryResponse;
import com.loancore360.gl_ledger.entity.LedgerEntry;
import com.loancore360.gl_ledger.enums.EntryType;
import com.loancore360.gl_ledger.repository.LedgerEntryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for LedgerServiceImpl — covers the GL posting + read paths.
 *
 * Important invariants:
 *  - postEntry() must stamp the server-side entryDate (callers MUST NOT
 *    be allowed to backdate ledger entries)
 *  - getEntriesBySource() upper-cases the source string before lookup
 *  - getBalanceForAccount() returns whatever the repository computed
 *    (the repo aggregates DEBIT - CREDIT in SQL; the service is a
 *    pass-through but we test the contract)
 */
@ExtendWith(MockitoExtension.class)
class LedgerServiceImplTest {

    @Mock private LedgerEntryRepository ledgerRepository;
    @InjectMocks private LedgerServiceImpl service;

    // ─────────────────────────────────────────────────────────────────
    // postEntry()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("postEntry() stamps entryDate server-side, not from the caller")
    void postEntry_stampsEntryDateServerSide() {
        LedgerEntryRequest req = baseRequest();
        when(ledgerRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> {
            LedgerEntry e = inv.getArgument(0);
            e.setEntryId(1L);
            return e;
        });

        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        LedgerEntryResponse resp = service.postEntry(req);
        LocalDateTime after = LocalDateTime.now().plusSeconds(1);

        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerRepository).save(captor.capture());
        LocalDateTime stamped = captor.getValue().getEntryDate();
        assertNotNull(stamped, "entryDate must be set by the service");
        assertTrue(!stamped.isBefore(before) && !stamped.isAfter(after),
                "entryDate must be 'now' at posting time");
        assertEquals(1L, resp.getEntryId());
    }

    @Test
    @DisplayName("postEntry() propagates every business field to the saved entity")
    void postEntry_persistsAllFields() {
        LedgerEntryRequest req = baseRequest();
        when(ledgerRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        service.postEntry(req);

        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerRepository).save(captor.capture());
        LedgerEntry saved = captor.getValue();
        assertEquals(1L,           saved.getLoanAccountId());
        assertEquals(EntryType.DEBIT, saved.getEntryType());
        assertEquals(new BigDecimal("50000.00"), saved.getAmount());
        assertEquals("Loan disbursement", saved.getNarrative());
        assertEquals("DISBURSEMENT", saved.getSource());
        assertEquals(7L, saved.getReferenceId());
    }

    // ─────────────────────────────────────────────────────────────────
    // getEntriesForAccount()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getEntriesForAccount() returns every entry mapped to response")
    void getEntriesForAccount_returnsMappedList() {
        when(ledgerRepository.findByLoanAccountIdOrderByEntryDateDesc(1L))
                .thenReturn(List.of(
                        buildEntry(10L, EntryType.DEBIT,  "50000"),
                        buildEntry(11L, EntryType.CREDIT, "10000")
                ));

        List<LedgerEntryResponse> result = service.getEntriesForAccount(1L);

        assertEquals(2, result.size());
        assertEquals(10L, result.get(0).getEntryId());
        assertEquals(EntryType.CREDIT, result.get(1).getEntryType());
    }

    @Test
    @DisplayName("getEntriesForAccount() returns empty list for an account with no entries")
    void getEntriesForAccount_empty() {
        when(ledgerRepository.findByLoanAccountIdOrderByEntryDateDesc(99L))
                .thenReturn(List.of());
        assertTrue(service.getEntriesForAccount(99L).isEmpty());
    }

    // ─────────────────────────────────────────────────────────────────
    // getEntriesByType()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getEntriesByType() filters by DEBIT or CREDIT")
    void getEntriesByType_filters() {
        when(ledgerRepository.findByLoanAccountIdAndEntryTypeOrderByEntryDateDesc(1L, EntryType.DEBIT))
                .thenReturn(List.of(buildEntry(10L, EntryType.DEBIT, "50000")));

        List<LedgerEntryResponse> result = service.getEntriesByType(1L, EntryType.DEBIT);

        assertEquals(1, result.size());
        assertEquals(EntryType.DEBIT, result.get(0).getEntryType());
    }

    // ─────────────────────────────────────────────────────────────────
    // getEntriesBySource()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getEntriesBySource() upper-cases the source before lookup")
    void getEntriesBySource_upperCasesSource() {
        when(ledgerRepository.findBySourceOrderByEntryDateDesc("DISBURSEMENT"))
                .thenReturn(List.of(buildEntry(10L, EntryType.DEBIT, "50000")));

        // Call with lowercase
        List<LedgerEntryResponse> result = service.getEntriesBySource("disbursement");

        assertEquals(1, result.size());
        // Verify the repo was queried with the upper-cased form, not the raw input.
        verify(ledgerRepository).findBySourceOrderByEntryDateDesc("DISBURSEMENT");
        verify(ledgerRepository, never()).findBySourceOrderByEntryDateDesc("disbursement");
    }

    // ─────────────────────────────────────────────────────────────────
    // getBalanceForAccount()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getBalanceForAccount() returns the repository's computed balance")
    void getBalance_passesThrough() {
        when(ledgerRepository.calculateBalanceForAccount(1L))
                .thenReturn(new BigDecimal("40000.00"));

        BigDecimal balance = service.getBalanceForAccount(1L);

        assertEquals(new BigDecimal("40000.00"), balance);
    }

    // ─────────────────────────────────────────────────────────────────
    // helpers
    // ─────────────────────────────────────────────────────────────────

    private LedgerEntryRequest baseRequest() {
        LedgerEntryRequest req = new LedgerEntryRequest();
        req.setLoanAccountId(1L);
        req.setEntryType(EntryType.DEBIT);
        req.setAmount(new BigDecimal("50000.00"));
        req.setNarrative("Loan disbursement");
        req.setSource("DISBURSEMENT");
        req.setReferenceId(7L);
        return req;
    }

    private LedgerEntry buildEntry(Long id, EntryType type, String amount) {
        return LedgerEntry.builder()
                .entryId(id)
                .loanAccountId(1L)
                .entryType(type)
                .amount(new BigDecimal(amount))
                .entryDate(LocalDateTime.now())
                .narrative("test")
                .source("DISBURSEMENT")
                .referenceId(7L)
                .build();
    }
}
