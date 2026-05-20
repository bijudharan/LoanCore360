package com.loancore360.analytics.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI loanCoreOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LoanCore360 - Analytics & Reporting API")
                        .description("Module 4.9: Portfolio KPIs, PAR, NPA, Disbursement Analytics and Report Generation")
                        .version("1.0.0")
                        .contact(new Contact().name("LoanCore360 Team")))
                .externalDocs(new ExternalDocumentation()
                        .description("LoanCore360 Documentation"));
    }
}
