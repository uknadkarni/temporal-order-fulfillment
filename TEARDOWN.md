# Teardown Guide - Order Fulfillment System PoC

Instructions for properly shutting down the Order Fulfillment System and cleaning up resources.

## 🛑 Quick Teardown (Automated)

### Option 1: Use the Teardown Script

```bash
cd /Users/ut/workspace/temporal/order-fulfillment
./teardown.sh
```

This will:
1. Stop the worker gracefully
2. Stop all Docker containers
3. Optionally remove volumes (data)
4. Show cleanup status

---

## 📝 Manual Teardown Steps

### Step 1: Stop the Worker

In the terminal where the worker is running:

```bash
# Press Ctrl+C
^C

# Wait for graceful shutdown message:
# "Shutting down worker..."
# "Worker stopped successfully"
```

**Why this matters**: Graceful shutdown allows the worker to:
- Complete currently executing activities
- Release database connections
- Clean up Temporal connections

### Step 2: Stop Docker Containers

```bash
# Stop all containers (keeps data)
docker-compose down

# Expected output:
# Stopping temporal-web ... done
# Stopping temporal-server ... done
# Stopping order-fulfillment-postgres ... done
# Removing temporal-web ... done
# Removing temporal-server ... done
# Removing order-fulfillment-postgres ... done
# Removing network order-fulfillment_order-fulfillment-network ... done
```

### Step 3: Verify All Containers Stopped

```bash
# Check no containers are running
docker-compose ps

# Should show:
# NAME   COMMAND   SERVICE   STATUS   PORTS
# (empty)
```

---

## 🗑️ Complete Cleanup (Remove All Data)

### Remove Docker Volumes (Database Data)

⚠️ **Warning**: This will delete all data including:
- Workflow history
- Database records (inventory, payments, shipments)
- Temporal execution history

```bash
# Stop containers and remove volumes
docker-compose down -v

# Verify volumes are removed
docker volume ls | grep order-fulfillment
# Should return nothing
```

### Remove Docker Images (Optional)

This frees up disk space by removing downloaded images:

```bash
# Remove all images for this project
docker-compose down --rmi all

# Or manually remove specific images
docker images | grep temporal
docker images | grep postgres

docker rmi temporalio/auto-setup:latest
docker rmi temporalio/ui:latest
docker rmi postgres:15-alpine
```

### Clean Maven Build Artifacts

```bash
# Remove compiled classes and JARs
./mvnw clean

# Remove all downloaded dependencies (optional)
rm -rf ~/.m2/repository/io/temporal
```

---

## 🔄 Partial Teardown Scenarios

### Scenario 1: Restart Just the Worker

```bash
# Stop worker: Ctrl+C in worker terminal

# Restart worker
./mvnw spring-boot:run
```

**Use when**: You made code changes and want to test them.

### Scenario 2: Restart All Services (Keep Data)

```bash
# Stop containers but keep data
docker-compose down

# Start containers with existing data
docker-compose up -d

# Wait for services to be ready
sleep 10

# Restart worker
./mvnw spring-boot:run
```

**Use when**: 
- System is behaving oddly
- Need to free up memory
- Updating Docker Desktop

### Scenario 3: Reset Database Only

```bash
# Stop everything
docker-compose down

# Remove only the PostgreSQL volume
docker volume rm order-fulfillment_postgres_data

# Restart everything (database will be recreated)
./start.sh
./mvnw spring-boot:run
```

**Use when**: You want fresh database data but keep Temporal history.

### Scenario 4: Reset Temporal Only

```bash
# Stop containers
docker-compose down

# Remove Temporal data (SQLite)
docker volume ls | grep temporal

# Restart
docker-compose up -d

# Restart worker
./mvnw spring-boot:run
```

**Use when**: You want to clear workflow history but keep database data.

---

## 🧹 Deep Clean (Complete System Reset)

To completely remove everything and start fresh:

```bash
# 1. Stop worker (Ctrl+C)

# 2. Stop and remove containers, volumes, networks
docker-compose down -v --remove-orphans

# 3. Remove Docker images
docker-compose down --rmi all

# 4. Clean Maven cache
./mvnw clean
rm -rf target/

# 5. Verify nothing is running
docker ps -a | grep -E "temporal|postgres|order"
# Should return nothing

# 6. Verify no volumes exist
docker volume ls | grep -E "temporal|order-fulfillment"
# Should return nothing

# 7. Fresh start
./start.sh
```

---

## ✅ Verification After Teardown

### Verify Ports Are Released

```bash
# Check if ports are still in use
lsof -i :5432  # PostgreSQL
lsof -i :7233  # Temporal
lsof -i :8080  # Temporal Web UI
lsof -i :8081  # Worker

# All should return empty (no output)
```

### Verify Docker Resources

```bash
# Check containers
docker ps -a
# Should not show: order-fulfillment-postgres, temporal-server, temporal-web

# Check volumes
docker volume ls
# Should not show: order-fulfillment_postgres_data

# Check networks
docker network ls
# Should not show: order-fulfillment_order-fulfillment-network

# Check disk space freed
docker system df
```

### Verify File System

```bash
# Check build artifacts are removed (if you ran clean)
ls -la target/
# Should return: "No such file or directory" or empty directory

# Check no leftover processes
ps aux | grep -E "temporal|spring-boot"
# Should only show the grep process itself
```

---

## 🚨 Emergency Shutdown

If normal shutdown doesn't work:

### Force Stop All Containers

```bash
# Force stop all containers
docker stop $(docker ps -a -q --filter name=temporal) 2>/dev/null
docker stop $(docker ps -a -q --filter name=postgres) 2>/dev/null

# Force remove all containers
docker rm -f $(docker ps -a -q --filter name=temporal) 2>/dev/null
docker rm -f $(docker ps -a -q --filter name=postgres) 2>/dev/null
```

### Force Kill Worker Process

```bash
# Find the worker process
ps aux | grep spring-boot

# Kill by PID
kill -9 <PID>

# Or kill all Java processes (careful!)
# pkill -9 java
```

### Force Free Up Ports

```bash
# Find and kill processes using required ports
lsof -ti:5432 | xargs kill -9
lsof -ti:7233 | xargs kill -9
lsof -ti:8080 | xargs kill -9
lsof -ti:8081 | xargs kill -9
```

### Nuclear Option (Complete Docker Reset)

⚠️ **WARNING**: This will remove ALL Docker containers and volumes on your system, not just this project!

```bash
# Stop all containers
docker stop $(docker ps -a -q)

# Remove all containers
docker rm $(docker ps -a -q)

# Remove all volumes
docker volume prune -f

# Remove all networks
docker network prune -f

# Remove all images (optional)
docker rmi $(docker images -q)

# Restart Docker Desktop
# macOS: Click Docker icon → Restart
```

---

## 📊 Check Resource Usage

Before teardown, you can check what resources are being used:

```bash
# Check container resource usage
docker stats --no-stream

# Check disk usage by Docker
docker system df

# Check detailed disk usage
docker system df -v
```

---

## 🔄 Restart After Teardown

To start the system again after teardown:

```bash
# Method 1: Quick start
./start.sh

# Wait for services to be ready, then:
./mvnw clean package
./mvnw spring-boot:run

# Method 2: Manual (see SETUP.md)
```

---

## 🎯 Teardown Checklist

Use this checklist to ensure clean teardown:

- [ ] Worker stopped gracefully (Ctrl+C, saw shutdown message)
- [ ] Docker containers stopped (`docker-compose down`)
- [ ] Volumes removed if desired (`docker-compose down -v`)
- [ ] Ports are free (`lsof -i :5432`, `:7233`, `:8080`, `:8081`)
- [ ] No Docker containers running (`docker ps`)
- [ ] No leftover volumes (`docker volume ls`)
- [ ] Build artifacts cleaned (`./mvnw clean`)
- [ ] No Java processes running (`ps aux | grep java`)

---

## 📚 Related Documentation

- **[SETUP.md](SETUP.md)** - How to set up the system
- **[QUICKSTART.md](QUICKSTART.md)** - Quick start guide
- **[README.md](README.md)** - Project overview

---

## 💡 Best Practices

### Daily Development Workflow

**Starting your day:**
```bash
./start.sh
./mvnw spring-boot:run
```

**Ending your day:**
```bash
# Ctrl+C to stop worker
docker-compose down  # Keep data for tomorrow
```

### Demo Preparation

**Before interview:**
```bash
# Ensure clean state
./teardown.sh --clean
./start.sh
./mvnw clean package
```

### After Interview

**Clean everything:**
```bash
./teardown.sh --clean
docker system prune -a -f  # Remove all unused Docker resources
```

---

## 🆘 Troubleshooting Teardown Issues

### Issue: Containers won't stop

```bash
# Force stop
docker-compose kill

# Then remove
docker-compose rm -f
```

### Issue: Volume won't delete

```bash
# Force remove volume
docker volume rm -f order-fulfillment_postgres_data

# If still fails, check what's using it
docker volume inspect order-fulfillment_postgres_data
```

### Issue: Port still in use after shutdown

```bash
# Find the process
lsof -i :8080

# Kill it
lsof -ti:8080 | xargs kill -9

# Wait a moment for OS to release the port
sleep 2

# Verify
lsof -i :8080  # Should return nothing
```

---

**Clean shutdown complete! 🎉**
