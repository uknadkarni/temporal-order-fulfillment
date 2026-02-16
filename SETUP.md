# Setup Guide - Order Fulfillment System PoC

Complete instructions for setting up the Order Fulfillment System on your local machine.

## 📋 Prerequisites

### Required Software

1. **Java 17 or higher**
   ```bash
   # Check your Java version
   java -version
   
   # Should output something like:
   # openjdk version "17.0.x" or higher
   ```
   
   If not installed:
   - **macOS**: `brew install openjdk@17`
   - **Linux**: `sudo apt install openjdk-17-jdk` (Ubuntu/Debian)

2. **Docker Desktop**
   - **macOS**: Download from https://www.docker.com/products/docker-desktop
   - **Linux**: Install Docker and Docker Compose
   
   ```bash
   # Verify Docker is running
   docker --version
   docker-compose --version
   
   # Check Docker daemon is running
   docker ps
   ```

3. **Maven** (Optional - project includes Maven wrapper)
   ```bash
   # Check if Maven is installed
   mvn --version
   
   # If not, you can use the included wrapper: ./mvnw
   ```

### System Requirements

- **RAM**: At least 4GB available (8GB recommended)
- **Disk Space**: At least 2GB free
- **Ports**: Ensure these ports are available:
  - `5432` - PostgreSQL
  - `7233` - Temporal gRPC endpoint
  - `8080` - Temporal Web UI
  - `8081` - Worker metrics/actuator

### Verify Ports Are Available

```bash
# Check if ports are in use
lsof -i :5432
lsof -i :7233
lsof -i :8080
lsof -i :8081

# If any ports are in use, stop the conflicting services
# Or kill the process:
# lsof -ti:8080 | xargs kill -9
```

---

## 🚀 Quick Setup (Automated)

### Step 1: Make Start Script Executable

```bash
cd /Users/ut/workspace/temporal/order-fulfillment
chmod +x start.sh
chmod +x teardown.sh
```

### Step 2: Run the Start Script

```bash
./start.sh
```

This script will:
1. ✅ Check if Docker is running
2. ✅ Start Temporal Server container
3. ✅ Start PostgreSQL container
4. ✅ Start Temporal Web UI container
5. ✅ Wait for all services to be healthy
6. ✅ Show you the next steps

**Expected Output:**
```
==========================================
Order Fulfillment System - Quick Start
==========================================

✅ Docker is running

📦 Starting Temporal Server and PostgreSQL...
⏳ Waiting for services to be healthy...
  Waiting for PostgreSQL...
✅ PostgreSQL is ready
  Waiting for Temporal Server (attempt 1/30)...
  Waiting for Temporal Server (attempt 2/30)...
✅ Temporal Server is ready

==========================================
✅ All services are running!
==========================================

🌐 Temporal Web UI: http://localhost:8080
🗄️  PostgreSQL: localhost:5432
   - Database: orderfulfillment
   - User: admin
   - Password: admin
```

### Step 3: Build the Application

```bash
# Clean build (recommended for first time)
./mvnw clean package

# Or skip tests for faster build
./mvnw clean package -DskipTests
```

**Expected Output:**
```
[INFO] BUILD SUCCESS
[INFO] Total time: 30.123 s
```

### Step 4: Start the Worker

```bash
# Start the Temporal worker
./mvnw spring-boot:run
```

**Wait for this message:**
```
Worker started successfully for task queue: order-fulfillment-queue
```

**Keep this terminal running!** This is your worker process.

### Step 5: Verify Setup

Open a **new terminal** and run:

```bash
# Verify Temporal Web UI is accessible
curl -s http://localhost:8080 | grep -q "Temporal" && echo "✅ Temporal Web UI is running" || echo "❌ Temporal Web UI is not accessible"

# Verify PostgreSQL is accessible
docker exec -it order-fulfillment-postgres pg_isready -U orderfulfillment && echo "✅ PostgreSQL is ready" || echo "❌ PostgreSQL is not accessible"

# Check all containers are running
docker-compose ps
```

**Expected Output:**
```
✅ Temporal Web UI is running
✅ PostgreSQL is ready

NAME                    STATUS    PORTS
order-fulfillment-postgres   Up      0.0.0.0:5432->5432/tcp
temporal-server              Up      0.0.0.0:7233->7233/tcp
temporal-web                 Up      0.0.0.0:8080->8080/tcp
```

---

## 🧪 Testing the Setup

### Test 1: Trigger a Test Workflow

In a **new terminal** (keep the worker running):

```bash
./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
```

**Expected Output:**
```
Started workflow with ID: ORDER-1707292800000-abc123
Workflow result: OrderResult(success=true, orderId=ORDER-1707292800000-abc123, ...)
```

### Test 2: View in Temporal Web UI

1. Open http://localhost:8080 in your browser
2. Click on "**default**" namespace
3. You should see your workflow execution
4. Click on it to view:
   - Event history
   - Activity executions
   - Timeline visualization

### Test 3: Check Database

```bash
# Connect to PostgreSQL
docker exec -it order-fulfillment-postgres psql -U orderfulfillment -d orderfulfillment

# Inside PostgreSQL, run:
\dt                                    # List all tables
SELECT * FROM inventory_items;         # View sample data
SELECT COUNT(*) FROM payment_records;  # Should show at least 1 record

# Exit PostgreSQL
\q
```

### Test 4: Run Multiple Workflows (Test Compensation)

```bash
# Run 10 workflows - some will fail and trigger compensation
for i in {1..10}; do
  ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.TestWorkflowStarter"
  sleep 2
done
```

In Temporal Web UI, you should see:
- ✅ Some workflows completed successfully (all green)
- ⚠️ Some workflows with retry attempts (yellow warnings)
- ❌ Some workflows that compensated (payment refunded)

---

## 🔧 Manual Setup (Step-by-Step)

If the automated script doesn't work, follow these manual steps:

### Step 1: Start Docker Containers

```bash
cd /Users/ut/workspace/temporal/order-fulfillment

# Start all containers
docker-compose up -d

# Or start services individually
docker-compose up -d postgres
docker-compose up -d temporal
docker-compose up -d temporal-web
```

### Step 2: Wait for Services to Start

```bash
# Wait for PostgreSQL (usually 5-10 seconds)
until docker-compose exec -T postgres pg_isready -U orderfulfillment > /dev/null 2>&1; do
    echo "Waiting for PostgreSQL..."
    sleep 2
done
echo "✅ PostgreSQL is ready"

# Wait for Temporal (can take 30-60 seconds on first run)
until docker-compose exec -T temporal tctl --address localhost:7233 cluster health > /dev/null 2>&1; do
    echo "Waiting for Temporal..."
    sleep 3
done
echo "✅ Temporal is ready"
```

### Step 3: Verify Containers

```bash
docker-compose ps

# Should show:
# order-fulfillment-postgres   Up   5432/tcp
# temporal-server              Up   7233/tcp
# temporal-web                 Up   8080/tcp
```

### Step 4: Build Application

```bash
# Using Maven wrapper (recommended)
./mvnw clean package

# Or with installed Maven
mvn clean package
```

### Step 5: Run Database Migrations

Migrations run automatically when you start the Spring Boot application.

To run manually:
```bash
./mvnw flyway:migrate
```

### Step 6: Start the Worker

```bash
./mvnw spring-boot:run
```

Or run the JAR directly:
```bash
java -jar target/order-fulfillment-1.0.0.jar
```

---

## 🔍 Troubleshooting Setup Issues

### Issue: Docker is not running

**Error:**
```
❌ Docker is not running. Please start Docker and try again.
```

**Solution:**
- **macOS**: Open Docker Desktop application
- **Linux**: `sudo systemctl start docker`

### Issue: Port already in use

**Error:**
```
Error starting userland proxy: listen tcp 0.0.0.0:8080: bind: address already in use
```

**Solution:**
```bash
# Find what's using the port
lsof -i :8080

# Kill the process
lsof -ti:8080 | xargs kill -9

# Or change the port in docker-compose.yml
# Edit ports section: "8081:8080" instead of "8080:8080"
```

### Issue: Temporal Server won't start

**Error:**
```
Temporal Server failed to start after 30 attempts
```

**Solution:**
```bash
# Check Temporal logs
docker-compose logs temporal

# Restart Temporal
docker-compose restart temporal

# Or do a clean restart
docker-compose down
docker-compose up -d
```

### Issue: Database connection failed

**Error:**
```
org.postgresql.util.PSQLException: Connection refused
```

**Solution:**
```bash
# Check PostgreSQL is running
docker ps | grep postgres

# Check PostgreSQL logs
docker-compose logs postgres

# Restart PostgreSQL
docker-compose restart postgres

# Verify connection
docker exec -it order-fulfillment-postgres psql -U orderfulfillment -d orderfulfillment -c "SELECT 1;"
```

### Issue: Worker not picking up tasks

**Symptoms:**
- Workflow starts but activities never execute
- Worker logs show no activity

**Solution:**
1. Check task queue name matches:
   ```bash
   # In application.yml, should be: order-fulfillment-queue
   grep task-queue src/main/resources/application.yml
   ```

2. Verify worker is connected:
   ```bash
   # Worker logs should show:
   # "Worker started successfully for task queue: order-fulfillment-queue"
   ```

3. Check Temporal Server connection:
   ```bash
   # Should see Temporal server at localhost:7233
   docker ps | grep temporal
   ```

### Issue: Build fails

**Error:**
```
[ERROR] Failed to execute goal
```

**Solution:**
```bash
# Clean Maven cache
./mvnw clean

# Update dependencies
./mvnw dependency:purge-local-repository

# Rebuild
./mvnw clean package -U

# If still failing, check Java version
java -version  # Should be 17 or higher
```

### Issue: Out of memory

**Error:**
```
java.lang.OutOfMemoryError: Java heap space
```

**Solution:**
```bash
# Increase Maven memory
export MAVEN_OPTS="-Xmx2048m"
./mvnw clean package

# Or increase Docker Desktop memory:
# Docker Desktop → Preferences → Resources → Memory (increase to 6GB)
```

---

## 🧹 Cleanup / Reset

If you want to start fresh:

```bash
# Stop all services
docker-compose down

# Remove all data (volumes)
docker-compose down -v

# Remove Docker images (optional)
docker-compose down --rmi all

# Clean Maven build artifacts
./mvnw clean

# Now start fresh
./start.sh
```

---

## 📚 Next Steps

After successful setup:

1. **Read the Demo Guide**: [POC_NOTES.md](POC_NOTES.md) - Complete demo script with talking points
2. **Understand the Architecture**: [ARCHITECTURE.md](ARCHITECTURE.md) - System design and components
3. **Quick Reference**: [QUICKSTART.md](QUICKSTART.md) - Quick commands and tips
4. **When Done**: [TEARDOWN.md](TEARDOWN.md) - Clean shutdown instructions

---

## 📞 Getting Help

If you're still having issues:

1. **Check Container Logs**:
   ```bash
   docker-compose logs temporal
   docker-compose logs postgres
   docker-compose logs temporal-web
   ```

2. **Verify System Resources**:
   ```bash
   docker stats
   ```

3. **Temporal Documentation**:
   - https://docs.temporal.io/dev-guide/java
   - https://docs.temporal.io/kb

4. **Check Application Logs**:
   - Worker logs in the terminal where you ran `./mvnw spring-boot:run`
   - Look for stack traces or error messages
