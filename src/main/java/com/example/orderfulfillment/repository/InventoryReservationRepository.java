package com.example.orderfulfillment.repository;

import com.example.orderfulfillment.domain.InventoryReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for InventoryReservation entities.
 */
@Repository
public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {
    
    /**
     * Find reservation by idempotency key.
     * 
     * @param idempotencyKey Idempotency key
     * @return Reservation if found, null otherwise
     */
    InventoryReservation findByIdempotencyKey(String idempotencyKey);
    
    /**
     * Find reservation by reservation ID.
     * 
     * @param reservationId Reservation ID
     * @return Reservation if found, null otherwise
     */
    InventoryReservation findByReservationId(String reservationId);
    
    /**
     * Find reservation by order ID.
     * 
     * @param orderId Order ID
     * @return Reservation if found, null otherwise
     */
    InventoryReservation findByOrderId(String orderId);
}
