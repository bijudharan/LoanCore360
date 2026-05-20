package com.loancore360.m22.dto.response;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductResponse {
    private Long productId;
    private String name;
    private String status;         // ACTIVE, INACTIVE, RETIRED
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Integer minTenure;
    private Integer maxTenure;
    private String interestMethod;
}