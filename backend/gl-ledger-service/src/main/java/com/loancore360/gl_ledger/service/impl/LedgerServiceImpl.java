package com.loancore360.gl_ledger.service.impl;

import com.loancore360.gl_ledger.dto.request.LedgerEntryRequest;
import com.loancore360.gl_ledger.dto.response.LedgerEntryResponse;
import com.loancore360.gl_ledger.entity.LedgerEntry;
import com.loancore360.gl_ledger.enums.EntryType;
import com.loancore360.gl_ledger.repository.LedgerEntryRepository;
import com.loancore360.gl_ledger.service.LedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class LedgerServiceImpl implements LedgerService {

    private final LedgerEntryRepository ledgerRepository;

    @Override
    @Transactional
    public LedgerEntryResponse postEntry(LedgerEntryRequest request) {

        LedgerEntry entry = LedgerEntry.builder()
                .loanAccountId(request.getLoanAccountId())
                .entryType(request.getEntryType())
                .amount(request.getAmount())
                .entryDate(LocalDateTime.now())   // ← service sets this, not caller
                .narrative(request.getNarrative())
                .source(request.getSource())
                .referenceId(request.getReferenceId())
                .build();

        LedgerEntry saved = ledgerRepository.save(entry);

        log.info("GL Entry posted: [id={}] type={} amount={} source={} loanAccount={}",
                saved.getEntryId(),
                saved.getEntryType(),
                saved.getAmount(),
                saved.getSource(),
                saved.getLoanAccountId());

        return toResponse(saved);
    }

    @Override
    public List<LedgerEntryResponse> getEntriesForAccount(Long loanAccountId) {
        log.info("Fetching all ledger entries for loanAccountId={}", loanAccountId);

        return ledgerRepository
                .findByLoanAccountIdOrderByEntryDateDesc(loanAccountId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<LedgerEntryResponse> getEntriesByType(Long loanAccountId, EntryType entryType) {
        log.info("Fetching {} entries for loanAccountId={}", entryType, loanAccountId);

        return ledgerRepository
                .findByLoanAccountIdAndEntryTypeOrderByEntryDateDesc(loanAccountId, entryType)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<LedgerEntryResponse> getEntriesBySource(String source) {
        log.info("Fetching entries by source={}", source);

        return ledgerRepository
                .findBySourceOrderByEntryDateDesc(source.toUpperCase())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public BigDecimal getBalanceForAccount(Long loanAccountId) {

        BigDecimal balance = ledgerRepository.calculateBalanceForAccount(loanAccountId);

        log.info("Balance for loanAccountId={} is {}", loanAccountId, balance);
        return balance;
    }

    private LedgerEntryResponse toResponse(LedgerEntry entry) {
        return LedgerEntryResponse.builder()
                .entryId(entry.getEntryId())
                .loanAccountId(entry.getLoanAccountId())
                .entryType(entry.getEntryType())
                .amount(entry.getAmount())
                .entryDate(entry.getEntryDate())
                .narrative(entry.getNarrative())
                .source(entry.getSource())
                .referenceId(entry.getReferenceId())
                .build();
    }
}