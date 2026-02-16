package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.*;
import com.example.orderfulfillment.exception.InsufficientStockException;
import com.example.orderfulfillment.repository.InventoryRepository;
import com.example.orderfulfillment.repository.InventoryReservationRepository;
import io.temporal.activity.Activity;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of InventoryActivity using Spring Data JPA and PostgreSQL.
 * 
 * This implementation demonstrates:
 * - Pessimistic locking to prevent race conditions
 * - Transaction management with Spring @Transactional
 * - Proper error handling for insufficient stock
 * - Idempotent compensation logic
 */
@Component
@ActivityImpl(workers = "order-fulfillment-queue")
public class InventoryActivityImpl implements InventoryActivity {
    
    private static final Logger logger = LoggerFactory.getLogger(InventoryActivityImpl.class);
    
    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;
    
    public InventoryActivityImpl(InventoryRepository inventoryRepository,
                                 InventoryReservationRepository reservationRepository) {
        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
    }
    
    @Override
    @Transactional
    public InventoryResult checkAndReserve(OrderRequest request) {
        String activityId = Activity.getExecutionContext().getInfo().getActivityId();
        String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
        
        logger.info("Checking and reserving inventory for order: {}, workflowId: {}", 
                    request.getOrderId(), workflowId);
        
        // Check if reservation already exists (idempotency)
        String idempotencyKey = "inventory-" + request.getOrderId();
        InventoryReservation existingReservation = reservationRepository
            .findByIdempotencyKey(idempotencyKey);
        
        if (existingReservation != null && !"RELEASED".equals(existingReservation.getStatus())) {
            logger.info("Inventory reservation already exists for order: {}, returning cached result", 
                       request.getOrderId());
            return existingReservation.toInventoryResult();
        }
        
        // Generate reservation ID
        String reservationId = UUID.randomUUID().toString();
        List<ReservedItem> reservedItems = new ArrayList<>();
        
        try {
            // Process each item in the order
            for (OrderItem orderItem : request.getItems()) {
                logger.info("Checking inventory for SKU: {}, quantity: {}", 
                           orderItem.getSku(), orderItem.getQuantity());
                
                // Use pessimistic write lock to prevent concurrent modifications
                InventoryItem inventoryItem = inventoryRepository
                    .findBySkuWithLock(orderItem.getSku())
                    .orElseThrow(() -> new IllegalArgumentException(
                        "Product not found: " + orderItem.getSku()));
                
                // Check stock availability
                if (inventoryItem.getQuantity() < orderItem.getQuantity()) {
                    logger.error("Insufficient stock for SKU: {}. Available: {}, Requested: {}", 
                                orderItem.getSku(), 
                                inventoryItem.getQuantity(), 
                                orderItem.getQuantity());
                    
                    throw new InsufficientStockException(
                        String.format("Insufficient stock for %s. Available: %d, Requested: %d",
                                     orderItem.getSku(),
                                     inventoryItem.getQuantity(),
                                     orderItem.getQuantity())
                    );
                }
                
                // Reserve inventory by decrementing quantity
                int newQuantity = inventoryItem.getQuantity() - orderItem.getQuantity();
                inventoryItem.setQuantity(newQuantity);
                inventoryItem.setReservedQuantity(
                    inventoryItem.getReservedQuantity() + orderItem.getQuantity()
                );
                inventoryItem.setUpdatedAt(LocalDateTime.now());
                
                inventoryRepository.save(inventoryItem);
                
                reservedItems.add(new ReservedItem(
                    inventoryItem.getId(),
                    orderItem.getSku(),
                    orderItem.getQuantity(),
                    inventoryItem.getProductName()
                ));
                
                logger.info("Reserved {} units of SKU: {}. New available quantity: {}", 
                           orderItem.getQuantity(), orderItem.getSku(), newQuantity);
            }
            
            // Create reservation record
            InventoryReservation reservation = new InventoryReservation();
            reservation.setReservationId(reservationId);
            reservation.setIdempotencyKey(idempotencyKey);
            reservation.setOrderId(request.getOrderId());
            reservation.setStatus("ACTIVE");
            reservation.setReservedItems(reservedItems);
            reservation.setCreatedAt(LocalDateTime.now());
            
            reservationRepository.save(reservation);
            
            logger.info("Inventory reserved successfully for order: {}, reservationId: {}", 
                       request.getOrderId(), reservationId);
            
            return new InventoryResult(reservationId, reservedItems);
            
        } catch (InsufficientStockException e) {
            // Don't retry insufficient stock errors
            throw e;
        } catch (Exception e) {
            logger.error("Error checking and reserving inventory for order: {}", 
                        request.getOrderId(), e);
            throw new RuntimeException("Inventory check failed: " + e.getMessage(), e);
        }
    }
    
    @Override
    @Transactional
    public void releaseReservation(String reservationId) {
        logger.info("Releasing inventory reservation: {}", reservationId);
        
        // Find the reservation
        InventoryReservation reservation = reservationRepository
            .findByReservationId(reservationId);
        
        if (reservation == null) {
            logger.error("Reservation not found: {}", reservationId);
            throw new IllegalArgumentException("Reservation not found: " + reservationId);
        }
        
        // Check if already released (idempotency)
        if ("RELEASED".equals(reservation.getStatus())) {
            logger.info("Reservation already released: {}", reservationId);
            return;
        }
        
        try {
            // Release each reserved item
            for (ReservedItem item : reservation.getReservedItems()) {
                InventoryItem inventoryItem = inventoryRepository
                    .findBySkuWithLock(item.getSku())
                    .orElseThrow(() -> new IllegalStateException(
                        "Product not found during release: " + item.getSku()));
                
                // Restore inventory quantities
                inventoryItem.setQuantity(inventoryItem.getQuantity() + item.getQuantity());
                inventoryItem.setReservedQuantity(
                    inventoryItem.getReservedQuantity() - item.getQuantity()
                );
                inventoryItem.setUpdatedAt(LocalDateTime.now());
                
                inventoryRepository.save(inventoryItem);
                
                logger.info("Released {} units of SKU: {}. New available quantity: {}", 
                           item.getQuantity(), item.getSku(), inventoryItem.getQuantity());
            }
            
            // Mark reservation as released
            reservation.setStatus("RELEASED");
            reservation.setReleasedAt(LocalDateTime.now());
            reservationRepository.save(reservation);
            
            logger.info("Reservation released successfully: {}", reservationId);
            
        } catch (Exception e) {
            logger.error("Error releasing reservation: {}", reservationId, e);
            throw new RuntimeException("Inventory release failed: " + e.getMessage(), e);
        }
    }
}
