package com.example.orderfulfillment.starter;

import com.example.orderfulfillment.domain.*;
import com.example.orderfulfillment.workflow.OrderFulfillmentWorkflow;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Standalone workflow starter for testing.
 * 
 * This class can be run directly to start a test workflow without starting the full Spring Boot application.
 * It's useful for quickly testing workflows when the worker is already running.
 * 
 * Usage:
 *   # In a terminal where the worker is running:
 *   ./mvnw spring-boot:run
 *   
 *   # In a NEW terminal, trigger a workflow:
 *   ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
 */
public class StandaloneWorkflowStarter {
    
    private static final Logger logger = LoggerFactory.getLogger(StandaloneWorkflowStarter.class);
    
    public static void main(String[] args) {
        logger.info("========================================");
        logger.info("Starting Test Workflow");
        logger.info("========================================");
        
        // Get Temporal connection details from environment or use defaults
        String temporalHost = System.getenv().getOrDefault("TEMPORAL_SERVER_HOST", "localhost");
        int temporalPort = Integer.parseInt(System.getenv().getOrDefault("TEMPORAL_SERVER_PORT", "7233"));
        String namespace = System.getenv().getOrDefault("TEMPORAL_NAMESPACE", "default");
        String taskQueue = System.getenv().getOrDefault("TEMPORAL_TASK_QUEUE", "order-fulfillment-queue");
        
        logger.info("Connecting to Temporal Server at {}:{}", temporalHost, temporalPort);
        
        // Create Temporal service stub
        WorkflowServiceStubsOptions options = WorkflowServiceStubsOptions.newBuilder()
            .setTarget(temporalHost + ":" + temporalPort)
            .build();
        
        WorkflowServiceStubs service = WorkflowServiceStubs.newServiceStubs(options);
        WorkflowClient client = WorkflowClient.newInstance(service, 
            WorkflowClientOptions.newBuilder().setNamespace(namespace).build());
        
        try {
            // Create test order
            OrderRequest request = createTestOrder();
            
            // Create workflow options
            WorkflowOptions workflowOptions = WorkflowOptions.newBuilder()
                .setWorkflowId("ORDER-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8))
                .setTaskQueue(taskQueue)
                .setWorkflowExecutionTimeout(Duration.ofMinutes(10))
                .build();
            
            // Start workflow
            OrderFulfillmentWorkflow workflow = client.newWorkflowStub(
                OrderFulfillmentWorkflow.class,
                workflowOptions
            );
            
            logger.info("Starting order fulfillment for order: {}", request.getOrderId());
            logger.info("Workflow ID: {}", workflowOptions.getWorkflowId());
            
            // Execute workflow asynchronously
            WorkflowClient.start(workflow::processOrder, request);
            
            logger.info("========================================");
            logger.info("✅ Workflow started successfully!");
            logger.info("========================================");
            logger.info("");
            logger.info("View workflow execution at:");
            logger.info("  http://localhost:8080");
            logger.info("");
            logger.info("Workflow ID: {}", workflowOptions.getWorkflowId());
            logger.info("Order ID: {}", request.getOrderId());
            logger.info("");
            logger.info("========================================");
            
        } catch (Exception e) {
            logger.error("Failed to start workflow", e);
            System.exit(1);
        } finally {
            service.shutdown();
        }
    }
    
    private static OrderRequest createTestOrder() {
        String orderId = "TEST-" + System.currentTimeMillis();
        
        OrderRequest request = new OrderRequest();
        request.setOrderId(orderId);
        request.setCustomerId("CUST-" + UUID.randomUUID().toString().substring(0, 8));
        request.setCustomerEmail("customer@example.com");
        request.setCustomerPhone("+1-555-0123");
        request.setTotalAmount(new BigDecimal("299.99"));
        request.setShippingMethod("STANDARD");
        
        // Add order item
        OrderItem item = new OrderItem();
        item.setSku("LAPTOP-001");
        item.setProductName("Dell XPS 15 Laptop");
        item.setQuantity(1);
        item.setPrice(new BigDecimal("299.99"));
        request.setItems(List.of(item));
        
        // Add shipping address
        ShippingAddress address = new ShippingAddress();
        address.setStreet("123 Main Street");
        address.setCity("San Francisco");
        address.setState("CA");
        address.setZipCode("94105");
        address.setCountry("USA");
        request.setShippingAddress(address);
        
        // Add payment details
        PaymentDetails payment = new PaymentDetails();
        payment.setPaymentMethod("CREDIT_CARD");
        payment.setToken("tok_test_" + UUID.randomUUID().toString());
        request.setPaymentDetails(payment);
        
        return request;
    }
}
