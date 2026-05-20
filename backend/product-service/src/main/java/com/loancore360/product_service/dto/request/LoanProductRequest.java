package com.loancore360.product_service.dto.request;

import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.InterestMethod;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class LoanProductRequest {

        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Product name must not exceed 150 characters")
        private String name;

        @NotNull(message = "Category is required")
        private Category productCategory;

        @NotNull(message = "Minimum amount is required")
        @DecimalMin(value = "0.01", message = "Minimum amount must be greater than 0")
        private BigDecimal minAmount;

        @NotNull(message = "Maximum amount is required")
        @DecimalMin(value = "0.01", message = "Maximum amount must be greater than 0")
        private BigDecimal maxAmount;

        @Min(value = 1, message = "Minimum tenure must be at least 1 month")
        private Integer minTenure;

        @NotNull(message = "Maximum tenure is required")
        @Min(value = 1, message = "Maximum tenure must be at least 1 month")
        private Integer maxTenure;

        @NotNull(message = "Interest method is required")
        private InterestMethod interestMethod;

        private String status;
}