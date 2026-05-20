package com.loancore360.product_service.enums;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum Category {
    @JsonProperty("TERM_LOAN")
    TermLoan,

    @JsonProperty("OVERDRAFT")
    OD,

    @JsonProperty("CASH_CREDIT")
    CC,

    @JsonProperty("MORTGAGE")
    Mortgage
}