# Order Fulfillment System - Architecture Documentation

## Architecture Overview

This document describes the architecture of a distributed order fulfillment system built with Temporal.io and Spring Boot 3, implementing enterprise-level workflow orchestration and distributed transaction management.

### Local Development Architecture

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    Local Development Environment                         │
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
│  │       Order Fulfillment Worker (Spring Boot Application)        │  │
│  │                                                                  │  │
│  │  ┌────────────────┐           ┌────────────────────────────┐   │  │
│  │  │  Workflow      │           │  Activities                │   │  │
│  │  │  Execution     │─────────▶ │  - Payment Processing      │   │  │
│  │  │  Engine        │           │  - Inventory Management    │   │  │
│  │  │                │           │  - Shipping Coordination   │   │  │
│  │  │                │           │  - Customer Notifications  │   │  │
│  │  └────────────────┘           └────────────────────────────┘   │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                          │
│  📊 Access Points:                                                       │
│  • Temporal Web UI: http://localhost:8080                               │
│  • Worker Metrics: http://localhost:8081/actuator                       │
│  • PostgreSQL: localhost:5432                                           │
└──────────────────────────────────────────────────────────────────────────┘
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

## Component Architecture

### Workflow Layer

**OrderFulfillmentWorkflow**: Main workflow interface
- Orchestrates the complete order fulfillment process
- Manages activity execution and compensation
- Handles signals and queries for external interaction

**Key Design Patterns**:
- Saga pattern for distributed transactions
- Activity stubs for external service integration
- Query methods for real-time workflow state inspection
- Signal methods for mid-flight workflow modification

### Activity Layer

**PaymentActivity**: Payment processing
- Processes customer payments via payment gateway
- Implements refund functionality for compensations
- Database-backed idempotency for safe retries

**InventoryActivity**: Stock management
- Checks product availability
- Reserves inventory with pessimistic locking
- Releases reservations during compensation

**ShippingActivity**: Shipping coordination
- Creates shipments with 3PL providers
- Tracks shipment status
- Handles shipping failures and retries

**NotificationActivity**: Customer communications
- Sends order confirmations
- Notifies customers of failures
- Handles various notification channels (email, SMS)

### Data Layer

**Repositories** (Spring Data JPA):
- InventoryRepository
- InventoryReservationRepository
- PaymentRepository
- ShipmentRepository

**Database**: PostgreSQL 14
- ACID transactions for data consistency
- Pessimistic locking for inventory management
- Flyway for schema migrations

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

### Infrastructure Components

**Temporal Server**:
- Frontend service (gRPC API)
- History service (workflow event storage)
- Matching service (task queue management)
- Worker service (background processing)

**Application Server** (Order Fulfillment Worker):
- Spring Boot application
- Temporal worker (polls task queues)
- Activity implementations
- Database connections

**Data Storage**:
- PostgreSQL for application data
- Temporal persistence (workflow history)

## Resiliency Patterns

### 1. Retry Strategy
- **Transient Failures**: Exponential backoff with jitter
- **Circuit Breaker**: Fail fast after consecutive failures
- **Timeout Configuration**: Per-activity timeout settings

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
CREATE INDEX idx_reservation_id ON inventory_reservations(reservation_id);
```

### Connection Pooling
```yaml
HikariCP:
  Maximum Pool Size: 20
  Minimum Idle: 10
  Connection Timeout: 30s
  Idle Timeout: 600s
  Max Lifetime: 1800s
```

## Monitoring & Observability

### Key Metrics
- Workflow execution time and throughput
- Activity retry count and failure rate
- Database connection pool usage
- JVM heap and GC metrics
- Task queue depth

### Monitoring Tools
- **Temporal Web UI**: Workflow execution history and debugging
- **Spring Actuator**: Application metrics and health endpoints
- **Prometheus**: Metrics collection and aggregation
- **Grafana**: Visualization and alerting

### Logging Strategy
- Structured logging with workflow/activity context
- Correlation IDs for distributed tracing
- Log aggregation with appropriate retention

## Security Considerations

### Application Security
- Non-root user in containers
- Read-only root filesystem where possible
- Minimal container images
- Regular dependency updates

### Data Security
- Encrypted database connections (TLS)
- Kubernetes secrets for credentials
- Environment-specific configuration
- Principle of least privilege

### Network Security
- Network policies for pod communication
- Service mesh for mTLS (optional)
- API authentication and authorization

## Scalability

### Horizontal Scaling
- Multiple worker instances poll same task queue
- Load automatically distributed by Temporal
- Stateless worker design enables easy scaling

### Vertical Scaling
- Increase worker concurrency settings
- Adjust database connection pool size
- Tune JVM heap and GC settings

### Auto-scaling
- HorizontalPodAutoscaler based on CPU/memory
- Custom metrics (queue depth, workflow rate)
- Scale-to-zero capability for idle periods

## Disaster Recovery

### Backup Strategy
- Database: Automated snapshots
- Temporal history: Persistent storage with replication
- Configuration: Version controlled in Git

### Recovery Scenarios

**Worker Pod Crash**
- Kubernetes automatically restarts pod
- Workflow execution continues from last checkpoint
- In-progress activities may retry

**Database Failure**
- Connection pool retries with backoff
- Temporal automatically retries activities
- Manual failover or automated HA setup

**Temporal Server Failure**
- History preserved in persistent storage
- Workers reconnect when server recovers
- Workflows resume from last consistent state

**Complete Cluster Failure**
- Restore from backup
- Workflows replay from event history
- No data loss due to durable execution

## Development Workflow

### Local Development
1. Start infrastructure: `./start.sh`
2. Run application: `./mvnw spring-boot:run`
3. Access Temporal UI: http://localhost:8080
4. Trigger workflows via starter classes or UI

### Testing Strategy
- Unit tests with TestWorkflowEnvironment
- Integration tests with Docker Compose
- Mock activities for workflow logic testing
- Database integration tests with Testcontainers

### CI/CD Pipeline
- Build: Maven package
- Test: Unit and integration tests
- Docker: Multi-stage image build
- Deploy: Kubernetes rolling update

## Technology Stack

| Component | Technology | Version |
|-----------|------------|---------|
| Workflow Engine | Temporal.io | 1.31.0 |
| Application Framework | Spring Boot | 3.2.0 |
| Language | Java | 17 |
| Database | PostgreSQL | 14 |
| ORM | Hibernate/JPA | 6.x |
| Database Migrations | Flyway | 9.x |
| Build Tool | Maven | 3.9+ |
| Containerization | Docker | 24.x |
| Orchestration | Kubernetes | 1.28+ |

## Best Practices

### Workflow Design
- Keep workflows deterministic
- Use activities for all side effects
- Implement proper timeout and retry policies
- Design for idempotency

### Activity Implementation
- Database-backed idempotency keys
- Proper transaction boundaries
- Structured error handling
- Activity heartbeats for long operations

### Database Design
- Appropriate indexes on query columns
- Pessimistic locking where needed
- Connection pool tuning
- Regular vacuum and analyze

### Operational Excellence
- Comprehensive monitoring and alerting
- Structured logging with context
- Regular backup testing
- Documentation and runbooks

---

**Last Updated**: February 2026
**Version**: 1.0.0
