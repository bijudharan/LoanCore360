package com.loancore360.loan_servicing_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuditLogRequest {
    private Long userId;
    private String action;
    private String resource;
    private String metadata;
}