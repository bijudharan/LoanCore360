package com.loancore360.product_service.entity;

import com.loancore360.product_service.enums.ChargeType;
import com.loancore360.product_service.enums.ChargeMode;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ChargeRule",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_chargerule_product_type_active",
                columnNames = {"ProductID", "ChargeType", "IsDeleted"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ChargeID")
    private Long chargeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ProductID", nullable = false)
    private LoanProduct loanProduct;

    @Enumerated(EnumType.STRING)
    @Column(name = "ChargeType", nullable = false, length = 20)
    private ChargeType chargeType;

    @Column(name = "Amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "Mode", nullable = false, length = 20)
    private ChargeMode mode;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private boolean isDeleted = false;
    // primitive boolean - cannot be null

    @Column(name = "DeletedAt")
    private LocalDateTime deletedAt;
}
