package com.loancore360.product_service.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
public class CloseInterestRuleRequest {

    @NotNull(message = "effectiveTo date is required to close a rule")
    private LocalDate effectiveTo;
}
