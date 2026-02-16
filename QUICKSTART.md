# Temporal Order Fulfillment - Quick Start Guide (PoC)

🎯 **Goal**: Get this demo running on your Mac and demonstrate Temporal's workflow orchestration in under 5 minutes!

## Prerequisites Checklist
- [ ] macOS (tested on M3 Pro with Sonoma 14.8.3)
- [ ] Java 17+ installed (`java -version`)
- [ ] Docker Desktop for Mac running
- [ ] At least 4GB RAM available
- [ ] Ports available: 5432 (PostgreSQL), 7233 (Temporal), 8080 (Temporal Web)

## 🚀 One-Command Quick Start

```bash
# Make the script executable
chmod +x start.sh

# Start everything
./start.sh
```

This will:
1. Start Temporal Server (all-in-one container)
2. Start PostgreSQL container
3. Build the Spring Boot application
4. Run Flyway database migrations
5. Start the Temporal worker

## ✅ Verify It's Working & Test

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
  - ✅ Retry attempts (payment/shipping may fail - see configured failure rates)
  - ✅ Compensation logic (Saga Pattern) if failures occur

### Step 4: Check the Worker Logs
Look for `[STUB]` markers in the console output:
```
[STUB] Calling payment gateway...
[STUB] Calling 3PL shipping API...
[STUB] Sending email notification...
```

These indicate simulated external services.

## 🎯 Demo Compensation (Saga Pattern)

The system is configured with intentional failures:
- **5% payment failure rate**
- **2% shipping failure rate**

Run multiple workflows to see failures and compensation:

```bash
# Run 10 workflows - some will fail and compensate
for i in {1..10}; do
  ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.TestWorkflowStarter"
  sleep 2
done
```

In Temporal Web UI, you'll see:
- Some workflows succeed (all green)
- Some workflows compensate (payment refunded after shipping failure)
- Automatic retries before giving up

## 🗣️ Interview Talking Points

When demonstrating to Temporal Technologies, highlight:

### 1. Workflow Orchestration
- Sequential execution: Payment → Inventory → Shipping → Notification
- Activity stubs with custom retry policies
- Workflow state automatically persisted by Temporal

### 2. Saga Pattern Implementation
- Compensation methods: `compensatePayment()`, `compensateInventory()`
- Triggered automatically when later steps fail
- Observable in event history (Web UI)

### 3. Resilience & Fault Tolerance
- Configurable failure rates for realistic testing
- Automatic retries with exponential backoff
- Activities can fail - system recovers gracefully

### 4. Activity Heartbeats
- Shipping activity reports progress every 5 seconds
- Temporal detects stuck/crashed activities
- Can resume long-running operations

### 5. Database Consistency
- Inventory uses pessimistic locking (`SELECT FOR UPDATE`)
- Payment records have idempotency checks (prevent double-charging)
- Spring transactions ensure ACID properties

## 📊 Inspect the Database

```bash
# Connect to PostgreSQL
docker exec -it order-fulfillment-postgres psql -U admin -d orderfulfillment

# View inventory
SELECT * FROM inventory_items;

# View payment records
SELECT order_id, payment_status, amount, created_at FROM payment_records;

# View shipment records  
SELECT order_id, shipment_status, tracking_number FROM shipment_records;

# View inventory reservations
SELECT * FROM inventory_reservations WHERE reservation_status = 'RESERVED';
```

## 🛑 Shutdown

```bash
# Stop the worker (Ctrl+C in terminal)

# Stop Docker containers
docker-compose down

# Clean slate (remove volumes)
docker-compose down -v
```
