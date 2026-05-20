package com.loancore360.analytics.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanReportDto {

    private Long reportId;
    private String scope;
    private String scopeValue;
    private String reportType;
    private String metrics;
    private LocalDateTime generatedDate;
    private String generatedBy;
}
