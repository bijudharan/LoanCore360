package com.loancore360.m22.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LoanApplicationResponse(
        Long applicationId,
        Long customerId,
        String customerName,
        String customerContact,
        // CustomerStatus snapshot (ACTIVE / BLACKLISTED / CLOSED) at the time
        // of this read. Used by the Operations Create-Loan-Account picker to
        // hide approved applications whose customer has been BLACKLISTED
        // (typically after an NPA flip on one of their other loans). The
        // backend enforces the same rule in LoanAccountServiceImpl as a
        // defense in depth; this field lets the UI filter proactively
        // instead of waiting for a 422 on submit.
        String customerStatus,
        Long productId,
        BigDecimal requestedAmount,
        Integer tenureMonths,
        LocalDateTime applicationDate,
        String status,
        String remarks,
        int documentCount,
        boolean awaitingCustomerResponse
) {}
