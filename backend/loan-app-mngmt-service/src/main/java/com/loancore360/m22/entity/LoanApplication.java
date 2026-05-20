package com.loancore360.m22.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.loancore360.m22.constant.LoanApplicationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "loan_application")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long applicationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    @JsonIgnore
    private Customer customer;

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal requestedAmount;

    @Column(nullable = false)
    private Integer tenureMonths;

    @Column(nullable = false)
    private LocalDateTime applicationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private LoanApplicationStatus status = LoanApplicationStatus.DRAFT;

    @Column(length = 1000)
    private String remarks;

    /**
     * True when the branch officer has asked the customer for more information
     * and is waiting on a response. While true, the application is excluded
     * from the branch officer's default DRAFT queue - they only see it under
     * the "Awaiting Customer Response" filter. Reset to false automatically
     * when the customer uploads a document or edits the application.
     *
     * Column is nullable so Hibernate's schema update can add it to existing
     * rows without violating a NOT NULL constraint. Null is treated as false
     * (Boolean.TRUE.equals is used everywhere a check is made).
     */
    @Column(name = "awaiting_customer_response")
    @Builder.Default
    private Boolean awaitingCustomerResponse = Boolean.FALSE;

    @OneToMany(mappedBy = "loanApplication", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<LoanDocument> documents = new ArrayList<>();
}
