package com.loancore360.product_service.dto.response;

import com.loancore360.product_service.enums.ChargeMode;
import com.loancore360.product_service.enums.ChargeType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
public class ChargeRuleResponse {
    private Long          chargeId;
    private Long          productId;
    private ChargeType    chargeType;
    private BigDecimal    amount;
    private ChargeMode    mode;
    private String        modeLabel;
    private LocalDateTime deletedAt;
    // ADDED: null for active charges, populated when soft-deleted
}