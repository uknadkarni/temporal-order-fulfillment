# Distributed Order Fulfillment System

A production-grade order fulfillment system built with Temporal.io and Spring Boot 3, demonstrating distributed transaction management with the Saga pattern.

---

## Access Points

- 🌐 Temporal Web UI: http://localhost:8080
- 🗄️ PostgreSQL: localhost:5432
  - Database: orderfulfillment
  - User: admin
  - Password: admin
- 📊 Worker Metrics: http://localhost:8081/actuator

---

## Table of Contents

- [Overview](#overview)
- [Quick Start](#quick-start)
- [System Architecture](#system-architecture)
- [Tech Stack](#tech-stack)
- [Workflow Design](#workflow-design)
- [Error Handling & Saga Pattern](#error-handling--saga-pattern)
- [Database Schema](#database-schema--pre-populated-inventory)
- [Best Practices](#best-practices)
- [Monitoring & Observability](#monitoring--observability)
- [Documentation](#documentation)

## Overview

This system demonstrates enterprise-level workflow orchestration using Temporal.io, implementing a complete order fulfillment pipeline with payment processing, inventory management, shipping coordination, and customer notifications.

### What is Temporal?

Temporal is a **durable execution platform** that guarantees your code runs to completion, even in the face of failures. It provides:

- **Durable Execution**: Workflow state is persisted automatically - survives crashes, restarts, and upgrades
- **Transparent Retries**: Automatic activity retries with exponential backoff
- **Saga Pattern Built-in**: Simplified compensation logic for distributed transactions
- **Time Travel Debugging**: Full event history allows replaying exact workflow execution
- **Workflow as Code**: Write workflows in your programming language (Java, Go, Python, TypeScript) - no YAML/JSON state machines

### Key Features Demonstrated

- **Durable Workflow Execution**: Workflows survive process crashes and automatically resume
- **Saga Pattern**: Comprehensive compensation logic for distributed transactions
- **Activity Retry Policies**: Exponential backoff with configurable retry strategies
- **Error Handling**: Distinction between transient (retryable) and permanent (non-retryable) failures
- **Workflow Interaction**: Query and signal methods for real-time workflow control
- **Spring Boot Integration**: Activities as Spring beans with full dependency injection support
- **Database Integration**: PostgreSQL with JPA/Hibernate and Flyway migrations

### System Scope

- ✅ Complete workflow orchestration with Temporal.io
- ✅ Real database operations with PostgreSQL (inventory management, payment tracking, shipment records)
- ✅ Saga pattern implementation with automatic compensation
- ✅ Activity heartbeats for long-running operations
- ✅ Configurable failure simulation for testing resilience
- ✅ Local development environment with Docker Compose
- ✅ Kubernetes deployment manifests (reference implementation)

## Quick Start

```bash
# 1. Start infrastructure (Temporal + PostgreSQL)
./start.sh

# 2. Build and run the worker
./mvnw clean package && ./mvnw spring-boot:run

# 3. In a new terminal, trigger a test workflow
./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"

# 4. View execution in Temporal Web UI
open http://localhost:8080
```

For detailed setup instructions, see [SETUP.md](SETUP.md).

## System Architecture

![Order Fulfillment System Design](Temporal.png)

### Local Development Architecture

```
┌─────────────────────────────────────────────────────────────────────────┐
│                      Docker Compose Environment                          │
│                                                                          │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │         Temporal Server (All-in-One Container)                   │  │
│  │  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐        │  │
│  │  │ Frontend │  │ History  │  │ Matching │  │  Web UI  │        │  │
│  │  │  :7233   │  │  Service │  │  Service │  │  :8080   │        │  │
│  │  └──────────┘  └──────────┘  └──────────┘  └──────────┘        │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                          │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │      PostgreSQL Container :5432                                  │  │
│  │  - Order Fulfillment DB (inventory, payments, shipments)         │  │
│  └──────────────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────────────┐
│      Order Fulfillment Worker (Spring Boot)                          │
│                                                                       │
│  ┌────────────────┐           ┌────────────────────────────┐        │
│  │  Workflow      │           │  Activities                │        │
│  │  Execution     │─────────▶ │  - Payment Processing      │        │
│  │  Engine        │           │  - Inventory Management    │        │
│  │                │           │  - Shipping Coordination   │        │
│  │                │           │  - Customer Notifications  │        │
│  └────────────────┘           └────────────────────────────┘        │
└──────────────────────────────────────────────────────────────────────┘
```

## Tech Stack

- **Workflow Engine**: Temporal.io 1.31.0
- **Application Framework**: Spring Boot 3.2.0
- **Language**: Java 17
- **Database**: PostgreSQL 14
- **ORM**: Spring Data JPA / Hibernate
- **Database Migrations**: Flyway
- **Containerization**: Docker & Docker Compose
- **Orchestration**: Kubernetes (optional)
- **Monitoring**: Spring Actuator, Prometheus-compatible metrics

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
- **@WorkflowMethod**: The main workflow entry point
- **@QueryMethod**: Read-only methods to inspect workflow state without blocking
- **@SignalMethod**: Asynchronous messages to modify workflow behavior mid-execution

**Workflow Steps**:
1. **Process Payment**: Charge customer via payment gateway
2. **Check & Reserve Inventory**: Verify stock availability and reserve items
3. **Create Shipment**: Coordinate shipping with 3PL provider
4. **Notify Customer**: Send confirmation via email/SMS

### Workflow Implementation

```java
@WorkflowImpl(taskQueues = "order-fulfillment-queue")
public class OrderFulfillmentWorkflowImpl implements OrderFulfillmentWorkflow {
    
    // Workflow state (queryable)
    private String orderStatus = "INITIATED";
    
    // Activity stubs with retry configuration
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
    
    @Override
    public OrderResult processOrder(OrderRequest request) {
        orderStatus = "PROCESSING_PAYMENT";
        PaymentResult paymentResult = null;
        InventoryResult inventoryResult = null;
        
        try {
            // Step 1: Process Payment
            paymentResult = paymentActivity.processPayment(request);
            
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
        paymentActivity.refundPayment(payment.getPaymentId(), payment.getAmount());
    }
    
    private void compensateInventory(InventoryResult inventory) {
        inventoryActivity.releaseReservation(inventory.getReservationId());
    }
}
```

### Activity Retry Configuration

In Temporal, activity retry policies are configured in the workflow, not on the activity interface:

```java
private final PaymentActivity paymentActivity = Workflow.newActivityStub(
    PaymentActivity.class,
    ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(30))  // Max execution time per attempt
        .setRetryOptions(RetryOptions.newBuilder()
            .setInitialInterval(Duration.ofSeconds(2))   // First retry after 2s
            .setMaximumInterval(Duration.ofSeconds(60))  // Max backoff time
            .setBackoffCoefficient(2.0)                  // Exponential: 2s, 4s, 8s, 16s...
            .setMaximumAttempts(5)                       // Give up after 5 tries
            .setDoNotRetry(PaymentDeclinedException.class.getName())  // Don't retry permanent failures
            .build())
        .build()
);
```

**Design Principles**:
- **Transient vs Permanent Failures**: Retry network errors (transient), don't retry declined cards (permanent)
- **Exponential Backoff**: Prevents overwhelming downstream services during outages
- **Activity Timeouts**: `StartToCloseTimeout` for single attempt, `ScheduleToCloseTimeout` for total time including retries

## Error Handling & Saga Pattern

### Saga Pattern Implementation

The system implements the **Saga Pattern** for distributed transaction management:

#### Forward Recovery (Transient Failures)
- **Payment API timeout**: Retry with exponential backoff (up to 5 attempts)
- **Database deadlock**: Retry immediately with jitter
- **Network issues**: Automatic retry by Temporal SDK

#### Backward Recovery (Permanent Failures)
- **Insufficient Stock**: Refund payment → Notify customer
- **Shipping Failed**: Release inventory → Refund payment → Notify customer
- **Payment Declined**: No compensation needed → Notify customer

### Compensation Execution Flow

```
Start Order → Process Payment → Check Inventory → Create Shipment → Notify Customer → Complete
     │              │                  │                 │                │
     │              ✓                  ✓                 ✓                ✓
     │         Payment OK        Stock Available    Shipment Created  Email Sent
     │
     └─ Durable state persisted at each step

Failure Scenario 1: Insufficient Stock
Start → Payment ✓ → Inventory ✗
                        │
                   Compensate:
                   └─ Refund Payment
                   └─ Notify Customer

Failure Scenario 2: Shipping Failure
Start → Payment ✓ → Inventory ✓ → Shipping ✗
                                      │
                                 Compensate:
                                 ├─ Release Inventory
                                 ├─ Refund Payment
                                 └─ Notify Customer
```

### Activity Idempotency

All activities implement database-backed idempotency to handle retries safely:

```java
@Component
public class PaymentActivityImpl implements PaymentActivity {
    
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
        
        // Process payment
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
}
```

## Database Schema & Pre-populated Inventory

### Database Tables

- **inventory_items**: Product catalog with available and reserved quantities
- **inventory_reservations**: Tracks inventory reservations for orders with idempotency
- **payment_records**: Payment transactions with idempotency support
- **shipment_records**: Shipment tracking information

### Pre-populated Inventory Data

The database is automatically seeded with inventory on startup:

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

## Best Practices

### 1. WorkerFactory and WorkflowClient Configuration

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
            "order-fulfillment-queue",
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
        
        factory.start();
        
        return factory;
    }
}
```

### 2. Activity Dependency Injection

Activities are Spring beans and support full dependency injection:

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
            return existing.toInventoryResult();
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

### 3. Workflow Determinism

**Critical**: Workflows are replayed from history on every decision. They MUST be deterministic.

**DO NOT** in workflow code:
- Generate random numbers (`Math.random()`, `UUID.randomUUID()`)
- Get current time directly (`System.currentTimeMillis()`, `LocalDateTime.now()`)
- Make network calls or database queries
- Read files from disk
- Use non-deterministic data structures

**DO** in workflow code:
- Use `Workflow.sleep()` for delays
- Use `Workflow.currentTimeMillis()` for time
- Use `Workflow.getLogger()` for logging
- Call activities for side effects
- Use `Workflow.newRandom()` for deterministic "random" numbers

### 4. Testing Workflows

Use Temporal's TestWorkflowEnvironment for unit testing:

```java
@Test
public void testOrderFulfillmentSuccess() {
    TestWorkflowEnvironment testEnv = TestWorkflowEnvironment.newInstance();
    Worker worker = testEnv.newWorker("order-fulfillment-queue");
    
    worker.registerWorkflowImplementationTypes(OrderFulfillmentWorkflowImpl.class);
    worker.registerActivitiesImplementations(
        new MockPaymentActivity(),
        new MockInventoryActivity(),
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
    
    OrderRequest request = createTestOrder();
    OrderResult result = workflow.processOrder(request);
    
    assertEquals("COMPLETED", result.getStatus());
    assertNotNull(result.getPaymentResult());
    assertNotNull(result.getShipmentInfo());
    
    testEnv.close();
}
```

## Monitoring & Observability

### Temporal Web UI

The Temporal Web UI at http://localhost:8080 provides:
- **Workflow List**: All workflow executions with filtering
- **Execution History**: Complete event log for each workflow
- **Activity Details**: View inputs, outputs, errors, and retry attempts
- **Stack Traces**: Full Java stack traces for failed activities
- **Query Workflows**: Execute query methods to inspect state
- **Signal Workflows**: Send signals to running workflows

### Metrics

Spring Actuator exposes metrics at http://localhost:8081/actuator:

- **Health**: `/actuator/health` - Liveness and readiness probes
- **Metrics**: `/actuator/metrics` - JVM, database, and custom metrics
- **Prometheus**: `/actuator/prometheus` - Metrics in Prometheus format

### Structured Logging

All activities include workflow context in logs:

```java
@Override
public PaymentResult processPayment(OrderRequest request) {
    String activityId = Activity.getExecutionContext().getInfo().getActivityId();
    String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
    
    logger.info("Processing payment for order: {}, workflowId: {}, activityId: {}", 
                request.getOrderId(), workflowId, activityId);
    
    // Payment processing logic
}
```

## Performance Tuning

### Worker Configuration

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

### Database Connection Pool

Configured in application.yml:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 10
      connection-timeout: 30000
```

### Activity Timeouts

Understanding the four types of activity timeouts:

**1. Start-to-Close Timeout**
- Maximum execution time for a single activity attempt
- Example: `setStartToCloseTimeout(Duration.ofSeconds(30))`

**2. Schedule-to-Close Timeout**
- Maximum time from when activity is scheduled until completion (including all retries)
- Example: `setScheduleToCloseTimeout(Duration.ofMinutes(5))`

**3. Schedule-to-Start Timeout**
- Maximum time activity can wait in queue before starting
- Useful when workers might be overloaded

**4. Heartbeat Timeout**
- Maximum time between heartbeat signals from activity
- Used for long-running activities (minutes/hours)

## Starting Workflows

### Via Code

```java
WorkflowClient client = workflowClient;
OrderFulfillmentWorkflow workflow = client.newWorkflowStub(
    OrderFulfillmentWorkflow.class,
    WorkflowOptions.newBuilder()
        .setWorkflowId("ORDER-" + orderId)
        .setTaskQueue("order-fulfillment-queue")
        .build()
);

OrderResult result = workflow.processOrder(orderRequest);
```

### Via Temporal Web UI

1. Open http://localhost:8080
2. Click "Start Workflow"
3. Enter:
   - **Workflow ID**: `ORDER-demo-001`
   - **Task Queue**: `order-fulfillment-queue`
   - **Workflow Type**: `OrderFulfillmentWorkflow`
   - **Input Data**: See example JSON below

**Successful Order Example**:
```json
{
  "orderId": "ORDER-demo-001",
  "customerId": "CUST-001",
  "customerEmail": "customer@example.com",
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

## Setup & Teardown

### Setup

```bash
# Quick automated setup
./start.sh
./mvnw clean package && ./mvnw spring-boot:run
```

See [SETUP.md](SETUP.md) for detailed instructions.

### Teardown

```bash
# Stop worker: Ctrl+C
# Shutdown infrastructure
./teardown.sh

# Complete cleanup (removes all data)
./teardown.sh --clean
```

See [TEARDOWN.md](TEARDOWN.md) for detailed instructions.

## Documentation

- **[QUICKSTART.md](QUICKSTART.md)** - Quick reference guide
- **[ARCHITECTURE.md](ARCHITECTURE.md)** - System architecture and design
- **[SETUP.md](SETUP.md)** - Detailed setup instructions
- **[TEARDOWN.md](TEARDOWN.md)** - Shutdown procedures
- **[DEPLOYMENT.md](DEPLOYMENT.md)** - Deployment options and Kubernetes reference
- **[QUICK_REFERENCE.md](QUICK_REFERENCE.md)** - Command cheat sheet

## Troubleshooting

### Common Issues

**Worker not picking up tasks**
- Verify task queue name matches between worker and workflow
- Check Temporal Server is running: `docker ps | grep temporal`
- Ensure worker is registered: Look for "Worker started successfully" in logs

**Port conflicts**
- Required ports: PostgreSQL (5432), Temporal (7233), Temporal Web UI (8080)
- Check for conflicts: `lsof -i :8080`
- Kill conflicting processes: `lsof -ti:8080 | xargs kill -9`

**Docker Desktop issues**
- Ensure Docker Desktop has at least 4GB memory allocated
- Restart Docker Desktop if containers won't start

## Resources

- **Temporal Documentation**: https://docs.temporal.io/dev-guide/java
- **Temporal Community**: https://temporal.io/community
- **Temporal Java SDK**: https://github.com/temporalio/sdk-java
- **Spring Boot**: https://spring.io/projects/spring-boot

---

**Built with Temporal.io and Spring Boot**
