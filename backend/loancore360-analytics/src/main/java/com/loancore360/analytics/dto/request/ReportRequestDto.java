package com.loancore360.analytics.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportRequestDto {

    @NotNull(message = "reportType is required")
    private String reportType;

    @NotNull(message = "scope is required")
    private String scope;

    private String scopeValue;

    private LocalDate fromDate;

    private LocalDate toDate;

    private String generatedBy;
}
