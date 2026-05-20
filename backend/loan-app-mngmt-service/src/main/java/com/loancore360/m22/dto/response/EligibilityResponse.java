package com.loancore360.m22.dto.response;

import java.util.List;

public record EligibilityResponse(
        boolean eligible,
        List<String> failureReasons,
        String summary
) {}
