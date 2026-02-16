package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.PaymentResult;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

import java.math.BigDecimal;

/**
 * Activity interface for payment processing operations.
 * 
 * This activity handles:
 * - Payment authorization and capture via external payment gateway
 * - Refund processing for compensating transactions
 * 
 * Implementation must be idempotent to handle retries safely.
 */
@ActivityInterface
public interface PaymentActivity {
    
    /**
     * Process payment for an order.
     * 
     * This method charges the customer's payment method through an external
     * payment gateway (e.g., Stripe, PayPal).
     * 
     * Idempotency: Uses orderId as idempotency key to prevent double charging.
     * 
     * @param request Order request containing payment details
     * @return PaymentResult with payment ID and confirmation
     * @throws com.example.orderfulfillment.exception.PaymentDeclinedException if payment is declined
     */
    @ActivityMethod
    PaymentResult processPayment(OrderRequest request);
    
    /**
     * Refund a previously processed payment.
     * 
     * This is a compensating transaction called when the order fails after
     * payment has been processed.
     * 
     * Idempotency: Multiple calls with the same paymentId should be safe.
     * 
     * @param paymentId The payment ID to refund
     * @param amount The amount to refund
     * @return Refund confirmation ID
     */
    @ActivityMethod
    String refundPayment(String paymentId, BigDecimal amount);
}
