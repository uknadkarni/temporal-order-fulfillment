# Temporal Order Fulfillment - Quick Start Guide

Get the system running locally in under 5 minutes.

## Prerequisites

- [ ] Java 17+ installed (`java -version`)
- [ ] Docker Desktop running
- [ ] At least 4GB RAM available
- [ ] Ports available: 5432 (PostgreSQL), 7233 (Temporal), 8080 (Temporal Web)

## One-Command Quick Start

```bash
# Make the script executable
chmod +x start.sh

# Start infrastructure
./start.sh
```

This will:
1. Start Temporal Server (all-in-one container)
2. Start PostgreSQL container
3. Wait for services to be ready

## Build and Run the Worker

```bash
# Build the application
./mvnw clean package

# Run the worker
./mvnw spring-boot:run
```

Wait for the message: `Worker started successfully for task queue: order-fulfillment-queue`

## Verify It's Working

### Step 1: Open Temporal Web UI
Open http://localhost:8080 in your browser - you should see the Temporal dashboard.

### Step 2: Trigger a Test Workflow
In a **new terminal**:
```bash
./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
```

### Step 3: Watch the Workflow Execute
- Go back to http://localhost:8080
- Click on the "default" namespace
- You'll see your workflow (ID starts with "ORDER-")
- Click on it to view:
  - ✅ Event history (every activity execution)
  - ✅ Activity timelines
  - ✅ Retry attempts if failures occur
  - ✅ Compensation logic (Saga Pattern) for failed workflows

### Step 4: Check the Worker Logs
Review the console output to see:
- Workflow execution steps
- Activity completions
- Any retry attempts
- Compensation activities if triggered

## Testing the Saga Pattern

The system includes configurable failure rates for testing:
- 5% payment failure rate
- 2% shipping failure rate

Run multiple workflows to observe the system handling failures:

```bash
# Run 10 workflows - some may fail and compensate
for i in {1..10}; do
  ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
  sleep 2
done
```

In Temporal Web UI, you'll observe:
- Successful workflows (all activities complete)
- Failed workflows with compensation (payment refunded after shipping failure)
- Automatic retries with exponential backoff

## Key Features to Observe

### 1. Workflow Orchestration
- Sequential execution: Payment → Inventory → Shipping → Notification
- Activity stubs with custom retry policies
- Workflow state automatically persisted by Temporal

### 2. Saga Pattern Implementation
- Compensation methods: `compensatePayment()`, `compensateInventory()`
- Triggered automatically when later steps fail
- Observable in event history (Web UI)

### 3. Resilience & Fault Tolerance
- Automatic retries with exponential backoff
- Activities can fail - system recovers gracefully
- Durable execution survives crashes

### 4. Activity Heartbeats
- Shipping activity reports progress periodically
- Temporal detects stuck/crashed activities
- Can resume long-running operations

### 5. Database Consistency
- Inventory uses pessimistic locking (`SELECT FOR UPDATE`)
- Payment records have idempotency checks (prevent double-charging)
- Spring transactions ensure ACID properties

## Inspect the Database

```bash
# Connect to PostgreSQL
docker exec -it order-fulfillment-postgres psql -U admin -d orderfulfillment
```

```sql
-- View inventory
SELECT * FROM inventory_items;

-- View payment records
SELECT order_id, payment_status, amount, created_at FROM payment_records;

-- View shipment records  
SELECT order_id, shipment_status, tracking_number FROM shipment_records;

-- View inventory reservations
SELECT * FROM inventory_reservations WHERE reservation_status = 'RESERVED';
```

## Starting Workflows via Temporal Web UI

You can also start workflows directly from the Temporal Web UI:

1. Open http://localhost:8080
2. Click "Start Workflow"
3. Enter:
   - **Workflow ID**: `ORDER-test-001`
   - **Task Queue**: `order-fulfillment-queue`
   - **Workflow Type**: `OrderFulfillmentWorkflow`
4. Paste this JSON as input:

```json
{
  "orderId": "ORDER-test-001",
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
    "city": "New York",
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

## Shutdown

```bash
# Stop the worker (Ctrl+C in terminal)

# Stop Docker containers
./teardown.sh

# Complete cleanup (remove volumes and data)
./teardown.sh --clean
```

## Troubleshooting

**Worker not connecting to Temporal**
- Verify Temporal Server is running: `docker ps | grep temporal`
- Check port 7233 is accessible: `telnet localhost 7233`

**Database connection errors**
- Verify PostgreSQL is running: `docker ps | grep postgres`
- Check logs: `docker logs order-fulfillment-postgres`

**Port conflicts**
- Check for conflicts: `lsof -i :8080`
- Kill conflicting processes if needed

## Next Steps

- Review [ARCHITECTURE.md](ARCHITECTURE.md) for detailed system design
- See [DEPLOYMENT.md](DEPLOYMENT.md) for production deployment options
- Check [SETUP.md](SETUP.md) for detailed setup instructions
- Refer to [QUICK_REFERENCE.md](QUICK_REFERENCE.md) for command cheat sheet
