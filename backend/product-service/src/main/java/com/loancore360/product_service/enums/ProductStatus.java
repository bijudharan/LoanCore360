package com.loancore360.product_service.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Tracks the lifecycle of a loan application and account.
 */
public enum ProductStatus {

    ACTIVE,
    INACTIVE,
    RETIRED
}