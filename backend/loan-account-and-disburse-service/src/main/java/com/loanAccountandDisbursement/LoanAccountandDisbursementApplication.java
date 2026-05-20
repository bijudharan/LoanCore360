package com.loanAccountandDisbursement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class LoanAccountandDisbursementApplication {

	public static void main(String[] args) {
		SpringApplication.run(LoanAccountandDisbursementApplication.class, args);
	}

}
