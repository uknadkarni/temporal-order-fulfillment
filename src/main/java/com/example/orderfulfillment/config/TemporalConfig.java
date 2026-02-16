package com.example.orderfulfillment.config;

import io.temporal.spring.boot.TemporalOptionsCustomizer;
import io.temporal.worker.WorkerOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Temporal configuration for Spring Boot using the official Spring Boot starter.
 * 
 * The Temporal Spring Boot starter (io.temporal:temporal-spring-boot-starter) provides
 * auto-configuration for:
 * - WorkflowServiceStubs (connection to Temporal Server)
 * - WorkflowClient (for starting workflows)
 * - WorkerFactory (manages workers)
 * - Worker registration and auto-discovery
 * 
 * This configuration demonstrates:
 * - Using TemporalOptionsCustomizer for programmatic customization
 * - Worker options customization per task queue
 * - Integration with Spring Boot's configuration properties
 * 
 * Configuration is primarily done via application.yml:
 * - spring.temporal.connection.target: Temporal server address
 * - spring.temporal.namespace: Temporal namespace
 * - spring.temporal.workers: Worker configuration
 * - spring.temporal.workers-auto-discovery: Auto-discovery settings
 * 
 * Workflows and Activities are auto-discovered using annotations:
 * - @WorkflowImpl(taskQueues = "queue-name") on workflow implementations
 * - @ActivityImpl(workers = "queue-name") on activity implementations
 */
@Configuration
public class TemporalConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(TemporalConfig.class);
    
    /**
     * Customize WorkerOptions for specific task queues.
     * 
     * This is optional - only needed if you want to programmatically customize worker options
     * beyond what's configured in application.yml.
     * 
     * @return TemporalOptionsCustomizer for WorkerOptions
     */
    @Bean
    public TemporalOptionsCustomizer<WorkerOptions.Builder> customWorkerOptions() {
        return new TemporalOptionsCustomizer<WorkerOptions.Builder>() {
            @Override
            public WorkerOptions.Builder customize(WorkerOptions.Builder optionsBuilder) {
                logger.info("Customizing WorkerOptions");
                // Additional customization can be added here if needed
                // The base configuration is already applied from application.yml
                return optionsBuilder;
            }
        };
    }
}
