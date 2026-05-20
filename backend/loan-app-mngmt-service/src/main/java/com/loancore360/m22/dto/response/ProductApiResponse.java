package com.loancore360.m22.dto.response;

import lombok.Data;

@Data
public class ProductApiResponse {
    private boolean success;
    private String message;
    private ProductResponse data;  // ← unwraps the nested object
}
