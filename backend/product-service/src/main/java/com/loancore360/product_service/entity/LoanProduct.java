package com.loancore360.product_service.entity;

import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.InterestMethod;
import com.loancore360.product_service.enums.ProductStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "LoanProduct")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ProductID")
    private Long productId;

    @Column(name = "Name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "Category", nullable = false, length = 20)
    private Category category;

    @Column(name = "MinAmount", nullable = false, precision = 18, scale = 2)
    private BigDecimal minAmount;

    @Column(name = "MaxAmount", nullable = false, precision = 18, scale = 2)
    private BigDecimal maxAmount;

    @Column(name = "MinTenure", nullable = false)
    private Integer minTenure;

    @Column(name = "MaxTenure", nullable = false)
    private Integer maxTenure;

    @Enumerated(EnumType.STRING)
    @Column(name = "InterestMethod", nullable = false, length = 20)
    private InterestMethod interestMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false, length = 50)
    @Builder.Default
    private ProductStatus status = ProductStatus.ACTIVE;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private boolean isDeleted = false;
    // primitive boolean - cannot be null - safe for nullable=false and AndIsDeletedFalse queries

    @Column(name = "DeletedAt")
    private LocalDateTime deletedAt;

    // CascadeType.ALL and orphanRemoval REMOVED - we use soft delete manually
    // CascadeType.ALL would physically delete child rows bypassing soft delete logic
    @OneToMany(mappedBy = "loanProduct", fetch = FetchType.LAZY)
    @Builder.Default
    private List<InterestRule> interestRules = new ArrayList<>();

    @OneToMany(mappedBy = "loanProduct", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ChargeRule> chargeRules = new ArrayList<>();
}
