package com.loancore360.analytics.entity;

import com.loancore360.analytics.enums.ReportScope;
import com.loancore360.analytics.enums.ReportType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "loan_report")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Long reportId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false)
    private ReportScope scope;

    @Column(name = "scope_value")
    private String scopeValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false)
    private ReportType reportType;

    @Column(name = "metrics", columnDefinition = "TEXT")
    private String metrics;

    @Column(name = "generated_date")
    private LocalDateTime generatedDate;

    @Column(name = "generated_by")
    private String generatedBy;
}
