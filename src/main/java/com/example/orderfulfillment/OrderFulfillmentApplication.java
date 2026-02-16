package com.example.orderfulfillment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Main Spring Boot application for Order Fulfillment Worker.
 * 
 * This application runs as a Temporal Worker that:
 * - Polls for workflow and activity tasks from Temporal Server
 * - Executes order fulfillment workflows
 * - Manages database interactions via Spring Data JPA
 * - Integrates with external APIs (payment, shipping, notifications)
 */
@SpringBootApplication
@EnableJpaRepositories
public class OrderFulfillmentApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(OrderFulfillmentApplication.class, args);
    }
}
