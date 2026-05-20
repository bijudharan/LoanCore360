package com.loancore360.m22.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.loancore360.m22.constant.CustomerSegment;
import com.loancore360.m22.constant.KYCStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record CustomerRequest(

        @NotBlank(message = "Name is required")
        String name,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
        LocalDate dob,

        @NotBlank(message = "Contact information is required")
        String contactInfo,

        @NotNull(message = "KYC status is required")
        KYCStatus kycStatus,

        @NotNull(message = "Customer segment is required")
        CustomerSegment segment,

        // Link to identity-service user at creation time
        Long userId
) {}