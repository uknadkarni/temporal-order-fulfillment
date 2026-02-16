package com.example.orderfulfillment.workflow;

import com.example.orderfulfillment.activity.InventoryActivity;
import com.example.orderfulfillment.activity.NotificationActivity;
import com.example.orderfulfillment.activity.PaymentActivity;
import com.example.orderfulfillment.activity.ShippingActivity;
import com.example.orderfulfillment.domain.*;
import com.example.orderfulfillment.exception.InsufficientStockException;
import com.example.orderfulfillment.exception.PaymentDeclinedException;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.spring.boot.WorkflowImpl;
import io.temporal.workflow.Workflow;
import org.slf4j.Logger;

import java.time.Duration;

/**
 * Implementation of the Order Fulfillment Workflow with Saga Pattern.
 * 
 * This implementation demonstrates:
 * - Activity orchestration with proper timeout and retry configurations
 * - Saga pattern for distributed transactions with compensation logic
 * - Signal and query method handling for workflow interaction
 * - Proper error handling and logging
 * 
 * Key Design Principles:
 * - Deterministic execution (no random values, no direct time access)
 * - All side effects through activities
 * - Proper compensation on failures
 * - Idempotent activity design
 */
@WorkflowImpl(taskQueues = "order-fulfillment-queue")
public class OrderFulfillmentWorkflowImpl implements OrderFulfillmentWorkflow {
    
    // Workflow logger - automatically replays with workflow
    private static final Logger logger = Workflow.getLogger(OrderFulfillmentWorkflowImpl.class);
    
    // Current order status (queryable)
    private String orderStatus = "INITIATED";
    
    // Cancellation flag (set via signal)
    private boolean cancelled = false;
    private String cancellationReason;
    
    // Activity stub configurations with retry policies
    
    /**
     * Payment Activity Configuration:
     * - Timeout: 30 seconds (payment gateways should respond quickly)
     * - Retry: 5 attempts with exponential backoff
     * - Non-retryable: PaymentDeclinedException (permanent failure)
     */
    private final PaymentActivity paymentActivity = Workflow.newActivityStub(
        PaymentActivity.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(30))
            .setRetryOptions(RetryOptions.newBuilder()
                .setInitialInterval(Duration.ofSeconds(2))
                .setMaximumInterval(Duration.ofSeconds(60))
                .setBackoffCoefficient(2.0)
                .setMaximumAttempts(5)
                .setDoNotRetry(PaymentDeclinedException.class.getName())
                .build())
            .build()
    );
    
    /**
     * Inventory Activity Configuration:
     * - Timeout: 10 seconds (database operations should be fast)
     * - Retry: 3 attempts (database might have transient issues)
     * - Non-retryable: InsufficientStockException (permanent failure)
     */
    private final InventoryActivity inventoryActivity = Workflow.newActivityStub(
        InventoryActivity.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(10))
            .setRetryOptions(RetryOptions.newBuilder()
                .setInitialInterval(Duration.ofSeconds(1))
                .setMaximumInterval(Duration.ofSeconds(10))
                .setBackoffCoefficient(2.0)
                .setMaximumAttempts(3)
                .setDoNotRetry(InsufficientStockException.class.getName())
                .build())
            .build()
    );
    
    /**
     * Shipping Activity Configuration:
     * - Timeout: 60 seconds (3PL APIs can be slow)
     * - Retry: 5 attempts with exponential backoff
     * - Schedule-to-Close: 5 minutes total
     */
    private final ShippingActivity shippingActivity = Workflow.newActivityStub(
        ShippingActivity.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(60))
            .setScheduleToCloseTimeout(Duration.ofMinutes(5))
            .setRetryOptions(RetryOptions.newBuilder()
                .setInitialInterval(Duration.ofSeconds(3))
                .setMaximumInterval(Duration.ofSeconds(120))
                .setBackoffCoefficient(2.0)
                .setMaximumAttempts(5)
                .build())
            .build()
    );
    
    /**
     * Notification Activity Configuration:
     * - Timeout: 15 seconds
     * - Retry: 3 attempts
     * - Failures are logged but don't block the workflow
     */
    private final NotificationActivity notificationActivity = Workflow.newActivityStub(
        NotificationActivity.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(15))
            .setRetryOptions(RetryOptions.newBuilder()
                .setInitialInterval(Duration.ofSeconds(2))
                .setMaximumInterval(Duration.ofSeconds(30))
                .setBackoffCoefficient(2.0)
                .setMaximumAttempts(3)
                .build())
            .build()
    );
    
    @Override
    public OrderResult processOrder(OrderRequest request) {
        logger.info("Starting order fulfillment for orderId: {}, customerId: {}", 
                    request.getOrderId(), request.getCustomerId());
        
        orderStatus = "PROCESSING_PAYMENT";
        
        // Track compensations needed
        PaymentResult paymentResult = null;
        InventoryResult inventoryResult = null;
        ShipmentInfo shipmentInfo = null;
        
        try {
            // ============================================================
            // STEP 1: Process Payment
            // ============================================================
            logger.info("Step 1: Processing payment for order: {}", request.getOrderId());
            
            try {
                paymentResult = paymentActivity.processPayment(request);
                logger.info("Payment successful. PaymentId: {}, Amount: {}", 
                           paymentResult.getPaymentId(), paymentResult.getAmount());
            } catch (ActivityFailure e) {
                if (e.getCause() instanceof PaymentDeclinedException) {
                    logger.error("Payment declined for order: {}", request.getOrderId());
                    orderStatus = "PAYMENT_DECLINED";
                    
                    // Notify customer of payment failure (best effort)
                    try {
                        notificationActivity.sendPaymentFailureNotification(request);
                    } catch (Exception notifyError) {
                        logger.warn("Failed to send payment failure notification", notifyError);
                    }
                    
                    return OrderResult.paymentFailed(request.getOrderId(), "Payment declined");
                }
                throw e; // Re-throw for other payment errors
            }
            
            // Check for cancellation signal
            if (cancelled) {
                logger.info("Order cancelled after payment: {}", cancellationReason);
                compensatePayment(paymentResult);
                return OrderResult.cancelled(request.getOrderId(), cancellationReason);
            }
            
            // ============================================================
            // STEP 2: Check and Reserve Inventory
            // ============================================================
            orderStatus = "CHECKING_INVENTORY";
            logger.info("Step 2: Checking inventory for order: {}", request.getOrderId());
            
            try {
                inventoryResult = inventoryActivity.checkAndReserve(request);
                logger.info("Inventory reserved. ReservationId: {}, Items: {}", 
                           inventoryResult.getReservationId(), inventoryResult.getReservedItems());
            } catch (ActivityFailure e) {
                if (e.getCause() instanceof InsufficientStockException) {
                    logger.error("Insufficient stock for order: {}", request.getOrderId());
                    orderStatus = "INSUFFICIENT_STOCK";
                    
                    // COMPENSATION: Refund payment
                    logger.info("Compensating: Refunding payment for order: {}", request.getOrderId());
                    compensatePayment(paymentResult);
                    
                    // Notify customer of stock issue
                    try {
                        notificationActivity.sendOutOfStockNotification(request);
                    } catch (Exception notifyError) {
                        logger.warn("Failed to send out of stock notification", notifyError);
                    }
                    
                    return OrderResult.insufficientStock(request.getOrderId(), 
                                                         "One or more items out of stock");
                }
                throw e;
            }
            
            // Check for cancellation signal
            if (cancelled) {
                logger.info("Order cancelled after inventory reservation: {}", cancellationReason);
                compensateInventory(inventoryResult);
                compensatePayment(paymentResult);
                return OrderResult.cancelled(request.getOrderId(), cancellationReason);
            }
            
            // ============================================================
            // STEP 3: Create Shipment
            // ============================================================
            orderStatus = "CREATING_SHIPMENT";
            logger.info("Step 3: Creating shipment for order: {}", request.getOrderId());
            
            try {
                shipmentInfo = shippingActivity.createShipment(request, inventoryResult);
                logger.info("Shipment created. TrackingNumber: {}, Carrier: {}", 
                           shipmentInfo.getTrackingNumber(), shipmentInfo.getCarrier());
            } catch (Exception e) {
                logger.error("Shipping failed for order: {}", request.getOrderId(), e);
                orderStatus = "SHIPPING_FAILED";
                
                // COMPENSATION: Release inventory and refund payment
                logger.info("Compensating: Releasing inventory and refunding payment for order: {}", 
                           request.getOrderId());
                compensateInventory(inventoryResult);
                compensatePayment(paymentResult);
                
                // Notify customer of shipping failure
                try {
                    notificationActivity.sendShippingFailureNotification(request);
                } catch (Exception notifyError) {
                    logger.warn("Failed to send shipping failure notification", notifyError);
                }
                
                return OrderResult.shippingFailed(request.getOrderId(), 
                                                  "Failed to create shipment: " + e.getMessage());
            }
            
            // ============================================================
            // STEP 4: Notify Customer
            // ============================================================
            orderStatus = "NOTIFYING_CUSTOMER";
            logger.info("Step 4: Sending confirmation notification for order: {}", 
                       request.getOrderId());
            
            try {
                notificationActivity.sendOrderConfirmation(request, shipmentInfo);
                logger.info("Order confirmation sent for order: {}", request.getOrderId());
            } catch (Exception e) {
                // Notification failure is not critical - log and continue
                logger.warn("Failed to send order confirmation for order: {}", 
                           request.getOrderId(), e);
            }
            
            // ============================================================
            // SUCCESS: Order Completed
            // ============================================================
            orderStatus = "COMPLETED";
            logger.info("Order fulfillment completed successfully for order: {}", 
                       request.getOrderId());
            
            return OrderResult.success(
                request.getOrderId(),
                paymentResult,
                inventoryResult,
                shipmentInfo
            );
            
        } catch (Exception e) {
            // Unexpected error - mark as failed
            orderStatus = "FAILED";
            logger.error("Unexpected error during order fulfillment for order: {}", 
                        request.getOrderId(), e);
            
            // Attempt compensation for any completed steps
            if (inventoryResult != null) {
                compensateInventory(inventoryResult);
            }
            if (paymentResult != null) {
                compensatePayment(paymentResult);
            }
            
            throw e;
        }
    }
    
    /**
     * Compensate payment by issuing a refund.
     * This is called when inventory check or shipping fails after payment succeeds.
     */
    private void compensatePayment(PaymentResult paymentResult) {
        try {
            logger.info("Compensating payment. PaymentId: {}", paymentResult.getPaymentId());
            paymentActivity.refundPayment(paymentResult.getPaymentId(), 
                                         paymentResult.getAmount());
            logger.info("Payment refunded successfully. PaymentId: {}", 
                       paymentResult.getPaymentId());
        } catch (Exception e) {
            // Compensation failure is critical - log and let Temporal retry
            logger.error("Failed to refund payment. PaymentId: {}", 
                        paymentResult.getPaymentId(), e);
            throw e;
        }
    }
    
    /**
     * Compensate inventory by releasing the reservation.
     * This is called when shipping fails after inventory is reserved.
     */
    private void compensateInventory(InventoryResult inventoryResult) {
        try {
            logger.info("Compensating inventory. ReservationId: {}", 
                       inventoryResult.getReservationId());
            inventoryActivity.releaseReservation(inventoryResult.getReservationId());
            logger.info("Inventory released successfully. ReservationId: {}", 
                       inventoryResult.getReservationId());
        } catch (Exception e) {
            // Compensation failure is critical - log and let Temporal retry
            logger.error("Failed to release inventory. ReservationId: {}", 
                        inventoryResult.getReservationId(), e);
            throw e;
        }
    }
    
    @Override
    public String getOrderStatus() {
        return orderStatus;
    }
    
    @Override
    public void cancelOrder(String reason) {
        if (orderStatus.equals("COMPLETED") || orderStatus.equals("FAILED")) {
            logger.warn("Cannot cancel order in status: {}", orderStatus);
            return;
        }
        
        logger.info("Order cancellation requested. Reason: {}", reason);
        this.cancelled = true;
        this.cancellationReason = reason;
    }
}
