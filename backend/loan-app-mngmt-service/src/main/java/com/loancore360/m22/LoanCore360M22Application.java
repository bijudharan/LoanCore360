package com.loancore360.m22;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class LoanCore360M22Application {
    public static void main(String[] args) {
        SpringApplication.run(LoanCore360M22Application.class, args);
    }
}
