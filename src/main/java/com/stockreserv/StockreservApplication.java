package com.stockreserv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class StockreservApplication {

	public static void main(String[] args) {
		SpringApplication.run(StockreservApplication.class, args);
		System.out.println("CD test deploy v1 running on EC2");
	}

}
