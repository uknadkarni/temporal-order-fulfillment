package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.PaymentResult;
import com.example.orderfulfillment.domain.PaymentRecord;
import com.example.orderfulfillment.exception.PaymentDeclinedException;
import com.example.orderfulfillment.repository.PaymentRepository;
import io.temporal.activity.Activity;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Implementation of PaymentActivity using Spring Data JPA.
 * 
 * ** PoC IMPLEMENTATION **
 * Payment gateway calls are STUBBED for demonstration purposes.
 * In production, integrate with real payment providers (Stripe, PayPal, etc.)
 * 
 * This implementation demonstrates:
 * - Idempotent payment processing using database-backed idempotency keys
 * - Simulation of payment gateway behavior (95% approval rate)
 * - Proper transaction management with Spring @Transactional
 * - Activity context usage for logging and metrics
 * 
 * TO SIMULATE FAILURES:
 * - Adjust approval rate in callPaymentGateway() method
 * - Set environment variable: PAYMENT_FAILURE_RATE=0.2 (for 20% failures)
 */
@Component
@ActivityImpl(workers = "order-fulfillment-queue")
public class PaymentActivityImpl implements PaymentActivity {
    
    private static final Logger logger = LoggerFactory.getLogger(PaymentActivityImpl.class);
    
    private final PaymentRepository paymentRepository;
    
    // PoC: Configurable failure rate for testing (0.0 = always succeed, 1.0 = always fail)
    private final double failureRate;
    
    public PaymentActivityImpl(PaymentRepository paymentRepository,
                              @org.springframework.beans.factory.annotation.Value("${poc.payment.failure-rate:0.05}") double failureRate) {
        this.paymentRepository = paymentRepository;
        this.failureRate = failureRate;
        logger.info("PaymentActivityImpl initialized with failure rate: {}%", failureRate * 100);
    }
    
    @Override
    @Transactional
    public PaymentResult processPayment(OrderRequest request) {
        // Get activity context for logging
        String activityId = Activity.getExecutionContext().getInfo().getActivityId();
        String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
        
        logger.info("Processing payment for order: {}, workflowId: {}, activityId: {}", 
                    request.getOrderId(), workflowId, activityId);
        
        // Idempotency check: Use orderId as idempotency key
        String idempotencyKey = "payment-" + request.getOrderId();
        PaymentRecord existingPayment = paymentRepository.findByIdempotencyKey(idempotencyKey);
        
        if (existingPayment != null) {
            logger.info("Payment already processed for order: {}, returning cached result", 
                       request.getOrderId());
            return existingPayment.toPaymentResult();
        }
        
        // Simulate payment gateway call
        logger.info("Calling payment gateway for order: {}, amount: {}", 
                   request.getOrderId(), request.getTotalAmount());
        
        try {
            // Heartbeat for long-running operations (optional)
            Activity.getExecutionContext().heartbeat("Contacting payment gateway");
            
            // Simulate payment gateway API call
            PaymentGatewayResponse gatewayResponse = callPaymentGateway(request);
            
            if (!gatewayResponse.isApproved()) {
                logger.error("Payment declined for order: {}, reason: {}", 
                            request.getOrderId(), gatewayResponse.getDeclineReason());
                throw new PaymentDeclinedException(
                    "Payment declined: " + gatewayResponse.getDeclineReason()
                );
            }
            
            // Save payment record for idempotency
            PaymentRecord paymentRecord = new PaymentRecord();
            paymentRecord.setIdempotencyKey(idempotencyKey);
            paymentRecord.setOrderId(request.getOrderId());
            paymentRecord.setPaymentId(gatewayResponse.getPaymentId());
            paymentRecord.setAmount(request.getTotalAmount());
            paymentRecord.setStatus("COMPLETED");
            paymentRecord.setGatewayTransactionId(gatewayResponse.getTransactionId());
            paymentRecord.setProcessedAt(LocalDateTime.now());
            
            paymentRepository.save(paymentRecord);
            
            logger.info("Payment processed successfully for order: {}, paymentId: {}", 
                       request.getOrderId(), gatewayResponse.getPaymentId());
            
            return new PaymentResult(
                gatewayResponse.getPaymentId(),
                request.getTotalAmount(),
                "COMPLETED",
                gatewayResponse.getTransactionId()
            );
            
        } catch (PaymentDeclinedException e) {
            // Don't retry declined payments
            throw e;
        } catch (Exception e) {
            // Log and rethrow for retry
            logger.error("Payment processing failed for order: {}", request.getOrderId(), e);
            throw new RuntimeException("Payment gateway error: " + e.getMessage(), e);
        }
    }
    
    @Override
    @Transactional
    public String refundPayment(String paymentId, BigDecimal amount) {
        logger.info("Processing refund for paymentId: {}, amount: {}", paymentId, amount);
        
        // Find the original payment
        PaymentRecord payment = paymentRepository.findByPaymentId(paymentId);
        if (payment == null) {
            logger.error("Payment not found for refund: {}", paymentId);
            throw new IllegalArgumentException("Payment not found: " + paymentId);
        }
        
        // Check if already refunded (idempotency)
        if ("REFUNDED".equals(payment.getStatus())) {
            logger.info("Payment already refunded: {}, returning existing refundId", paymentId);
            return payment.getRefundId();
        }
        
        try {
            // Simulate refund API call
            String refundId = callPaymentGatewayRefund(paymentId, amount);
            
            // Update payment record
            payment.setStatus("REFUNDED");
            payment.setRefundId(refundId);
            payment.setRefundedAt(LocalDateTime.now());
            paymentRepository.save(payment);
            
            logger.info("Refund processed successfully for paymentId: {}, refundId: {}", 
                       paymentId, refundId);
            
            return refundId;
            
        } catch (Exception e) {
            logger.error("Refund processing failed for paymentId: {}", paymentId, e);
            throw new RuntimeException("Refund gateway error: " + e.getMessage(), e);
        }
    }
    
    /**
     * Simulate payment gateway API call.
     * PoC: In production, replace with actual payment gateway integration (Stripe, PayPal, etc.)
     */
    private PaymentGatewayResponse callPaymentGateway(OrderRequest request) {
        // Simulate network latency
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // PoC: Use configurable failure rate
        boolean approved = Math.random() > failureRate;
        
        logger.info("[STUB] Payment Gateway Call - Amount: ${}, Approved: {}", 
                   request.getTotalAmount(), approved);
        
        if (approved) {
            return new PaymentGatewayResponse(
                true,
                "PAY-" + UUID.randomUUID().toString(),
                "TXN-" + UUID.randomUUID().toString(),
                null
            );
        } else {
            return new PaymentGatewayResponse(
                false,
                null,
                null,
                "[STUB] Insufficient funds - simulated failure"
            );
        }
    }
    
    /**
     * Simulate payment gateway refund API call.
     * PoC: In production, this would call the actual payment gateway's refund endpoint.
     */
    private String callPaymentGatewayRefund(String paymentId, BigDecimal amount) {
        // Simulate network latency
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        String refundId = "REFUND-" + UUID.randomUUID().toString();
        logger.info("[STUB] Refund processed - PaymentId: {}, Amount: ${}, RefundId: {}", 
                   paymentId, amount, refundId);
        return refundId;
    }
    
    /**
     * Internal class to represent payment gateway response.
     */
    private static class PaymentGatewayResponse {
        private final boolean approved;
        private final String paymentId;
        private final String transactionId;
        private final String declineReason;
        
        public PaymentGatewayResponse(boolean approved, String paymentId, 
                                     String transactionId, String declineReason) {
            this.approved = approved;
            this.paymentId = paymentId;
            this.transactionId = transactionId;
            this.declineReason = declineReason;
        }
        
        public boolean isApproved() { return approved; }
        public String getPaymentId() { return paymentId; }
        public String getTransactionId() { return transactionId; }
        public String getDeclineReason() { return declineReason; }
    }
}
