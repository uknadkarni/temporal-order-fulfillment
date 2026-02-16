# Distributed Order Fulfillment System - Temporal.io + Spring Boot

---
🌐 Temporal Web UI: http://localhost:8080
🗄️  PostgreSQL: localhost:5432
    - Database: orderfulfillment
    - User: admin
    - Password: admin
---

> 🎯 **Quick Start for Interview Demo**: See [POC_NOTES.md](POC_NOTES.md) for a complete demo script with talking points!

> 🚀 **Setup & Teardown**: [SETUP.md](SETUP.md) | [TEARDOWN.md](TEARDOWN.md)

## Table of Contents
- [Overview](#overview)
- [Quick Start](#quick-start)
- [Setup & Teardown](#setup--teardown)
- [System Architecture](#system-architecture)
- [Tech Stack](#tech-stack)
- [Workflow Design](#workflow-design)
- [Error Handling & Saga Pattern](#error-handling--saga-pattern)
- [Documentation](#documentation)

## Overview

> 🎯 **For Interview Preparation**: This PoC demonstrates Temporal.io's core capabilities in a realistic order fulfillment scenario. Focus on understanding workflow determinism, activity retry policies, saga pattern implementation, and durable execution guarantees.

**This is a Proof of Concept (PoC)** demonstrating Temporal.io's workflow orchestration capabilities with Spring Boot 3. **All external integrations are stubbed, and the system is designed to run entirely locally using Docker Compose.** Kubernetes manifests are provided for reference only and are not required or supported for the PoC/demo.

### What is Temporal? (Interview Context)

Temporal is a **durable execution platform** that guarantees your code runs to completion, even in the face of failures. Think of it as "fault-tolerant workflows as code."

**Key Differentiators**:
1. **Durable Execution**: Code execution state is persisted automatically - survive crashes, restarts, upgrades
2. **Transparent Retries**: Automatic activity retries with exponential backoff
3. **Saga Pattern Built-in**: Easy compensation logic for distributed transactions
4. **Time Travel Debugging**: Full event history allows replaying exact workflow execution
5. **Workflow as Code**: No YAML/JSON - write workflows in your programming language (Java, Go, Python, TypeScript)

**vs Traditional Solutions**:
- **vs AWS Step Functions**: More flexible, language-native, unlimited execution time, no state machine JSON
- **vs Apache Airflow**: Real-time workflows (not just batch jobs), stronger consistency guarantees
- **vs Message Queues (Kafka/RabbitMQ)**: Higher-level abstraction, automatic state management, built-in retries

### Key Temporal Features Demonstrated
- **Durable Execution**: Workflows survive process crashes and automatically resume
- **Saga Pattern**: Comprehensive compensation logic for distributed transactions
- **Activity Retry**: Exponential backoff with configurable retry policies
- **Error Handling**: Distinction between transient (retryable) and permanent (non-retryable) failures
- **Workflow State Management**: Query and signal methods for workflow interaction
- **Activity Heartbeats**: Long-running operations with progress reporting
- **Spring Boot Integration**: Activities as Spring beans with dependency injection

### PoC Scope
- ✅ All external services (Payment Gateway, 3PL, Email/SMS) are **stubbed** for demonstration (no real API calls)
- ✅ Runs entirely **locally** on Docker Compose (tested on Apple M3 Pro, macOS Sonoma 14.8.3)
- ✅ Real database operations with PostgreSQL (local, ephemeral by default)
- ✅ Focus on **Temporal workflow patterns** and compensation logic, not production deployment
- ⚠️ **Kubernetes manifests are for reference only and not required for PoC**

## System Architecture

> **Note:** The following architecture is implemented and tested for local Docker Compose only. Kubernetes/EKS is not required for PoC/demo.

```
┌──────────────────────────────────────────────┐
│        Docker Compose (Local Only)           │
│                                              │
│  ┌───────────────┐   ┌────────────────────┐  │
│  │ Temporal      │   │ Order Fulfillment  │  │
│  │ Server        │<--│ Worker (Spring Boot│  │
│  │ (PostgreSQL)  │   │  App)              │  │
│  └─────┬─────────┘   └─────────┬──────────┘  │
│        │                       │             │
│  ┌─────▼─────┐         ┌───────▼───────┐     │
│  │ Temporal  │         │ PostgreSQL    │     │
│  │ Web UI    │         │ (orders,      │     │
│  └───────────┘         │ inventory)    │     │
│                        └───────────────┘     │
└──────────────────────────────────────────────┘
```

### System Design Diagram

The following diagram illustrates the complete system architecture for the Order Fulfillment System:

![Order Fulfillment System Design](Temporal.png)

## Workflow Design

### Order Fulfillment Workflow

The workflow orchestrates four main activities in sequence:

```java
@WorkflowInterface
public interface OrderFulfillmentWorkflow {
    /**
     * Main workflow method - processes an order from start to finish
     */
    @WorkflowMethod
    OrderResult processOrder(OrderRequest request);
    
    /**
     * Query method - allows external systems to check order status
     * Queries are read-only and don't modify workflow state
     */
    @QueryMethod
    String getOrderStatus();
    
    /**
     * Signal method - allows external systems to cancel an in-progress order
     * Signals modify workflow state and trigger compensation logic
     */
    @SignalMethod
    void cancelOrder(String reason);
}
```

**Key Temporal Concepts**:
- **@WorkflowMethod**: The main workflow entry point - only one per interface
- **@QueryMethod**: Read-only methods to inspect workflow state without blocking
- **@SignalMethod**: Asynchronous messages to modify workflow behavior mid-execution

**Workflow Steps**:
1. **Process Payment**: Charge customer via payment gateway (stubbed)
2. **Check & Reserve Inventory**: Verify stock and decrement inventory (real database)
3. **Ship Package**: Create shipment via 3PL API (stubbed)
4. **Notify Customer**: Send confirmation email/SMS (stubbed)

### Workflow Implementation Highlights

**Key Point for Interviews**: Workflows in Temporal must be deterministic. Activity stubs are created using `Workflow.newActivityStub()` with configuration, not through constructor injection.

```java
public class OrderFulfillmentWorkflowImpl implements OrderFulfillmentWorkflow {
    
    // Workflow state (queryable)
    private String orderStatus = "INITIATED";
    
    // Signal handling
    private boolean cancelled = false;
    private String cancellationReason;
    
    // Activity stubs with retry configuration
    // Activities are configured IN THE WORKFLOW, not via annotations
    private final PaymentActivity paymentActivity = Workflow.newActivityStub(
        PaymentActivity.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(30))
            .setRetryOptions(RetryOptions.newBuilder()
                .setInitialInterval(Duration.ofSeconds(2))
                .setMaximumInterval(Duration.ofSeconds(60))
                .setBackoffCoefficient(2.0)
                .setMaximumAttempts(5)
                .setDoNotRetry(PaymentDeclinedException.class.getName())
                .build())
            .build()
    );
    
    // Similar configuration for other activities...
    private final InventoryActivity inventoryActivity = Workflow.newActivityStub(...);
    private final ShippingActivity shippingActivity = Workflow.newActivityStub(...);
    private final NotificationActivity notificationActivity = Workflow.newActivityStub(...);
    
    @Override
    public OrderResult processOrder(OrderRequest request) {
        orderStatus = "PROCESSING_PAYMENT";
        PaymentResult paymentResult = null;
        InventoryResult inventoryResult = null;
        
        try {
            // Step 1: Process Payment
            paymentResult = paymentActivity.processPayment(request);
            
            // Check for cancellation signal
            if (cancelled) {
                compensatePayment(paymentResult);
                return OrderResult.cancelled(request.getOrderId(), cancellationReason);
            }
            
            try {
                // Step 2: Check Inventory
                orderStatus = "CHECKING_INVENTORY";
                inventoryResult = inventoryActivity.checkAndReserve(request);
                
                try {
                    // Step 3: Ship Package
                    orderStatus = "CREATING_SHIPMENT";
                    ShipmentInfo shipment = shippingActivity.createShipment(request, inventoryResult);
                    
                    // Step 4: Notify Customer
                    orderStatus = "NOTIFYING_CUSTOMER";
                    notificationActivity.sendOrderConfirmation(request, shipment);
                    
                    orderStatus = "COMPLETED";
                    return OrderResult.success(request.getOrderId(), paymentResult, 
                                              inventoryResult, shipment);
                    
                } catch (Exception e) {
                    // Compensate: Release inventory and refund payment
                    compensateInventory(inventoryResult);
                    compensatePayment(paymentResult);
                    return OrderResult.shippingFailed(request.getOrderId(), e.getMessage());
                }
                
            } catch (InsufficientStockException e) {
                // Compensate: Refund payment
                compensatePayment(paymentResult);
                return OrderResult.insufficientStock(request.getOrderId(), e.getMessage());
            }
        } catch (ActivityFailure e) {
            if (e.getCause() instanceof PaymentDeclinedException) {
                notificationActivity.sendPaymentFailureNotification(request);
                return OrderResult.paymentFailed(request.getOrderId(), "Payment declined");
            }
            throw e;
        }
    }
    
    private void compensatePayment(PaymentResult payment) {
        // Note: refundPayment takes TWO parameters: paymentId AND amount
        paymentActivity.refundPayment(payment.getPaymentId(), payment.getAmount());
    }
    
    private void compensateInventory(InventoryResult inventory) {
        inventoryActivity.releaseReservation(inventory.getReservationId());
    }
    
    @Override
    public String getOrderStatus() {
        return orderStatus;  // Query method - read workflow state
    }
    
    @Override
    public void cancelOrder(String reason) {
        // Signal method - modify workflow state
        this.cancelled = true;
        this.cancellationReason = reason;
    }
}
```

**Interview Talking Points**:
- **Determinism**: Workflows must be deterministic - no random numbers, no direct time access, no external calls
- **Activity Configuration**: Retry policies, timeouts, and non-retryable exceptions configured in workflow
- **Compensation**: Manual saga pattern implementation with try-catch blocks
- **State Management**: Workflow state persisted automatically by Temporal, survives restarts

### Activity Retry Configuration

**Important**: In the Temporal Java SDK, activity retry configuration is done in the workflow implementation, NOT via annotations on the activity interface.

```java
@ActivityInterface
public interface PaymentActivity {
    @ActivityMethod
    PaymentResult processPayment(OrderRequest request);
    
    @ActivityMethod
    String refundPayment(String paymentId, BigDecimal amount);  // Takes 2 parameters!
}
```

**Retry configuration happens in the workflow**:
```java
private final PaymentActivity paymentActivity = Workflow.newActivityStub(
    PaymentActivity.class,
    ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(30))  // Max execution time
        .setRetryOptions(RetryOptions.newBuilder()
            .setInitialInterval(Duration.ofSeconds(2))   // First retry after 2s
            .setMaximumInterval(Duration.ofSeconds(60))  // Max backoff time
            .setBackoffCoefficient(2.0)                  // Exponential: 2s, 4s, 8s, 16s...
            .setMaximumAttempts(5)                       // Give up after 5 tries
            .setDoNotRetry(PaymentDeclinedException.class.getName())  // Don't retry declined cards
            .build())
        .build()
);
```

**Interview Talking Points**:
- **Transient vs Permanent Failures**: Retry network errors (transient), don't retry declined cards (permanent)
- **Exponential Backoff**: Prevents overwhelming downstream services during outages
- **Activity Timeouts**: `StartToCloseTimeout` for single attempt, `ScheduleToCloseTimeout` for total time including retries

## Database Schema & Pre-populated Inventory

### Database Tables

The application uses PostgreSQL with Flyway migrations. The database schema includes:

- **inventory_items**: Product catalog with available and reserved quantities
- **inventory_reservations**: Tracks inventory reservations for orders (with idempotency)
- **payment_records**: Payment transactions with idempotency support
- **shipment_records**: Shipment tracking information

### Pre-populated Inventory Data

The database is automatically seeded with the following inventory items on startup:

| SKU | Product Name | Quantity |
|-----|--------------|----------|
| LAPTOP-001 | Dell XPS 15 Laptop | 50 |
| PHONE-001 | iPhone 15 Pro | 100 |
| TABLET-001 | iPad Pro 12.9 | 75 |
| HEADPHONES-001 | Sony WH-1000XM5 | 200 |
| KEYBOARD-001 | Logitech MX Keys | 150 |
| MOUSE-001 | Logitech MX Master 3S | 180 |
| MONITOR-001 | LG 27" 4K Monitor | 80 |
| WEBCAM-001 | Logitech Brio 4K | 120 |
| SPEAKER-001 | Sonos One Speaker | 90 |
| ROUTER-001 | TP-Link WiFi 6 Router | 60 |

**Important**: When starting workflows, use one of these SKUs to ensure the inventory check succeeds. The `StandaloneWorkflowStarter` uses `LAPTOP-001` by default.

## Error Handling & Saga Pattern

### Saga Pattern Implementation

The system implements the **Saga Pattern** for distributed transaction management:

#### 1. **Forward Recovery** (Transient Failures)
- **Payment API timeout**: Retry with exponential backoff (up to 5 attempts)
- **Database deadlock**: Retry immediately with jitter
- **Network issues**: Automatic retry by Temporal SDK

#### 2. **Backward Recovery** (Permanent Failures)
- **Insufficient Stock**: Refund payment → Notify customer
- **Shipping Failed**: Release inventory → Refund payment → Notify customer
- **Payment Declined**: No compensation needed (payment never succeeded) → Notify customer

### Compensation Logic

**Temporal vs Traditional Sagas**: Unlike traditional saga frameworks, Temporal doesn't have automatic compensation. You explicitly implement the saga pattern using try-catch blocks and compensation methods.

```java
// Saga compensation in workflow
try {
    PaymentResult payment = paymentActivity.processPayment(request);
    try {
        InventoryResult inventory = inventoryActivity.checkAndReserve(request);
        try {
            ShipmentInfo shipment = shippingActivity.createShipment(request, inventory);
            notificationActivity.sendOrderConfirmation(request, shipment);
            return OrderResult.success(request.getOrderId(), payment, inventory, shipment);
        } catch (Exception e) {
            // Compensate shipping failure - TWO steps back
            inventoryActivity.releaseReservation(inventory.getReservationId());
            paymentActivity.refundPayment(payment.getPaymentId(), payment.getAmount());
            return OrderResult.shippingFailed(request.getOrderId(), e.getMessage());
        }
    } catch (InsufficientStockException e) {
        // Compensate inventory failure - ONE step back
        paymentActivity.refundPayment(payment.getPaymentId(), payment.getAmount());
        return OrderResult.insufficientStock(request.getOrderId(), e.getMessage());
    }
} catch (ActivityFailure e) {
    if (e.getCause() instanceof PaymentDeclinedException) {
        // No compensation needed - payment never succeeded
        notificationActivity.sendPaymentFailureNotification(request);
        return OrderResult.paymentFailed(request.getOrderId(), "Payment declined");
    }
    throw e;
}
```

**Why This Approach Works**:
- **Durable State**: If compensation fails, Temporal automatically retries it
- **Visibility**: All compensation attempts visible in Temporal UI
- **Correctness**: Code clarity ensures compensation happens in correct order

### Activity Idempotency

**Critical for Interviews**: Temporal automatically retries activities on failure. Your activity implementations MUST be idempotent to handle retries safely.

All activities in this project use database-backed idempotency:

```java
@Component
public class PaymentActivityImpl implements PaymentActivity {
    
    private final PaymentRepository paymentRepository;
    
    @Override
    @Transactional
    public PaymentResult processPayment(OrderRequest request) {
        // Idempotency check: Use orderId as idempotency key
        String idempotencyKey = "payment-" + request.getOrderId();
        PaymentRecord existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        
        if (existing != null) {
            // Already processed - return cached result
            return existing.toPaymentResult();
        }
        
        // Simulate payment gateway call (stubbed for PoC)
        PaymentGatewayResponse response = callPaymentGateway(request);
        
        if (!response.isApproved()) {
            throw new PaymentDeclinedException("Payment declined: " + response.getDeclineReason());
        }
        
        // Save payment record for idempotency
        PaymentRecord record = new PaymentRecord();
        record.setIdempotencyKey(idempotencyKey);
        record.setOrderId(request.getOrderId());
        record.setPaymentId(response.getPaymentId());
        record.setAmount(request.getTotalAmount());
        record.setStatus("COMPLETED");
        paymentRepository.save(record);
        
        return record.toPaymentResult();
    }
    
    @Override
    @Transactional
    public String refundPayment(String paymentId, BigDecimal amount) {
        PaymentRecord payment = paymentRepository.findByPaymentId(paymentId);
        
        if ("REFUNDED".equals(payment.getStatus())) {
            // Already refunded - return existing refundId
            return payment.getRefundId();
        }
        
        String refundId = callPaymentGatewayRefund(paymentId, amount);
        payment.setStatus("REFUNDED");
        payment.setRefundId(refundId);
        paymentRepository.save(payment);
        
        return refundId;
    }
}
```

**Idempotency Strategies**:
1. **Database-backed** (this project): Store results with idempotency key, check before executing
2. **External service idempotency**: Use provider's idempotency tokens (Stripe, PayPal support this)
3. **Natural idempotency**: Some operations are naturally idempotent (e.g., SET operations)

**Interview Talking Point**: Always think "What happens if this activity runs twice?" when implementing activities.

## Best Practices (Temporal Interview Guide)

### 1. **WorkerFactory and WorkflowClient Configuration**

#### Spring Bean Configuration

**Key Concept**: The WorkerFactory is the heart of your Temporal worker application. It creates workers that poll for tasks and execute workflows/activities.

```java
@Configuration
public class TemporalConfig {
    
    @Bean
    public WorkflowServiceStubs workflowServiceStubs(
            @Value("${temporal.server.host}") String host,
            @Value("${temporal.server.port}") int port) {
        // Low-level gRPC connection to Temporal Server
        return WorkflowServiceStubs.newServiceStubs(
            WorkflowServiceStubsOptions.newBuilder()
                .setTarget(host + ":" + port)
                .build()
        );
    }
    
    @Bean
    public WorkflowClient workflowClient(WorkflowServiceStubs serviceStubs) {
        // High-level client for starting workflows and querying state
        return WorkflowClient.newInstance(serviceStubs);
    }
    
    @Bean(destroyMethod = "shutdown")
    public WorkerFactory workerFactory(
            WorkflowClient client,
            PaymentActivityImpl paymentActivity,
            InventoryActivityImpl inventoryActivity,
            ShippingActivityImpl shippingActivity,
            NotificationActivityImpl notificationActivity) {
        
        WorkerFactory factory = WorkerFactory.newInstance(client);
        
        Worker worker = factory.newWorker(
            "order-fulfillment-queue",  // Task queue name
            WorkerOptions.newBuilder()
                .setMaxConcurrentWorkflowTaskExecutionSize(50)
                .setMaxConcurrentActivityExecutionSize(100)
                .setMaxWorkerActivitiesPerSecond(200.0)
                .build()
        );
        
        // Register workflow implementation
        worker.registerWorkflowImplementationTypes(OrderFulfillmentWorkflowImpl.class);
        
        // Register activity implementations (Spring beans with DI)
        worker.registerActivitiesImplementations(
            paymentActivity,
            inventoryActivity,
            shippingActivity,
            notificationActivity
        );
        
        factory.start();  // Start polling for tasks
        
        return factory;
    }
}
```

**Interview Talking Points**:
- **Separation of Concerns**: WorkflowClient (starts workflows) vs Worker (executes workflows)
- **Task Queue**: Logical grouping - multiple workers can poll the same queue for load balancing
- **Spring Integration**: Activities as Spring beans enables dependency injection (repositories, services, etc.)

### 2. **Activity Dependencies Injection**

**Key Concept**: Activities are just Spring beans. They can inject repositories, services, and external clients.

Activities can use Spring dependency injection:

```java
@Component
public class InventoryActivityImpl implements InventoryActivity {
    
    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;
    
    @Autowired
    public InventoryActivityImpl(
            InventoryRepository inventoryRepository,
            InventoryReservationRepository reservationRepository) {
        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
    }
    
    @Override
    @Transactional
    public InventoryResult checkAndReserve(OrderRequest request) {
        // Idempotency check
        String idempotencyKey = "inventory-" + request.getOrderId();
        InventoryReservation existing = reservationRepository
            .findByIdempotencyKey(idempotencyKey);
        
        if (existing != null && !"RELEASED".equals(existing.getStatus())) {
            return existing.toInventoryResult();  // Already processed
        }
        
        // Use pessimistic write lock to prevent race conditions
        InventoryItem item = inventoryRepository
            .findBySkuWithLock(request.getItems().get(0).getSku())
            .orElseThrow(() -> new IllegalArgumentException(
                "Product not found: " + request.getItems().get(0).getSku()));
        
        if (item.getQuantity() < request.getItems().get(0).getQuantity()) {
            throw new InsufficientStockException(
                String.format("Insufficient stock for %s", item.getSku()));
        }
        
        // Reserve inventory
        item.setQuantity(item.getQuantity() - request.getItems().get(0).getQuantity());
        inventoryRepository.save(item);
        
        // Save reservation record
        InventoryReservation reservation = new InventoryReservation();
        reservation.setIdempotencyKey(idempotencyKey);
        reservation.setOrderId(request.getOrderId());
        reservation.setStatus("ACTIVE");
        reservationRepository.save(reservation);
        
        return reservation.toInventoryResult();
    }
}
```

**Interview Talking Points**:
- **Database Transactions**: Use `@Transactional` to ensure atomicity
- **Pessimistic Locking**: Prevent concurrent inventory modifications (overselling)
- **Spring Integration**: Full access to Spring ecosystem in activities

### 3. **Workflow Determinism** (Critical for Interviews)

**Most Important Concept**: Workflows are replayed from history on every decision. They MUST be deterministic.

**DO NOT** in workflow code:
- Generate random numbers (`Math.random()`, `UUID.randomUUID()`)
- Get current time directly (`System.currentTimeMillis()`, `LocalDateTime.now()`)
- Make network calls or database queries
- Read files from disk
- Use non-deterministic data structures (iteration order of HashMap)

**DO** in workflow code:
- Use `Workflow.sleep()` for delays (not `Thread.sleep()`)
- Use `Workflow.currentTimeMillis()` for time
- Use `Workflow.getLogger()` for logging (won't repeat on replay)
- Call activities for side effects
- Use `Workflow.newRandom()` for deterministic "random" numbers

**Example - Wrong**:
```java
public OrderResult processOrder(OrderRequest request) {
    String taskId = UUID.randomUUID().toString();  // ❌ BAD: Non-deterministic
    
    if (LocalDateTime.now().getHour() > 17) {      // ❌ BAD: Non-deterministic
        return OrderResult.afterHours();
    }
    
    Thread.sleep(5000);                             // ❌ BAD: Blocks workflow
    
    HttpClient client = HttpClient.newHttpClient(); // ❌ BAD: External call
    // ...
}
```

**Example - Correct**:
```java
public OrderResult processOrder(OrderRequest request) {
    // Use activity to generate UUID (activities can be non-deterministic)
    String taskId = utilityActivity.generateTaskId();
    
    // Use Workflow's time methods
    if (Workflow.currentTimeMillis() > someDeadline) {
        return OrderResult.expired();
    }
    
    // Use Workflow.sleep for delays
    Workflow.sleep(Duration.ofSeconds(5));
    
    // Use activities for external calls
    PaymentResult payment = paymentActivity.processPayment(request);
}
```

**Why?** Temporal replays workflows from event history. Non-deterministic code would produce different results on replay, causing corruption.

### 4. **Graceful Shutdown**

The `destroyMethod = "shutdown"` on the WorkerFactory bean ensures graceful shutdown:

```java
@Bean(destroyMethod = "shutdown")
public WorkerFactory workerFactory(...) {
    // ... configuration ...
    factory.start();
    return factory;
}
```

When Spring shuts down:
1. WorkerFactory stops accepting new tasks
2. In-progress activities complete (with timeout)
3. Resources are cleaned up

**Interview Talking Point**: Temporal workers can be stopped safely without losing work. In-progress workflows will be picked up by other workers or resume when this worker restarts.

### 5. **Testing Workflows**

**Key Concept**: Temporal provides `TestWorkflowEnvironment` for unit testing workflows without a running Temporal Server.

Use Temporal's TestWorkflowEnvironment:

```java
@Test
public void testOrderFulfillmentSuccess() {
    // Create test environment (runs in-memory, no server needed)
    TestWorkflowEnvironment testEnv = TestWorkflowEnvironment.newInstance();
    Worker worker = testEnv.newWorker("order-fulfillment-queue");
    
    // Register workflow and mock activities
    worker.registerWorkflowImplementationTypes(OrderFulfillmentWorkflowImpl.class);
    worker.registerActivitiesImplementations(new MockPaymentActivity(),
                                             new MockInventoryActivity(),
                                             new MockShippingActivity(),
                                             new MockNotificationActivity());
    
    testEnv.start();
    
    // Get workflow client
    WorkflowClient client = testEnv.getWorkflowClient();
    OrderFulfillmentWorkflow workflow = client.newWorkflowStub(
        OrderFulfillmentWorkflow.class,
        WorkflowOptions.newBuilder()
            .setTaskQueue("order-fulfillment-queue")
            .build()
    );
    
    // Execute workflow (synchronous in tests)
    OrderRequest request = createTestOrder();
    OrderResult result = workflow.processOrder(request);
    
    // Assertions
    assertEquals("COMPLETED", result.getStatus());
    assertNotNull(result.getPaymentResult());
    assertNotNull(result.getShipmentInfo());
    
    testEnv.close();
}

@Test
public void testOrderFulfillmentInsufficientStock() {
    TestWorkflowEnvironment testEnv = TestWorkflowEnvironment.newInstance();
    Worker worker = testEnv.newWorker("order-fulfillment-queue");
    
    worker.registerWorkflowImplementationTypes(OrderFulfillmentWorkflowImpl.class);
    
    // Mock that throws InsufficientStockException
    worker.registerActivitiesImplementations(
        new MockPaymentActivity(),
        new ThrowingInventoryActivity(),  // Simulates out of stock
        new MockShippingActivity(),
        new MockNotificationActivity()
    );
    
    testEnv.start();
    
    WorkflowClient client = testEnv.getWorkflowClient();
    OrderFulfillmentWorkflow workflow = client.newWorkflowStub(
        OrderFulfillmentWorkflow.class,
        WorkflowOptions.newBuilder()
            .setTaskQueue("order-fulfillment-queue")
            .build()
    );
    
    OrderResult result = workflow.processOrder(createTestOrder());
    
    // Verify compensation happened
    assertEquals("INSUFFICIENT_STOCK", result.getStatus());
    assertTrue(mockPaymentActivity.wasRefunded());  // Verify compensation
    
    testEnv.close();
}
```

**Interview Talking Points**:
- **Unit Testing**: TestWorkflowEnvironment runs workflows in-memory without Temporal Server
- **Time Skipping**: Can fast-forward time for testing long-running workflows
- **Deterministic Testing**: Workflows execute deterministically in tests
- **Mock Activities**: Replace real activities with mocks to test workflow logic

## Monitoring & Observability

### Temporal Web UI

**Most Important Tool**: The Temporal Web UI at http://localhost:8080 is your primary debugging tool.

Monitor workflow executions in real-time:
- **Workflow List**: See all workflow executions, filter by status
- **Execution History**: Complete event log (activity started, completed, failed, etc.)
- **Activity Details**: View inputs, outputs, errors, and retry attempts
- **Stack Traces**: Full Java stack traces for failed activities
- **Query Workflows**: Execute query methods to inspect state
- **Signal Workflows**: Send signals to running workflows

**Interview Talking Point**: Temporal's event history provides complete observability. You can debug production issues by replaying the exact sequence of events.

### Metrics

The application exposes actuator endpoints at http://localhost:8081:

- **Health**: `/actuator/health` - Liveness and readiness probes
- **Metrics**: `/actuator/metrics` - JVM, database, and custom metrics
- **Prometheus**: `/actuator/prometheus` - Metrics in Prometheus format

**Note**: In production, integrate with Prometheus/Grafana for monitoring:
- Workflow execution rate and duration
- Activity success/failure rates  
- Retry statistics
- Worker resource utilization

### Logging

Structured logging with activity context (use Activity.getExecutionContext() in activities):

```java
@Override
public PaymentResult processPayment(OrderRequest request) {
    // Get activity execution context for logging
    String activityId = Activity.getExecutionContext().getInfo().getActivityId();
    String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
    
    logger.info("Processing payment for order: {}, workflowId: {}, activityId: {}", 
                request.getOrderId(), workflowId, activityId);
    
    // ... payment logic ...
}
```

**Interview Talking Point**: Always include workflow/activity IDs in logs for correlation with Temporal UI.

## Performance Tuning

### Worker Configuration

Workers are configured in TemporalConfig.java:

```java
Worker worker = factory.newWorker(
    taskQueue,
    WorkerOptions.newBuilder()
        .setMaxConcurrentWorkflowTaskExecutionSize(50)    // Workflow tasks
        .setMaxConcurrentActivityExecutionSize(100)      // Activity tasks
        .setMaxWorkerActivitiesPerSecond(200.0)          // Rate limiting
        .build()
);
```

**Interview Talking Points**:
- **Task Queues**: Workers poll specific task queues for work
- **Concurrency**: Control how many activities run simultaneously per worker
- **Rate Limiting**: Prevent overwhelming downstream services
- **Horizontal Scaling**: Add more workers (different machines) polling the same queue for load balancing

### Database Connection Pool

Configured in application.yml:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20        # Max connections
      minimum-idle: 10             # Keep at least 10 ready
      connection-timeout: 30000    # Wait 30s for connection
```

### PoC-Specific Configuration

This PoC includes configurable failure simulation for testing Temporal's retry and compensation:

```yaml
poc:
  payment:
    failure-rate: 0.05  # 5% of payments will fail (simulates declined cards)
  shipping:
    failure-rate: 0.02  # 2% of shipments will fail (simulates 3PL issues)
```

**For Demo**: Increase these rates to demonstrate Temporal's error handling:
```bash
./mvnw spring-boot:run -Dpoc.payment.failure-rate=0.3  # 30% payment failures
```

### Activity Timeouts (Interview Deep Dive)

Understanding timeouts is critical for Temporal interviews. There are 4 types:

**1. Start-to-Close Timeout** (Most Common)
- Maximum execution time for a SINGLE activity attempt
- Example: Payment gateway should respond within 30 seconds
- Used in this project: `setStartToCloseTimeout(Duration.ofSeconds(30))`

**2. Schedule-to-Close Timeout** (Total Time)
- Maximum time from when activity is scheduled until it completes (including ALL retries)
- Example: Shipping activity might retry 5 times, total shouldn't exceed 5 minutes
- Used in this project: `setScheduleToCloseTimeout(Duration.ofMinutes(5))`

**3. Schedule-to-Start Timeout** (Queueing Time)
- Maximum time activity can wait in queue before starting
- Useful when workers might be overloaded
- Not commonly used in simple scenarios

**4. Heartbeat Timeout** (Long-Running Activities)
- Maximum time between heartbeat signals from activity
- Used for activities that take minutes/hours (e.g., large file processing)
- Activity must call `Activity.getExecutionContext().heartbeat()` periodically
- Example use case: Processing a 1GB file - send heartbeat every 10 seconds

**Interview Example**:
```java
private final ShippingActivity shippingActivity = Workflow.newActivityStub(
    ShippingActivity.class,
    ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(60))      // Single attempt: 60s
        .setScheduleToCloseTimeout(Duration.ofMinutes(5))   // Total with retries: 5min
        .setHeartbeatTimeout(Duration.ofSeconds(10))         // Must heartbeat every 10s
        .setRetryOptions(RetryOptions.newBuilder()
            .setMaximumAttempts(5)                           // Try up to 5 times
            .build())
        .build()
);
```

**Talking Point**: "Start-to-Close controls each attempt, Schedule-to-Close controls the total time budget. If an activity times out, Temporal automatically retries it according to the retry policy."

## Demonstrating Workflows via Web UI

You can start workflows directly from the Temporal Web UI (http://localhost:8080) to demonstrate both successful execution and compensation scenarios.

### 1. Demonstrate Successful Workflow Completion

1. **Open Temporal Web UI**: Navigate to [http://localhost:8080](http://localhost:8080)
2. **Click "Start Workflow"**
3. **Enter the following values:**
   - **Workflow ID**: `ORDER-demo-success-<timestamp>` (e.g., `ORDER-demo-success-001`)
   - **Task Queue**: `order-fulfillment-queue`
   - **Workflow Type**: `OrderFulfillmentWorkflow`
   - **Input Data (JSON)**:
```json
{
  "orderId": "ORDER-demo-success-001",
  "customerId": "CUST-001",
  "customerEmail": "alice@example.com",
  "customerPhone": "+1234567890",
  "items": [
    {
      "sku": "LAPTOP-001",
      "productName": "Dell XPS 15 Laptop",
      "quantity": 1,
      "price": 1999.99
    }
  ],
  "totalAmount": 1999.99,
  "shippingMethod": "STANDARD",
  "shippingAddress": {
    "street": "123 Main St",
    "city": "Metropolis",
    "state": "NY",
    "zipCode": "10001",
    "country": "USA"
  },
  "paymentDetails": {
    "paymentMethod": "CREDIT_CARD",
    "token": "tok_test_success"
  }
}
```
4. **Click Start** and observe the workflow execute all steps successfully
5. **View the workflow execution** in the UI to see event history and state transitions

### 2. Demonstrate Failure with Compensation (Saga Pattern)

1. **Open Temporal Web UI**: Navigate to [http://localhost:8080](http://localhost:8080)
2. **Click "Start Workflow"**
3. **Enter the following values:**
   - **Workflow ID**: `ORDER-demo-fail-<timestamp>` (e.g., `ORDER-demo-fail-001`)
   - **Task Queue**: `order-fulfillment-queue`
   - **Workflow Type**: `OrderFulfillmentWorkflow`
   - **Input Data (JSON)** - Request excessive quantity to trigger insufficient stock:
```json
{
  "orderId": "ORDER-demo-fail-001",
  "customerId": "CUST-002",
  "customerEmail": "bob@example.com",
  "customerPhone": "+1234567891",
  "items": [
    {
      "sku": "LAPTOP-001",
      "productName": "Dell XPS 15 Laptop",
      "quantity": 9999,
      "price": 1999.99
    }
  ],
  "totalAmount": 19999900.00,
  "shippingMethod": "STANDARD",
  "shippingAddress": {
    "street": "456 Elm St",
    "city": "Gotham",
    "state": "NJ",
    "zipCode": "07001",
    "country": "USA"
  },
  "paymentDetails": {
    "paymentMethod": "CREDIT_CARD",
    "token": "tok_test_fail"
  }
}
```
4. **Click Start** and observe:
   - Payment succeeds initially
   - Inventory check fails (insufficient stock)
   - Compensation is triggered (payment refund)
5. **View the workflow execution** to see the compensation logic in action

**Tip**: You can also test failure scenarios by using non-existent SKUs (e.g., `SKU-INVALID`) to simulate product not found errors.

## Setup & Teardown

### 🚀 Setup

**Quick automated setup:**
```bash
./start.sh
./mvnw clean package && ./mvnw spring-boot:run
```

**Detailed instructions:** [SETUP.md](SETUP.md)
- Prerequisites and system requirements
- Step-by-step manual setup
- Troubleshooting common issues
- Verification steps

### 🛑 Teardown

**Quick shutdown (preserves data):**
```bash
# Stop worker: Ctrl+C
./teardown.sh
```

**Complete cleanup (removes all data):**
```bash
./teardown.sh --clean
```

**Detailed instructions:** [TEARDOWN.md](TEARDOWN.md)
- Graceful shutdown steps
- Complete cleanup procedures
- Partial teardown scenarios
- Emergency shutdown procedures

---

## 📚 Documentation

### 🎯 For Interview Demo
- **[POC_NOTES.md](POC_NOTES.md)** - Complete demo script with talking points
- **[QUICK_REFERENCE.md](QUICK_REFERENCE.md)** - One-page cheat sheet for all commands
- **[SETUP.md](SETUP.md)** - Detailed setup instructions
- **[TEARDOWN.md](TEARDOWN.md)** - Clean shutdown procedures

### 📖 Technical Reference
- **[QUICKSTART.md](QUICKSTART.md)** - 5-minute quick reference
- **[ARCHITECTURE.md](ARCHITECTURE.md)** - System architecture and design
- **[DEPLOYMENT.md](DEPLOYMENT.md)** - Deployment options (K8s reference)
- **[PROJECT_SUMMARY.md](PROJECT_SUMMARY.md)** - Project overview and structure

## Troubleshooting

### Common Issues

1. **Worker not picking up tasks**
   - Verify task queue name matches between worker and workflow
   - Check Temporal Server is running: `docker ps | grep temporal`
   - Ensure worker is registered: Look for "Worker started successfully" in logs

2. **Port conflicts**
   - PostgreSQL (5432), Temporal (7233), Temporal Web UI (8080)
   - Kill conflicting processes: `lsof -ti:8080 | xargs kill -9`

3. **Docker Desktop issues on Mac**
   - Ensure Docker Desktop has at least 4GB memory allocated
   - Restart Docker Desktop if containers won't start

## Support

For issues and questions:
- **Temporal Docs**: https://docs.temporal.io/dev-guide/java
- **Temporal Community**: https://temporal.io/community
- **Temporal Java SDK**: https://github.com/temporalio/sdk-java

---

**Built with ❤️ using Temporal.io and Spring Boot** | [POC_NOTES.md](POC_NOTES.md) for interview demo script
