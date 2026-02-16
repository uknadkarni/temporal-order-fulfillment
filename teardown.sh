#!/bin/bash

# Order Fulfillment System - Teardown Script

set -e

echo "=========================================="
echo "Order Fulfillment System - Teardown"
echo "=========================================="
echo ""

# Parse command line arguments
CLEAN_DATA=false
for arg in "$@"; do
    case $arg in
        --clean|-c)
            CLEAN_DATA=true
            shift
            ;;
    esac
done

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "⚠️  Docker is not running. Nothing to tear down."
    exit 0
fi

echo "🛑 Stopping services..."
echo ""

# Stop containers
if [ "$CLEAN_DATA" = true ]; then
    echo "🗑️  Removing containers and volumes (data will be deleted)..."
    docker-compose down -v
    echo "✅ Containers and volumes removed"
else
    echo "📦 Stopping containers (data will be preserved)..."
    docker-compose down
    echo "✅ Containers stopped, data preserved"
fi

echo ""
echo "=========================================="
echo "✅ Teardown Complete!"
echo "=========================================="
echo ""

# Verify nothing is running
RUNNING_CONTAINERS=$(docker ps -q --filter name=temporal --filter name=postgres)
if [ -z "$RUNNING_CONTAINERS" ]; then
    echo "✅ All containers stopped successfully"
else
    echo "⚠️  Some containers may still be running:"
    docker ps --filter name=temporal --filter name=postgres
fi

echo ""
echo "📊 Docker Resources:"
docker system df

echo ""
echo "=========================================="
echo "Restart Options:"
echo "=========================================="
echo ""
echo "To start again:"
echo "  ./start.sh"
echo ""
if [ "$CLEAN_DATA" = false ]; then
    echo "To clean data (remove volumes):"
    echo "  ./teardown.sh --clean"
    echo ""
fi
echo "To completely reset Docker (all projects):"
echo "  docker system prune -a --volumes -f"
echo "  (Warning: affects all Docker containers)"
echo ""
echo "=========================================="
