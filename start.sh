#!/bin/bash

# Order Fulfillment System - Quick Start Script

set -e

echo "=========================================="
echo "Order Fulfillment System - Quick Start"
echo "=========================================="
echo ""

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "❌ Docker is not running. Please start Docker and try again."
    exit 1
fi

echo "✅ Docker is running"
echo ""

# Start services
echo "📦 Starting Temporal Server and PostgreSQL..."
docker-compose up -d postgres temporal temporal-web

echo ""
echo "⏳ Waiting for services to be healthy..."
sleep 10

# Wait for PostgreSQL
until docker-compose exec -T postgres pg_isready -U admin > /dev/null 2>&1; do
    echo "  Waiting for PostgreSQL..."
    sleep 2
done
echo "✅ PostgreSQL is ready"

# Wait for Temporal (with more retries since it takes longer to start)
RETRIES=0
MAX_RETRIES=30
until docker-compose exec -T temporal tctl --address temporal:7233 cluster health > /dev/null 2>&1; do
    RETRIES=$((RETRIES+1))
    if [ $RETRIES -ge $MAX_RETRIES ]; then
        echo "❌ Temporal Server failed to start after $MAX_RETRIES attempts"
        exit 1
    fi
    echo "  Waiting for Temporal Server (attempt $RETRIES/$MAX_RETRIES)..."
    sleep 3
done
echo "✅ Temporal Server is ready"

echo ""
echo "=========================================="
echo "✅ All services are running!"
echo "=========================================="
echo ""
echo "🌐 Temporal Web UI: http://localhost:8080"
echo "🗄️  PostgreSQL: localhost:5432"
echo "   - Database: orderfulfillment"
echo "   - User: admin"
echo "   - Password: admin"
echo ""
echo "=========================================="
echo "Next Steps:"
echo "=========================================="
echo ""
echo "1. Build the application:"
echo "   ./mvnw clean package"
echo ""
echo "2. Run the worker:"
echo "   ./mvnw spring-boot:run"
echo ""
echo "3. In a NEW terminal, trigger a test workflow:"
echo "   ./mvnw exec:java -Dexec.mainClass=\"com.example.orderfulfillment.starter.StandaloneWorkflowStarter\""
echo ""
echo "4. Watch it execute in Temporal Web UI:"
echo "   open http://localhost:8080"
echo ""
echo "=========================================="
echo "📖 For demo talking points, see POC_NOTES.md"
echo "=========================================="
echo ""
echo "To stop all services:"
echo "   docker-compose down"
echo "=========================================="
