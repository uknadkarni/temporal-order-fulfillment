package com.example.orderfulfillment.repository;

import com.example.orderfulfillment.domain.PaymentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for PaymentRecord entities.
 */
@Repository
public interface PaymentRepository extends JpaRepository<PaymentRecord, Long> {
    
    /**
     * Find payment by idempotency key.
     * 
     * @param idempotencyKey Idempotency key
     * @return Payment record if found, null otherwise
     */
    PaymentRecord findByIdempotencyKey(String idempotencyKey);
    
    /**
     * Find payment by payment ID.
     * 
     * @param paymentId Payment ID
     * @return Payment record if found, null otherwise
     */
    PaymentRecord findByPaymentId(String paymentId);
    
    /**
     * Find payment by order ID.
     * 
     * @param orderId Order ID
     * @return Payment record if found, null otherwise
     */
    PaymentRecord findByOrderId(String orderId);
}
