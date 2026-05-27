package com.accounting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@EntityScan(basePackages = "com.accounting.entities")
@EnableJpaRepositories(basePackages = "com.accounting.repositories")
public class InvoiceSystemApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(InvoiceSystemApiApplication.class, args);
    }
}
