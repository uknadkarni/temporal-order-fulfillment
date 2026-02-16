# Quick Reference Card

## 🚀 Setup (First Time)

```bash
# 1️⃣ Make scripts executable (one-time only)
chmod +x start.sh teardown.sh

# 2️⃣ Start infrastructure
./start.sh

# 3️⃣ Build and run worker
./mvnw clean package && ./mvnw spring-boot:run
```

**Wait for**: `Worker started successfully for task queue: order-fulfillment-queue`

---

## 🧪 Test the System

```bash
# Open a NEW terminal and run:
./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
```

**Then open**: http://localhost:8080

---

## 🛑 Teardown

### Option 1: Keep Data (Daily Use)
```bash
# Press Ctrl+C to stop worker
# Then:
./teardown.sh
```

### Option 2: Clean Everything
```bash
# Press Ctrl+C to stop worker
# Then:
./teardown.sh --clean
```

---

## 🔧 Common Commands

### Restart Worker Only
```bash
# In worker terminal: Ctrl+C
./mvnw spring-boot:run
```

### View Logs
```bash
# Temporal Server
docker-compose logs -f temporal

# PostgreSQL
docker-compose logs -f postgres

# All services
docker-compose logs -f
```

### Check Status
```bash
# Container status
docker-compose ps

# Worker status (in worker terminal)
# Look for: "Worker started successfully"
```

### Database Access
```bash
# Connect to PostgreSQL
docker exec -it order-fulfillment-postgres psql -U orderfulfillment -d orderfulfillment

# Inside PostgreSQL:
\dt                                    # List tables
SELECT * FROM inventory_items;         # View inventory
SELECT * FROM payment_records;         # View payments
SELECT * FROM shipment_records;        # View shipments
\q                                     # Quit
```

### Port Check
```bash
# Check if ports are free
lsof -i :5432  # PostgreSQL
lsof -i :7233  # Temporal
lsof -i :8080  # Temporal Web UI
```

---

## 📍 Important URLs

| Service | URL | Purpose |
|---------|-----|---------|
| Temporal Web UI | http://localhost:8080 | View workflows and history |
| Worker Actuator | http://localhost:8081/actuator | Health checks and metrics |
| PostgreSQL | localhost:5432 | Database (orderfulfillment/orderfulfillment) |

---

## 🆘 Emergency Commands

### Force Stop Everything
```bash
docker-compose kill
docker-compose rm -f
```

### Free Up Ports
```bash
lsof -ti:8080 | xargs kill -9
lsof -ti:7233 | xargs kill -9
lsof -ti:5432 | xargs kill -9
```

### Complete Reset
```bash
docker-compose down -v
docker system prune -f
./start.sh
```

---

## 🎯 Testing Workflows

**To test the system:**

1. **Start fresh**:
   ```bash
   ./teardown.sh --clean
   ./start.sh
   ./mvnw clean package && ./mvnw spring-boot:run
   ```

2. **Run a workflow**:
   ```bash
   # In new terminal:
   ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
   ```

3. **View in Temporal UI**:
   - Open http://localhost:8080
   - Click workflow → Event History
   - View activity execution and compensation logic

4. **Run multiple workflows** (test failure scenarios):
   ```bash
   for i in {1..10}; do
     ./mvnw exec:java -Dexec.mainClass="com.example.orderfulfillment.starter.StandaloneWorkflowStarter"
     sleep 2
   done
   ```

5. **Cleanup**:
   ```bash
   # Ctrl+C to stop worker
   ./teardown.sh --clean
   ```

---

## 📚 Full Documentation

- **Setup**: [SETUP.md](SETUP.md) - Complete setup guide
- **Teardown**: [TEARDOWN.md](TEARDOWN.md) - Shutdown procedures  
- **Quick Start**: [QUICKSTART.md](QUICKSTART.md) - Quick reference guide
- **Architecture**: [ARCHITECTURE.md](ARCHITECTURE.md) - System design
- **Deployment**: [DEPLOYMENT.md](DEPLOYMENT.md) - Deployment options

---

**Keep this handy during development! 📋**
