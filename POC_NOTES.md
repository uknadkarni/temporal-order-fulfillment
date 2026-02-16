# PoC Demo Notes - Temporal Order Fulfillment

## 🎯 Purpose
This is a **Proof of Concept** for an interview with Temporal Technologies, demonstrating knowledge of:
- Temporal.io workflow orchestration
- Saga Pattern with compensation logic
- Fault tolerance and retry mechanisms
- Activity heartbeats for long-running operations
- Database consistency with distributed workflows

## 🔧 What's Real vs. Stubbed

### ✅ Real Implementations
- **Temporal Workflow Engine**: Full production SDK (1.20.x)
- **PostgreSQL Database**: Actual database with transactions
- **Inventory Management**: Real pessimistic locking (`SELECT FOR UPDATE`)
- **Payment Records**: Persisted with idempotency checks
- **Shipment Records**: Persisted to database
- **Saga Pattern**: Actual compensation logic

### ❌ Stubbed (Simulated) Components
- **Payment Gateway API**: Simulated with 5% configurable failure rate
- **3PL Shipping API**: Simulated with 2% configurable failure rate
- **Email/SMS Service**: Console logging only

All stubbed services are marked with `[STUB]` in logs for clarity.

## 🚀 Quick Demo Script

### 1. Start the System (1 minute)
```bash
./start.sh
```
Wait for "Worker started successfully" message.

### 2. Open Temporal Web UI
Navigate to http://localhost:8080

### 3. Run a Successful Workflow (30 seconds)
```bash
./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
```

**Show**: 
- Temporal Web UI event history
- Worker console logs with `[STUB]` markers
- Sequential activity execution
- Workflow completion

### 4. Trigger Failures & Compensation (2 minutes)
```bash
# Run 10 workflows - some will fail
for i in {1..10}; do
  ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
  sleep 2
done
```

**Show**:
- Some workflows succeed (green)
- Some workflows retry activities (yellow warnings)
- Some workflows compensate (payment refunded after shipping failure)
- Event history showing:
  - Activity retry attempts
  - Compensation method calls
  - Final workflow state (completed or failed)

### 5. Inspect Database (1 minute)
```bash
docker exec -it order-fulfillment-postgres psql -U admin -d orderfulfillment
```

```sql
-- Show inventory changes
SELECT product_id, quantity_available, quantity_reserved FROM inventory_items;

-- Show payment records
SELECT order_id, payment_status, amount FROM payment_records ORDER BY created_at DESC LIMIT 5;

-- Show shipment records
SELECT order_id, shipment_status FROM shipment_records ORDER BY created_at DESC LIMIT 5;
```

**Show**: Data consistency despite distributed operations.

## 🗣️ Key Talking Points

### 1. Workflow Orchestration
> "This workflow orchestrates four activities sequentially: payment → inventory reservation → shipping → notification. Each activity is implemented as a Spring bean with Temporal retry policies."

**Code Reference**: [OrderFulfillmentWorkflowImpl.java](src/main/java/com/example/orderfulfillment/workflow/OrderFulfillmentWorkflowImpl.java#L45-L70)

### 2. Saga Pattern
> "I implemented the Saga Pattern with compensation logic. If the shipping step fails after payment succeeds, the workflow automatically calls `compensatePayment()` to refund the customer."

**Code Reference**: [OrderFulfillmentWorkflowImpl.java](src/main/java/com/example/orderfulfillment/workflow/OrderFulfillmentWorkflowImpl.java#L90-L105)

**Demo**: In Temporal Web UI, click on a failed workflow → Event History → see "ActivityTaskScheduled: compensatePayment"

### 3. Fault Tolerance
> "I configured retry policies with exponential backoff. Payment activity retries up to 3 times with 2x backoff starting at 1 second. This handles transient failures automatically."

**Code Reference**: [OrderFulfillmentWorkflowImpl.java](src/main/java/com/example/orderfulfillment/workflow/OrderFulfillmentWorkflowImpl.java#L32-L35)

**Demo**: In Temporal Web UI, find a workflow with retry attempts → show increasing intervals between attempts

### 4. Activity Heartbeats
> "The shipping activity uses heartbeats to report progress every 5 seconds. This allows Temporal to detect if an activity crashes mid-execution and can resume from the last heartbeat."

**Code Reference**: [ShippingActivityImpl.java](src/main/java/com/example/orderfulfillment/activity/impl/ShippingActivityImpl.java#L65-L70)

### 5. Database Consistency
> "For inventory, I use pessimistic locking with `SELECT FOR UPDATE` to prevent race conditions when multiple workflows try to reserve the same item concurrently."

**Code Reference**: [InventoryRepository.java](src/main/java/com/example/orderfulfillment/repository/InventoryRepository.java#L15-L16)

**Code Reference**: [PaymentActivityImpl.java](src/main/java/com/example/orderfulfillment/activity/impl/PaymentActivityImpl.java#L45-L50) - Idempotency check

### 6. Configurability
> "To test the system's resilience, I added configurable failure rates in `application.yml`. Payment fails 5% of the time, shipping 2%. This demonstrates how Temporal handles real-world failures."

**Code Reference**: [application.yml](src/main/resources/application.yml#L35-L40)

## 🐛 Expected Behaviors

### Normal Execution Flow
1. Payment activity: `[STUB] Calling payment gateway` → SUCCESS
2. Inventory activity: Reserves stock in database → SUCCESS
3. Shipping activity: `[STUB] Calling 3PL API` → SUCCESS
4. Notification activity: `[STUB] Sending email` → SUCCESS
5. Workflow completes successfully

### Failure with Compensation
1. Payment activity → SUCCESS (payment record saved)
2. Inventory activity → SUCCESS (stock reserved)
3. Shipping activity → FAILURE (random 2% failure rate)
4. **Compensation begins**:
   - `compensateInventory()` releases the reservation
   - `compensatePayment()` refunds the payment (record updated)
5. Workflow completes with compensation

### Transient Failure with Retry
1. Payment activity → FAILURE (first attempt)
2. Temporal waits 1 second (retry policy)
3. Payment activity → FAILURE (second attempt)
4. Temporal waits 2 seconds (exponential backoff)
5. Payment activity → SUCCESS (third attempt)
6. Workflow continues normally

## 📊 Metrics to Highlight

From Temporal Web UI, you can show:
- **Workflow Duration**: Typically 10-15 seconds for successful runs
- **Activity Retry Count**: Number of retry attempts before success/failure
- **Pending Activities**: Real-time view of what's executing
- **Event History**: Complete audit trail of every step

## 🔧 Adjusting Failure Rates

Edit [application.yml](src/main/resources/application.yml):

```yaml
poc:
  payment:
    failure-rate: 0.20  # 20% payment failures
  shipping:
    failure-rate: 0.15  # 15% shipping failures
```

Restart the worker (`Ctrl+C` and `./mvnw spring-boot:run`) to apply changes.

## 💡 Advanced Demonstrations (If Time Permits)

### Query Workflow State
```java
// While workflow is running
String status = stub.getOrderStatus();
```

### Cancel a Workflow
```java
stub.cancelOrder("Customer requested cancellation");
```

### Child Workflows
> "In a production system, I'd extract the payment processing into a child workflow so it can be reused by other parent workflows like refunds or subscriptions."

### Workflow Versioning
> "Temporal supports workflow versioning, so I could deploy a new version of this workflow without breaking in-flight executions from the old version."

## 🛑 Cleanup

```bash
# Stop worker (Ctrl+C)

# Stop infrastructure
docker-compose down

# Clean slate
docker-compose down -v
```

## 📚 Additional Resources

- [Temporal Best Practices](https://docs.temporal.io/dev-guide/java/best-practices)
- [Saga Pattern Documentation](https://docs.temporal.io/dev-guide/java/features#saga-pattern)
- [Activity Heartbeats](https://docs.temporal.io/dev-guide/java/features#activity-heartbeats)
