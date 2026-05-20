package com.loancore360.m22.entity;

import com.loancore360.m22.constant.CustomerSegment;
import com.loancore360.m22.constant.CustomerStatus;
import com.loancore360.m22.constant.KYCStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long customerId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    private LocalDate dob;

    @Column(nullable = false, unique = true, length = 255)
    private String contactInfo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KYCStatus kycStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CustomerSegment segment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CustomerStatus customerStatus = CustomerStatus.ACTIVE;

    // ── Link to identity-service user ─────────────────────────────────────
    @Column(unique = true)
    private Long userId;

    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<LoanApplication> applications = new ArrayList<>();
}