package com.example.orderfulfillment.repository;

import com.example.orderfulfillment.domain.ShipmentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for ShipmentRecord entities.
 */
@Repository
public interface ShipmentRepository extends JpaRepository<ShipmentRecord, Long> {
    
    /**
     * Find shipment by idempotency key.
     * 
     * @param idempotencyKey Idempotency key
     * @return Shipment record if found, null otherwise
     */
    ShipmentRecord findByIdempotencyKey(String idempotencyKey);
    
    /**
     * Find shipment by tracking number.
     * 
     * @param trackingNumber Tracking number
     * @return Shipment record if found, null otherwise
     */
    ShipmentRecord findByTrackingNumber(String trackingNumber);
    
    /**
     * Find shipment by order ID.
     * 
     * @param orderId Order ID
     * @return Shipment record if found, null otherwise
     */
    ShipmentRecord findByOrderId(String orderId);
}
