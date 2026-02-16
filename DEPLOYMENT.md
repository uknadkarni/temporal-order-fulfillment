# 🚀 Deployment Guide - Order Fulfillment System (PoC)

## ⚠️ About This Document

**This project is a Proof of Concept** for demonstrating Temporal.io capabilities. It's designed to run locally on your Mac.

The Kubernetes and AWS deployment sections below are included as **reference material** showing how a production version would be deployed, but are **NOT required** for the PoC demonstration.

## Table of Contents
- [Local Development (Primary PoC Method)](#local-development-poc)
- [Optional: Docker Deployment](#optional-docker-deployment)
- [Reference: Kubernetes Deployment](#reference-kubernetes-deployment)
- [Reference: AWS EKS Deployment](#reference-aws-eks-deployment)

---

## Local Development (PoC)

This is the **recommended approach** for demonstrating the PoC.

### Prerequisites
- ✅ macOS (tested on M3 Pro)
- ✅ Docker Desktop for Mac
- ✅ Java 17+
- ✅ Maven 3.8+ (or use `./mvnw`)

### Quick Start
```bash
# One command to rule them all
./start.sh
```

See [QUICKSTART.md](QUICKSTART.md) for detailed instructions.

---

## Optional: Docker Deployment

If you want to run the worker in a container instead of directly on your Mac:
./start.sh

# Or manually:
docker-compose up -d postgres temporal temporal-web
```

Wait for services to be healthy:
```bash
# Check PostgreSQL
docker-compose exec postgres pg_isready

# Check Temporal
docker-compose exec temporal tctl cluster health
```

### Step 2: Run the Worker
```bash
# Build the application
./mvnw clean package -DskipTests

# Run with dev profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Or run the JAR
java -jar target/order-fulfillment-1.0.0.jar --spring.profiles.active=dev
```

### Step 3: Verify Setup
```bash
# Check worker logs
tail -f logs/application.log

# Access Temporal Web UI
open http://localhost:8080

# Test database connection
docker-compose exec postgres psql -U postgres -d orderfulfillment -c "\dt"
```

## Docker Deployment

### Build Docker Image
```bash
# Build the image
docker build -t order-fulfillment-worker:latest .

# Test the image locally
docker run -p 8080:8080 -p 8081:8081 \
  -e DB_HOST=host.docker.internal \
  -e TEMPORAL_SERVER_HOST=host.docker.internal \
  order-fulfillment-worker:latest
```

### Push to Registry
```bash
# Docker Hub
docker tag order-fulfillment-worker:latest username/order-fulfillment-worker:v1.0.0
docker push username/order-fulfillment-worker:v1.0.0

# Amazon ECR
aws ecr get-login-password --region us-west-2 | docker login --username AWS --password-stdin <account-id>.dkr.ecr.us-west-2.amazonaws.com
docker tag order-fulfillment-worker:latest <account-id>.dkr.ecr.us-west-2.amazonaws.com/order-fulfillment-worker:v1.0.0
docker push <account-id>.dkr.ecr.us-west-2.amazonaws.com/order-fulfillment-worker:v1.0.0
```

### Run with Docker Compose
```bash
# Update docker-compose.yml with your image
docker-compose up --build order-fulfillment-worker
```

## Kubernetes Deployment

### Prerequisites
```bash
# Verify kubectl is configured
kubectl cluster-info

# Create namespace
kubectl create namespace order-fulfillment
```

### Step 1: Install PostgreSQL (if not using RDS)
```bash
# Using Helm
helm repo add bitnami https://charts.bitnami.com/bitnami
helm install postgres bitnami/postgresql \
  --namespace order-fulfillment \
  --set auth.database=orderfulfillment \
  --set auth.username=postgres \
  --set auth.password=your-secure-password

# Or use managed database (recommended for production)
```

### Step 2: Install Temporal Server
```bash
# Option 1: Temporal Cloud (recommended)
# Sign up at https://temporal.io/cloud
# Use provided connection details

# Option 2: Self-hosted with Helm
helm repo add temporalio https://helm.temporal.io
helm install temporal temporalio/temporal \
  --namespace temporal \
  --create-namespace \
  --values temporal-values.yaml
```

Sample `temporal-values.yaml`:
```yaml
server:
  replicaCount: 3
  
cassandra:
  enabled: false
  
postgresql:
  enabled: true
  auth:
    password: temporal-password
```

### Step 3: Configure Secrets
```bash
# Update k8s/secrets.yaml with your credentials
kubectl create secret generic order-fulfillment-secrets \
  --from-literal=DB_USERNAME=postgres \
  --from-literal=DB_PASSWORD=your-secure-password \
  --namespace order-fulfillment
```

### Step 4: Update ConfigMap
Edit `k8s/configmap.yaml`:
```yaml
data:
  DB_HOST: "postgres-service.order-fulfillment.svc.cluster.local"
  TEMPORAL_SERVER_HOST: "temporal-frontend.temporal.svc.cluster.local"
  TEMPORAL_NAMESPACE: "production"
```

Apply the ConfigMap:
```bash
kubectl apply -f k8s/configmap.yaml -n order-fulfillment
```

### Step 5: Deploy Application
```bash
# Update image in k8s/deployment.yaml
# Then apply all manifests
kubectl apply -f k8s/ -n order-fulfillment
```

### Step 6: Verify Deployment
```bash
# Check pods
kubectl get pods -n order-fulfillment

# Check logs
kubectl logs -f -l app=order-fulfillment-worker -n order-fulfillment

# Check service
kubectl get svc -n order-fulfillment

# Port-forward for testing
kubectl port-forward svc/order-fulfillment-service 8080:8080 -n order-fulfillment
```

## AWS EKS Deployment

### Prerequisites
```bash
# Install eksctl
brew install eksctl  # macOS
# or download from https://github.com/weaveworks/eksctl

# Configure AWS CLI
aws configure
```

### Step 1: Create EKS Cluster
```bash
# Create cluster (takes ~15 minutes)
eksctl create cluster \
  --name order-fulfillment-cluster \
  --region us-west-2 \
  --node-type t3.medium \
  --nodes 3 \
  --nodes-min 3 \
  --nodes-max 10 \
  --managed

# Configure kubectl
aws eks update-kubeconfig --name order-fulfillment-cluster --region us-west-2
```

### Step 2: Create RDS PostgreSQL
```bash
# Via AWS Console or CLI
aws rds create-db-instance \
  --db-instance-identifier order-fulfillment-db \
  --db-instance-class db.t3.medium \
  --engine postgres \
  --engine-version 15.4 \
  --master-username postgres \
  --master-user-password YourSecurePassword123! \
  --allocated-storage 20 \
  --vpc-security-group-ids sg-xxxxx \
  --db-subnet-group-name your-subnet-group \
  --backup-retention-period 7 \
  --multi-az \
  --publicly-accessible false
```

Get RDS endpoint:
```bash
aws rds describe-db-instances \
  --db-instance-identifier order-fulfillment-db \
  --query 'DBInstances[0].Endpoint.Address' \
  --output text
```

### Step 3: Create ECR Repository
```bash
# Create repository
aws ecr create-repository \
  --repository-name order-fulfillment-worker \
  --region us-west-2

# Build and push image
docker build -t order-fulfillment-worker:v1.0.0 .

aws ecr get-login-password --region us-west-2 | \
  docker login --username AWS --password-stdin <account-id>.dkr.ecr.us-west-2.amazonaws.com

docker tag order-fulfillment-worker:v1.0.0 \
  <account-id>.dkr.ecr.us-west-2.amazonaws.com/order-fulfillment-worker:v1.0.0

docker push <account-id>.dkr.ecr.us-west-2.amazonaws.com/order-fulfillment-worker:v1.0.0
```

### Step 4: Install ALB Ingress Controller (Optional)
```bash
# Install AWS Load Balancer Controller
eksctl create iamserviceaccount \
  --cluster=order-fulfillment-cluster \
  --namespace=kube-system \
  --name=aws-load-balancer-controller \
  --attach-policy-arn=arn:aws:iam::aws:policy/AWSLoadBalancerControllerIAMPolicy \
  --approve

helm repo add eks https://aws.github.io/eks-charts
helm install aws-load-balancer-controller eks/aws-load-balancer-controller \
  -n kube-system \
  --set clusterName=order-fulfillment-cluster \
  --set serviceAccount.create=false \
  --set serviceAccount.name=aws-load-balancer-controller
```

### Step 5: Deploy Application to EKS
```bash
# Update k8s/deployment.yaml with ECR image URL
# Update k8s/configmap.yaml with RDS endpoint

# Create secrets
kubectl create secret generic order-fulfillment-secrets \
  --from-literal=DB_USERNAME=postgres \
  --from-literal=DB_PASSWORD=YourSecurePassword123! \
  --namespace default

# Apply manifests
kubectl apply -f k8s/

# Verify
kubectl get pods -w
```

### Step 6: Configure Auto-scaling
```bash
# Metrics Server (if not already installed)
kubectl apply -f https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml

# HPA is already configured in k8s/hpa.yaml
kubectl get hpa
```

### Step 7: Setup Monitoring (Optional)
```bash
# Install Prometheus
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm install prometheus prometheus-community/kube-prometheus-stack \
  --namespace monitoring \
  --create-namespace

# Access Grafana
kubectl port-forward -n monitoring svc/prometheus-grafana 3000:80
# Default credentials: admin/prom-operator
```

## Production Checklist

### Security
- [ ] Secrets stored in Kubernetes Secrets or AWS Secrets Manager
- [ ] TLS enabled for all database connections
- [ ] Network policies configured
- [ ] RBAC configured with least privilege
- [ ] Pod security policies enabled
- [ ] Container images scanned for vulnerabilities

### High Availability
- [ ] Multiple worker replicas (3+)
- [ ] Database in Multi-AZ mode
- [ ] Temporal server in HA configuration
- [ ] Pod anti-affinity rules configured
- [ ] Resource requests and limits set

### Monitoring & Observability
- [ ] Prometheus metrics enabled
- [ ] Grafana dashboards configured
- [ ] Log aggregation (CloudWatch, ELK)
- [ ] Alerts configured (PagerDuty, Slack)
- [ ] Temporal Web UI accessible

### Disaster Recovery
- [ ] Database backups enabled (daily)
- [ ] Backup retention policy defined (30 days)
- [ ] Restore procedure documented and tested
- [ ] RTO/RPO defined and validated

### Performance
- [ ] Load testing completed
- [ ] Database connection pool tuned
- [ ] Worker concurrency optimized
- [ ] Auto-scaling thresholds validated

### Operations
- [ ] CI/CD pipeline configured
- [ ] Deployment runbook created
- [ ] Rollback procedure documented
- [ ] On-call rotation established

## Troubleshooting

### Worker Not Starting
```bash
# Check logs
kubectl logs -f <pod-name>

# Common issues:
# 1. Cannot connect to Temporal
kubectl exec -it <pod-name> -- nc -zv temporal-frontend 7233

# 2. Database connection failed
kubectl exec -it <pod-name> -- nc -zv postgres-service 5432

# 3. Out of memory
kubectl describe pod <pod-name> | grep -A 5 "Limits:"
```

### Workflows Not Executing
```bash
# Check worker registration
# In Temporal Web UI, verify workers are registered

# Check task queue
kubectl logs <pod-name> | grep "order-fulfillment-queue"

# Check namespace
kubectl get configmap order-fulfillment-config -o yaml | grep NAMESPACE
```

### Database Issues
```bash
# Check connection pool
kubectl logs <pod-name> | grep "HikariPool"

# Check for deadlocks
kubectl exec postgres-pod -- psql -U postgres -d orderfulfillment \
  -c "SELECT * FROM pg_stat_activity WHERE state = 'active';"

# Check table locks
kubectl exec postgres-pod -- psql -U postgres -d orderfulfillment \
  -c "SELECT * FROM pg_locks WHERE NOT granted;"
```

### Performance Issues
```bash
# Check CPU/Memory usage
kubectl top pods

# Check HPA status
kubectl get hpa

# Check database slow queries
kubectl exec postgres-pod -- psql -U postgres -d orderfulfillment \
  -c "SELECT query, calls, total_time FROM pg_stat_statements ORDER BY total_time DESC LIMIT 10;"
```

### Rolling Updates
```bash
# Update image
kubectl set image deployment/order-fulfillment-worker \
  worker=<account-id>.dkr.ecr.us-west-2.amazonaws.com/order-fulfillment-worker:v1.1.0

# Watch rollout
kubectl rollout status deployment/order-fulfillment-worker

# Rollback if needed
kubectl rollout undo deployment/order-fulfillment-worker
```

## Maintenance Tasks

### Database Migrations
```bash
# Flyway migrations run automatically on startup
# To run manually:
kubectl exec -it <pod-name> -- java -jar app.jar db migrate
```

### Scale Workers
```bash
# Manual scaling
kubectl scale deployment order-fulfillment-worker --replicas=5

# Or update HPA limits in k8s/hpa.yaml
```

### Backup Database
```bash
# RDS automated backups
aws rds create-db-snapshot \
  --db-instance-identifier order-fulfillment-db \
  --db-snapshot-identifier order-fulfillment-backup-$(date +%Y%m%d)

# Manual PostgreSQL backup
kubectl exec postgres-pod -- pg_dump -U postgres orderfulfillment > backup.sql
```

## Support

For issues or questions:
- Check [Troubleshooting](#troubleshooting) section
- Review Temporal docs: https://docs.temporal.io
- Create an issue in the repository

---

**Last Updated**: February 2026
