package com.loancore360.product_service.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
@Getter
@Setter
public class InterestRuleRequest {


    /**
     * Annual rate stored as DECIMAL(5,2).
     * Max: 999.99 - but business-wise we cap at 100%.
     */

    @NotNull(message = "Interest rate is required")
    @DecimalMin(value = "0.01", message = "Rate must be greater than 0")
    @DecimalMax(value = "100.00", message = "Rate cannot exceed 100%")
    private BigDecimal rate;

    @NotNull(message = "Effective-from date is required")
    private LocalDate effectiveFrom;

    /** Null = open-ended (no expiry). */
    private LocalDate effectiveTo;
}