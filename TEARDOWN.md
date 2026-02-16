# Teardown Guide - Order Fulfillment System

Instructions for properly shutting down the Order Fulfillment System and cleaning up resources.

## Quick Teardown (Automated)

### Option 1: Stop Services (Keep Data)

```bash
cd /Users/ut/workspace/temporal/temporal-order-fulfillment
./teardown.sh
```

This will:
1. Stop Docker containers (Temporal, PostgreSQL)
2. Keep data volumes for later use
3. Display cleanup status

### Option 2: Complete Cleanup (Remove All Data)

```bash
./teardown.sh --clean
```

This will:
1. Stop all Docker containers
2. Remove all volumes and data
3. Clean up Docker networks
4. Provide a fresh start for next run

---

## Manual Teardown Steps

### Step 1: Stop the Worker

In the terminal where the worker is running:

```bash
# Press Ctrl+C
^C

# Wait for graceful shutdown message:
# "Shutting down worker..."
# "Worker stopped successfully"
```

**Why graceful shutdown matters**: 
- Completes currently executing activities
- Releases database connections properly
- Cleans up Temporal connections
- Ensures workflow state is persisted

### Step 2: Stop Docker Containers

```bash
# Stop all containers (keeps data)
docker-compose down

# Expected output:
# Stopping temporal-web ... done
# Stopping temporal-server ... done
# Stopping postgres ... done
# Removing temporal-web ... done
# Removing temporal-server ... done
# Removing postgres ... done
```

**What this does**:
- Stops all running containers
- Removes container instances
- **Preserves** data volumes (database, Temporal history)
- **Preserves** Docker networks

### Step 3: Clean Up Volumes (Optional)

To remove all data:

```bash
# Remove volumes (deletes all data!)
docker-compose down -v

# Or manually remove specific volumes
docker volume rm temporal-order-fulfillment_postgres-data
docker volume rm temporal-order-fulfillment_temporal-data
```

**Warning**: This permanently deletes:
- PostgreSQL database (inventory, payments, shipments)
- Temporal workflow history
- All execution logs

---

## Partial Teardown Scenarios

### Scenario 1: Restart Only the Worker

```bash
# Stop worker: Ctrl+C
# Leave Docker containers running

# Rebuild and restart worker
./mvnw clean package && ./mvnw spring-boot:run
```

**Use case**: Code changes to workflow or activity implementations

### Scenario 2: Restart Only Database

```bash
# Stop worker: Ctrl+C

# Restart PostgreSQL
docker-compose restart postgres

# Restart worker
./mvnw spring-boot:run
```

**Use case**: Database connection issues or configuration changes

### Scenario 3: Restart Temporal Server

```bash
# Stop worker: Ctrl+C

# Restart Temporal services
docker-compose restart temporal temporal-web

# Wait 30 seconds for Temporal to initialize

# Restart worker
./mvnw spring-boot:run
```

**Use case**: Temporal server issues or to reset task queues

---

## Kubernetes Teardown

### Remove Application

```bash
# Delete all resources
kubectl delete -f k8s/ -n order-fulfillment

# Or delete specific resources
kubectl delete deployment order-fulfillment-worker -n order-fulfillment
kubectl delete service order-fulfillment-service -n order-fulfillment
kubectl delete hpa order-fulfillment-hpa -n order-fulfillment
```

### Remove Database (If using in-cluster PostgreSQL)

```bash
# Helm-managed PostgreSQL
helm uninstall postgres -n order-fulfillment

# Or delete PVC
kubectl delete pvc data-postgres-0 -n order-fulfillment
```

### Remove Namespace

```bash
# Delete entire namespace (removes all resources)
kubectl delete namespace order-fulfillment
```

**Warning**: This removes all resources in the namespace including:
- Deployments
- Services
- ConfigMaps
- Secrets
- PersistentVolumeClaims

---

## AWS EKS Teardown

### Step 1: Delete Application

```bash
kubectl delete -f k8s/ -n order-fulfillment
```

### Step 2: Delete RDS Instance

```bash
# Create final snapshot (recommended)
aws rds create-db-snapshot \
  --db-instance-identifier order-fulfillment-db \
  --db-snapshot-identifier order-fulfillment-final-snapshot

# Delete RDS instance
aws rds delete-db-instance \
  --db-instance-identifier order-fulfillment-db \
  --skip-final-snapshot  # Or omit to create automatic snapshot
```

### Step 3: Delete ECR Repository

```bash
# Delete repository and all images
aws ecr delete-repository \
  --repository-name order-fulfillment-worker \
  --force \
  --region us-west-2
```

### Step 4: Delete EKS Cluster

```bash
# This will delete the cluster and all node groups
eksctl delete cluster \
  --name order-fulfillment-cluster \
  --region us-west-2
```

**Note**: This takes ~10 minutes and will:
- Delete all worker nodes
- Delete the EKS control plane
- Remove associated VPC resources
- Clean up load balancers
- Remove security groups

---

## Verification Steps

After teardown, verify cleanup:

### Local Docker

```bash
# Check containers
docker ps -a | grep order-fulfillment
# Should return nothing

# Check volumes
docker volume ls | grep order-fulfillment
# Should return nothing (if volumes were removed)

# Check networks
docker network ls | grep order-fulfillment
# Should return nothing
```

### Kubernetes

```bash
# Check pods
kubectl get pods -n order-fulfillment
# Should return: No resources found

# Check PVCs
kubectl get pvc -n order-fulfillment
# Should return: No resources found

# Check secrets
kubectl get secrets -n order-fulfillment
# Should return: No resources found (or only default)
```

### AWS Resources

```bash
# Check RDS instances
aws rds describe-db-instances \
  --query 'DBInstances[?DBInstanceIdentifier==`order-fulfillment-db`]'
# Should return: []

# Check ECR repositories
aws ecr describe-repositories \
  --query 'repositories[?repositoryName==`order-fulfillment-worker`]'
# Should return: []

# Check EKS clusters
eksctl get cluster --name order-fulfillment-cluster
# Should return: No cluster found
```

---

## Troubleshooting Teardown Issues

### Docker Containers Won't Stop

```bash
# Force stop containers
docker-compose kill

# Force remove containers
docker-compose rm -f

# If still stuck, restart Docker Desktop
```

### Volumes Won't Delete

```bash
# Check if volumes are in use
docker ps -a --filter volume=temporal-order-fulfillment_postgres-data

# Stop any containers using the volume
docker stop $(docker ps -aq --filter volume=temporal-order-fulfillment_postgres-data)

# Remove volume
docker volume rm temporal-order-fulfillment_postgres-data
```

### Kubernetes Resources Stuck in Terminating

```bash
# Force delete pod
kubectl delete pod <pod-name> --grace-period=0 --force -n order-fulfillment

# Remove finalizers from PVC
kubectl patch pvc <pvc-name> -p '{"metadata":{"finalizers":null}}' -n order-fulfillment

# Delete namespace stuck in terminating
kubectl get namespace order-fulfillment -o json | \
  jq '.spec.finalizers = []' | \
  kubectl replace --raw "/api/v1/namespaces/order-fulfillment/finalize" -f -
```

### RDS Instance Won't Delete

```bash
# Disable deletion protection
aws rds modify-db-instance \
  --db-instance-identifier order-fulfillment-db \
  --no-deletion-protection

# Then delete
aws rds delete-db-instance \
  --db-instance-identifier order-fulfillment-db \
  --skip-final-snapshot
```

### EKS Cluster Won't Delete

```bash
# Check for resources blocking deletion
kubectl get all --all-namespaces

# Delete all LoadBalancer services (can block VPC deletion)
kubectl delete svc --all --all-namespaces --selector type=LoadBalancer

# Force delete cluster
eksctl delete cluster --name order-fulfillment-cluster --force
```

---

## Emergency Shutdown

If you need to quickly stop everything:

```bash
# Stop worker
pkill -f "order-fulfillment"

# Stop all Docker containers
docker stop $(docker ps -aq)

# Or restart Docker Desktop
```

---

## Data Backup Before Teardown

If you want to preserve data before cleanup:

### Backup Database

```bash
# Local PostgreSQL
docker-compose exec postgres pg_dump -U admin orderfulfillment > backup-$(date +%Y%m%d).sql

# Or with docker exec
docker exec order-fulfillment-postgres pg_dump -U admin orderfulfillment > backup-$(date +%Y%m%d).sql
```

### Backup Temporal Workflow History

Temporal workflow history is stored in Temporal's database. To preserve it:

```bash
# Export workflow execution data from Temporal UI
# Or use Temporal CLI to export specific workflows
tctl workflow describe --workflow_id ORDER-123 --show_detail > workflow-backup.json
```

### Backup Application Logs

```bash
# Copy logs before shutdown
cp logs/application.log logs/application-backup-$(date +%Y%m%d).log
```

---

## Starting Fresh

After a complete teardown, to start fresh:

```bash
# Remove any cached Maven dependencies (optional)
rm -rf ~/.m2/repository/com/example/order-fulfillment

# Remove target directory
rm -rf target/

# Start from scratch
./start.sh
./mvnw clean package && ./mvnw spring-boot:run
```

---

## Support

For teardown issues:
- Check [Troubleshooting](#troubleshooting-teardown-issues) section
- Review Docker logs: `docker-compose logs`
- Check Kubernetes events: `kubectl get events -n order-fulfillment`

---

**Last Updated**: February 2026
