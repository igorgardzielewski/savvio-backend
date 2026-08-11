package com.savvio.savvio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SavvioApplication {

	public static void main(String[] args) {
		SpringApplication.run(SavvioApplication.class, args);
	}

}
