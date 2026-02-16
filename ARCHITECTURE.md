# Order Fulfillment System - Architecture Documentation

## 🎯 PoC Architecture Overview

**This is a Proof of Concept** designed to demonstrate Temporal.io's workflow orchestration capabilities. All components run locally on your machine via Docker.

### Local Development Architecture

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    Your Local Machine (macOS M3 Pro)                     │
│                                                                          │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │              Docker Containers (via docker-compose)              │  │
│  │                                                                  │  │
│  │  ┌────────────────────────────────────────────────────────────┐ │  │
│  │  │         Temporal Server (All-in-One Container)             │ │  │
│  │  │  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐  │ │  │
│  │  │  │Frontend  │  │ History  │  │ Matching │  │   Web UI │  │ │  │
│  │  │  │  :7233   │  │  Service │  │  Service │  │  :8080   │  │ │  │
│  │  │  └──────────┘  └──────────┘  └──────────┘  └──────────┘  │ │  │
│  │  └────────────────────────────────────────────────────────────┘ │  │
│  │                                                                  │  │
│  │  ┌────────────────────────────────────────────────────────────┐ │  │
│  │  │      PostgreSQL Container :5432                            │ │  │
│  │  │  - Order Fulfillment DB (inventory, payments, shipments)   │ │  │
│  │  └────────────────────────────────────────────────────────────┘ │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                          │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │      Order Fulfillment Worker (Spring Boot on Host/Docker)      │  │
│  │                                                                  │  │
│  │  ┌────────────────┐           ┌────────────────────────────┐   │  │
│  │  │  Workflow      │           │  Activities                │   │  │
│  │  │  Execution     │─────────▶ │  - Payment (STUB)          │   │  │
│  │  │  Engine        │           │  - Inventory (Real DB)     │   │  │
│  │  │                │           │  - Shipping (STUB)         │   │  │
│  │  │                │           │  - Notification (STUB)     │   │  │
│  │  └────────────────┘           └────────────────────────────┘   │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                          │
│  📊 Access Points:                                                       │
│  • Temporal Web UI: http://localhost:8080                               │
│  • Worker Metrics: http://localhost:8081/actuator                       │
│  • PostgreSQL: localhost:5432                                           │
└──────────────────────────────────────────────────────────────────────────┘

External Services (STUBBED for PoC):
  ✅ Payment Gateway → Simulated (95% success rate)
  ✅ 3PL Shipping → Simulated (98% success rate)
  ✅ Email/SMS → Simulated (logs only)
```

## Workflow Execution Flow

### Happy Path
```
Start Order → Process Payment → Check Inventory → Create Shipment → Notify Customer → Complete
     │              │                  │                 │                │
     │              ✓                  ✓                 ✓                ✓
     │         Payment OK        Stock Available    Shipment Created  Email Sent
     │
     └─ Durable state persisted at each step
```

### Failure Scenarios & Compensation

#### Scenario 1: Insufficient Stock
```
Start → Payment ✓ → Inventory ✗
                        │
                   Compensate:
                   └─ Refund Payment
                   └─ Notify Customer
```

#### Scenario 2: Shipping Failure
```
Start → Payment ✓ → Inventory ✓ → Shipping ✗
                                      │
                                 Compensate:
                                 ├─ Release Inventory
                                 ├─ Refund Payment
                                 └─ Notify Customer
```

## Database Schema Design

### Entity Relationship
```
┌──────────────────┐
│ inventory_items  │
├──────────────────┤
│ PK id            │
│    sku (unique)  │◄────┐
│    product_name  │     │
│    quantity      │     │
│    reserved_qty  │     │
└──────────────────┘     │
                         │
                    ┌────┴──────────────────┐
                    │inventory_reservations │
                    ├───────────────────────┤
                    │ PK id                 │
                    │    reservation_id     │
                    │    order_id           │
                    │    status             │
                    │    reserved_items     │ (JSONB)
                    └───────────────────────┘

┌──────────────────┐
│ payment_records  │
├──────────────────┤
│ PK id            │
│    payment_id    │
│    order_id      │
│    amount        │
│    status        │
│    refund_id     │
└──────────────────┘

┌──────────────────┐
│ shipment_records │
├──────────────────┤
│ PK id            │
│    tracking_num  │
│    order_id      │
│    carrier       │
│    status        │
└──────────────────┘
```

## Deployment Architecture

### Kubernetes Resources
```
┌─────────────────────────────────────────┐
│              Ingress                     │
│  (Optional: API Gateway/ALB)            │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│          Service (ClusterIP)            │
│  order-fulfillment-service:8080         │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│         Deployment (3 replicas)         │
│  ┌──────────┐ ┌──────────┐ ┌─────────┐ │
│  │  Pod 1   │ │  Pod 2   │ │  Pod 3  │ │
│  └──────────┘ └──────────┘ └─────────┘ │
└─────────────────────────────────────────┘
         │              │             │
         └──────────────┴─────────────┘
                        │
         ┌──────────────▼──────────────┐
         │   HorizontalPodAutoscaler   │
         │   Min: 3, Max: 10           │
         │   CPU: 70%, Memory: 80%     │
         └─────────────────────────────┘
```

## Resiliency Patterns

### 1. Retry Strategy
- **Transient Failures**: Exponential backoff with jitter
- **Circuit Breaker**: Fail fast after N failures
- **Timeout**: Per-activity timeout configuration

### 2. Idempotency
- Database-backed idempotency keys
- Duplicate detection at activity level
- Safe retry without side effects

### 3. Saga Pattern
- Forward recovery for transient failures
- Backward recovery (compensation) for permanent failures
- Explicit compensation activities

### 4. Health Checks
```yaml
Liveness:  /actuator/health/liveness  → Pod restart
Readiness: /actuator/health/readiness → Traffic routing
Startup:   /actuator/health/liveness  → Initialization
```

## Performance Optimization

### Worker Configuration
```yaml
Max Concurrent Workflows: 50
Max Concurrent Activities: 100
Max Activities/Second: 200
Worker Pollers: Auto (based on CPU)
```

### Database Optimization
```sql
-- Pessimistic locking for inventory
SELECT * FROM inventory_items 
WHERE sku = ? 
FOR UPDATE

-- Indexes on frequently queried columns
CREATE INDEX idx_order_id ON payment_records(order_id);
CREATE INDEX idx_sku ON inventory_items(sku);
```

### Connection Pooling
```yaml
HikariCP:
  Maximum Pool Size: 20
  Minimum Idle: 10
  Connection Timeout: 30s
```

## Monitoring & Alerting

### Key Metrics
- Workflow execution time
- Activity retry count
- Activity failure rate
- Database connection pool usage
- JVM heap/GC metrics

### Dashboards
- Temporal Web UI: Workflow execution history
- Prometheus + Grafana: System metrics
- CloudWatch: EKS cluster metrics

## Security Considerations

### Pod Security
- Non-root user (UID 1000)
- Read-only root filesystem
- Dropped capabilities
- Network policies

### Data Security
- Encrypted database connections (TLS)
- Kubernetes secrets for credentials
- IAM roles for AWS resources

## Disaster Recovery

### Backup Strategy
- Database: Automated RDS snapshots (daily)
- Temporal history: Persistent storage
- Workflow state: Automatically recovered

### Recovery Scenarios
1. **Worker Pod Crash**: Kubernetes restarts → Workflow continues
2. **Database Failure**: RDS failover → Minimal downtime
3. **Temporal Server Crash**: History preserved → Resume execution
4. **Complete Cluster Failure**: Restore from backup → Replay workflows

---

**Last Updated**: February 2026
**Version**: 1.0.0
