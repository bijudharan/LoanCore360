package com.loancore360.m22.client;

import com.loancore360.m22.config.FeignClientConfig;
import com.loancore360.m22.dto.response.ProductApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "product-service",
        configuration = FeignClientConfig.class
)
public interface ProductServiceClient {

    @GetMapping("/api/v1/loan-products/{productId}")
    ProductApiResponse getProduct(@PathVariable Long productId);
}