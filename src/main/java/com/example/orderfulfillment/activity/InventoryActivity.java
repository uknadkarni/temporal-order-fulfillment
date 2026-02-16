package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.InventoryResult;
import com.example.orderfulfillment.domain.OrderRequest;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

/**
 * Activity interface for inventory management operations.
 * 
 * This activity handles:
 * - Checking product availability in the database
 * - Reserving inventory for orders (pessimistic locking)
 * - Releasing inventory reservations for failed orders
 * 
 * Implementation uses Spring Data JPA with PostgreSQL for inventory management.
 */
@ActivityInterface
public interface InventoryActivity {
    
    /**
     * Check inventory availability and reserve items for an order.
     * 
     * This method:
     * 1. Queries the database to check stock levels
     * 2. Uses pessimistic locking to prevent overselling
     * 3. Decrements inventory quantities
     * 4. Creates a reservation record
     * 
     * @param request Order request containing items and quantities
     * @return InventoryResult with reservation ID and reserved items
     * @throws com.example.orderfulfillment.exception.InsufficientStockException if stock is insufficient
     */
    @ActivityMethod
    InventoryResult checkAndReserve(OrderRequest request);
    
    /**
     * Release a previously created inventory reservation.
     * 
     * This is a compensating transaction called when the order fails after
     * inventory has been reserved.
     * 
     * Idempotency: Multiple calls with the same reservationId should be safe.
     * 
     * @param reservationId The reservation ID to release
     */
    @ActivityMethod
    void releaseReservation(String reservationId);
}
