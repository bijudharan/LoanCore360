package com.loancore360.loan_servicing_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class LoanServicingServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(LoanServicingServiceApplication.class, args);
	}
}
