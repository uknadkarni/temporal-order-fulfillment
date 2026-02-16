package com.example.orderfulfillment.starter;

import com.example.orderfulfillment.domain.*;
import com.example.orderfulfillment.workflow.OrderFulfillmentWorkflow;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Sample workflow starter for testing.
 * 
 * This component automatically starts a test workflow when the application starts
 * if the property 'app.start-test-workflow' is set to true.
 * 
 * Usage:
 *   ./mvnw spring-boot:run -Dapp.start-test-workflow=true
 */
@Component
@ConditionalOnProperty(name = "app.start-test-workflow", havingValue = "true")
public class TestWorkflowStarter implements CommandLineRunner {
    
    private static final Logger logger = LoggerFactory.getLogger(TestWorkflowStarter.class);
    
    private final WorkflowClient workflowClient;
    
    public TestWorkflowStarter(WorkflowClient workflowClient) {
        this.workflowClient = workflowClient;
    }
    
    @Override
    public void run(String... args) throws Exception {
        logger.info("Starting test workflow execution...");
        
        // Create test order
        OrderRequest request = createTestOrder();
        
        // Create workflow options
        WorkflowOptions options = WorkflowOptions.newBuilder()
            .setWorkflowId("order-" + request.getOrderId())
            .setTaskQueue("order-fulfillment-queue")
            .setWorkflowExecutionTimeout(Duration.ofMinutes(10))
            .build();
        
        // Start workflow
        OrderFulfillmentWorkflow workflow = workflowClient.newWorkflowStub(
            OrderFulfillmentWorkflow.class,
            options
        );
        
        logger.info("Starting order fulfillment for order: {}", request.getOrderId());
        
        // Execute workflow asynchronously
        WorkflowClient.start(workflow::processOrder, request);
        
        logger.info("Workflow started successfully!");
        logger.info("View workflow execution at: http://localhost:8080");
        logger.info("Workflow ID: order-{}", request.getOrderId());
    }
    
    private OrderRequest createTestOrder() {
        String orderId = "TEST-" + UUID.randomUUID().toString().substring(0, 8);
        
        OrderRequest request = new OrderRequest();
        request.setOrderId(orderId);
        request.setCustomerId("CUST-001");
        request.setCustomerEmail("customer@example.com");
        request.setCustomerPhone("+1234567890");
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
