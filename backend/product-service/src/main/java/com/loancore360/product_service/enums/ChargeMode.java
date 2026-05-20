package com.loancore360.product_service.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps to MySQL ENUM('Flat','Floating Rate','Percent') in ChargeRule.Mode.
 *
 * "Floating Rate" contains a space and is therefore not a valid Java identifier,
 * so we cannot use @Enumerated(EnumType.STRING) directly.
 * A JPA AttributeConverter (ChargeModeConverter) handles the translation.
 */
public enum ChargeMode {
    @JsonProperty("FLAT")
    Flat,

    @JsonProperty("PERCENT")
    Percent






}
