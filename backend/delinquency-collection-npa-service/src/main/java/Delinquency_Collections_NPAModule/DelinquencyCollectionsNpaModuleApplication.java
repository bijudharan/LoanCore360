package Delinquency_Collections_NPAModule;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class DelinquencyCollectionsNpaModuleApplication {

	public static void main(String[] args) {
		SpringApplication.run(DelinquencyCollectionsNpaModuleApplication.class, args);
	}

}
