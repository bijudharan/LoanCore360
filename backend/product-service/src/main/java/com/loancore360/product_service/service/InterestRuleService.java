package com.loancore360.product_service.service;

import com.loancore360.product_service.dto.request.CloseInterestRuleRequest;
import com.loancore360.product_service.dto.request.InterestRuleRequest;
import com.loancore360.product_service.dto.response.InterestRuleResponse;

import java.util.List;
import java.util.Optional;

public interface InterestRuleService {
    InterestRuleResponse addRule(Long productId, InterestRuleRequest request);
    List<InterestRuleResponse> getRulesForProduct(Long productId);
    Optional<InterestRuleResponse> getCurrentEffectiveRate(Long productId);
    InterestRuleResponse updateRule(Long productId, Long ruleId, InterestRuleRequest request);
    InterestRuleResponse closeRule(Long productId, Long ruleId, CloseInterestRuleRequest request);
    void deleteRule(Long productId, Long ruleId);
}
