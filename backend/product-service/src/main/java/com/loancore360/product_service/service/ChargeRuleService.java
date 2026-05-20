package com.loancore360.product_service.service;

import com.loancore360.product_service.dto.request.ChargeRuleRequest;
import com.loancore360.product_service.dto.response.ChargeRuleResponse;
import com.loancore360.product_service.enums.ChargeType;

import java.util.List;
import java.util.Optional;

public interface ChargeRuleService {
    ChargeRuleResponse addCharge(Long productId, ChargeRuleRequest request);
    List<ChargeRuleResponse> getChargesForProduct(Long productId);
    Optional<ChargeRuleResponse> getChargeByType(Long productId, ChargeType chargeType);
    ChargeRuleResponse updateCharge(Long productId, Long chargeId, ChargeRuleRequest request);
    void deleteCharge(Long productId, Long chargeId);
}