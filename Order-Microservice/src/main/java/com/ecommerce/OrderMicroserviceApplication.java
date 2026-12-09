
package com.ecommerce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients(basePackages = "com.ecommerce.client")
public class OrderMicroserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				OrderMicroserviceApplication.class,
				args
		);
	}
}
