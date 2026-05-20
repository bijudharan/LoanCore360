package com.loancore360.m22.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI loanCore360OpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LoanCore360 - Module 2.2 API")
                        .description("Customer & Loan Application Management REST API")
                        .version("v1.0")
                        .contact(new Contact()
                                .name("LoanCore360 Team")));
    }
}
