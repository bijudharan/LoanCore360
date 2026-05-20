package com.loancore360.product_service.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "InterestRule")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterestRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "RuleID")
    private Long ruleId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private LoanProduct loanProduct;

    @Column(name = "Rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    @Column(name = "EffectiveFrom", nullable = false)
    private LocalDate effectiveFrom;

    /** NULL = open-ended (currently active). */
    @Column(name = "EffectiveTo")
    private LocalDate effectiveTo;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private boolean isDeleted = false;
    // primitive boolean - cannot be null

    @Column(name = "DeletedAt")
    private LocalDateTime deletedAt;
}
