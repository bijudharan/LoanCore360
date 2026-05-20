package com.loancore360.product_service.dto.request;

import com.loancore360.product_service.enums.ChargeMode;
import com.loancore360.product_service.enums.ChargeType;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ChargeRuleRequest {

    @NotNull(message = "Charge type is required")
    private ChargeType chargeType;   // Processing | Prepayment | Penal

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.00", inclusive = true, message = "Amount cannot be negative")
    @Digits(integer = 15, fraction = 2, message = "Maximum 2 decimal places allowed")
    private BigDecimal amount;

    @NotNull(message = "Mode is required")
    private ChargeMode mode;         // Flat  | Percent
}
