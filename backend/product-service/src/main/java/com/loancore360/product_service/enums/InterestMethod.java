package com.loancore360.product_service.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum InterestMethod {
    @JsonProperty("FLAT_RATE")
    Flat,

    @JsonProperty("REDUCING_RATE")
    Reducing;
}