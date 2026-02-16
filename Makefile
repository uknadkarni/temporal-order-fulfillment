# Order Fulfillment System - Makefile
# Provides convenient commands for common tasks

.PHONY: help build test run docker-build docker-run k8s-deploy clean

help: ## Show this help message
	@echo "Order Fulfillment System - Available Commands:"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-20s\033[0m %s\n", $$1, $$2}'

build: ## Build the application
	./mvnw clean package -DskipTests

build-with-tests: ## Build with tests
	./mvnw clean package

test: ## Run tests
	./mvnw test

run: ## Run the application locally
	./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

run-test-workflow: ## Run with test workflow starter
	./mvnw spring-boot:run -Dapp.start-test-workflow=true

docker-up: ## Start all services (Temporal, PostgreSQL)
	docker-compose up -d

docker-down: ## Stop all services
	docker-compose down

docker-logs: ## View logs
	docker-compose logs -f

docker-build: ## Build Docker image
	docker build -t order-fulfillment-worker:latest .

docker-run: ## Run in Docker
	docker-compose up --build order-fulfillment-worker

k8s-apply: ## Deploy to Kubernetes
	kubectl apply -f k8s/

k8s-delete: ## Delete from Kubernetes
	kubectl delete -f k8s/

k8s-logs: ## View Kubernetes logs
	kubectl logs -f -l app=order-fulfillment-worker

k8s-status: ## Check Kubernetes status
	kubectl get pods -l app=order-fulfillment-worker

db-shell: ## Connect to PostgreSQL shell
	docker-compose exec postgres psql -U postgres -d orderfulfillment

temporal-ui: ## Open Temporal Web UI
	open http://localhost:8080

clean: ## Clean build artifacts
	./mvnw clean
	rm -rf target/

install: ## Install dependencies
	./mvnw dependency:resolve

format: ## Format code
	./mvnw spotless:apply

check: ## Run all checks (format, tests)
	./mvnw verify

dev: docker-up run ## Start services and run worker
