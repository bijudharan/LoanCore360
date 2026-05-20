package com.loancore360.product_service.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
public class InterestRuleResponse {
    private Long          ruleId;
    private Long          productId;
    private BigDecimal    rate;
    private LocalDate     effectiveFrom;
    private LocalDate     effectiveTo;
    private boolean       currentlyActive;
    private LocalDateTime deletedAt;
    // ADDED: null for normal rules, populated when soft-deleted
}