package com.loancore360.analytics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class AnalyticsApplication {

    public static void main(String[] args) {

        SpringApplication.run(AnalyticsApplication.class, args);
    }
}
