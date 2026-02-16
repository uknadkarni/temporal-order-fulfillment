package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.ShipmentInfo;
import io.temporal.activity.Activity;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Implementation of NotificationActivity for sending customer notifications.
 * 
 * ** PoC IMPLEMENTATION **
 * Email/SMS services are STUBBED for demonstration purposes.
 * In production, integrate with SendGrid, Twilio, Amazon SES, etc.
 * 
 * This implementation demonstrates:
 * - Notification patterns (simulated)
 * - Best-effort delivery (failures don't block workflow)
 * - Proper logging for audit trail
 */
@Component
@ActivityImpl(workers = "order-fulfillment-queue")
public class NotificationActivityImpl implements NotificationActivity {
    
    private static final Logger logger = LoggerFactory.getLogger(NotificationActivityImpl.class);
    
    @Override
    public void sendOrderConfirmation(OrderRequest request, ShipmentInfo shipmentInfo) {
        String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
        
        logger.info("Sending order confirmation for order: {}, workflowId: {}", 
                    request.getOrderId(), workflowId);
        
        try {
            // Send email
            sendEmail(
                request.getCustomerEmail(),
                "Order Confirmation - " + request.getOrderId(),
                buildOrderConfirmationEmailBody(request, shipmentInfo)
            );
            
            // Send SMS if phone number provided
            if (request.getCustomerPhone() != null) {
                sendSMS(
                    request.getCustomerPhone(),
                    buildOrderConfirmationSMS(request, shipmentInfo)
                );
            }
            
            logger.info("Order confirmation sent successfully for order: {}", 
                       request.getOrderId());
            
        } catch (Exception e) {
            // Log but don't fail - notifications are best-effort
            logger.error("Failed to send order confirmation for order: {}", 
                        request.getOrderId(), e);
            throw e;
        }
    }
    
    @Override
    public void sendPaymentFailureNotification(OrderRequest request) {
        logger.info("Sending payment failure notification for order: {}", request.getOrderId());
        
        try {
            sendEmail(
                request.getCustomerEmail(),
                "Payment Failed - " + request.getOrderId(),
                buildPaymentFailureEmailBody(request)
            );
            
            logger.info("Payment failure notification sent for order: {}", request.getOrderId());
            
        } catch (Exception e) {
            logger.error("Failed to send payment failure notification for order: {}", 
                        request.getOrderId(), e);
            // Don't rethrow - notification failure is not critical
        }
    }
    
    @Override
    public void sendOutOfStockNotification(OrderRequest request) {
        logger.info("Sending out of stock notification for order: {}", request.getOrderId());
        
        try {
            sendEmail(
                request.getCustomerEmail(),
                "Order Issue - Items Out of Stock",
                buildOutOfStockEmailBody(request)
            );
            
            logger.info("Out of stock notification sent for order: {}", request.getOrderId());
            
        } catch (Exception e) {
            logger.error("Failed to send out of stock notification for order: {}", 
                        request.getOrderId(), e);
        }
    }
    
    @Override
    public void sendShippingFailureNotification(OrderRequest request) {
        logger.info("Sending shipping failure notification for order: {}", request.getOrderId());
        
        try {
            sendEmail(
                request.getCustomerEmail(),
                "Order Issue - Shipping Problem",
                buildShippingFailureEmailBody(request)
            );
            
            logger.info("Shipping failure notification sent for order: {}", request.getOrderId());
            
        } catch (Exception e) {
            logger.error("Failed to send shipping failure notification for order: {}", 
                        request.getOrderId(), e);
        }
    }
    
    /**
     * Simulate email sending.
     * PoC: In production, integrate with SendGrid, Amazon SES, Mailgun, etc.
     */
    private void sendEmail(String to, String subject, String body) {
        // Simulate network latency
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        logger.info("[STUB] Email sent - To: {}, Subject: {}", to, subject);
        logger.debug("[STUB] Email body: {}", body);
    }
    
    /**
     * Simulate SMS sending.
     * PoC: In production, integrate with Twilio, Amazon SNS, etc.
     */
    private void sendSMS(String phoneNumber, String message) {
        // Simulate network latency
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        logger.info("[STUB] SMS sent - To: {}, Message: {}", phoneNumber, message);
    }
    
    /**
     * Build order confirmation email body.
     */
    private String buildOrderConfirmationEmailBody(OrderRequest request, ShipmentInfo shipmentInfo) {
        return String.format("""
            Dear Customer,
            
            Thank you for your order!
            
            Order ID: %s
            Total Amount: $%.2f
            
            Shipping Information:
            Carrier: %s
            Tracking Number: %s
            Estimated Delivery: %s
            
            Track your shipment: https://tracking.example.com/%s
            
            Thank you for shopping with us!
            
            Best regards,
            Order Fulfillment Team
            """,
            request.getOrderId(),
            request.getTotalAmount(),
            shipmentInfo.getCarrier(),
            shipmentInfo.getTrackingNumber(),
            shipmentInfo.getEstimatedDeliveryDate(),
            shipmentInfo.getTrackingNumber()
        );
    }
    
    /**
     * Build order confirmation SMS.
     */
    private String buildOrderConfirmationSMS(OrderRequest request, ShipmentInfo shipmentInfo) {
        return String.format(
            "Your order %s has been shipped via %s. Track: %s",
            request.getOrderId(),
            shipmentInfo.getCarrier(),
            shipmentInfo.getTrackingNumber()
        );
    }
    
    /**
     * Build payment failure email body.
     */
    private String buildPaymentFailureEmailBody(OrderRequest request) {
        return String.format("""
            Dear Customer,
            
            We were unable to process your payment for order %s.
            
            Please update your payment method and try again.
            
            If you have any questions, please contact our support team.
            
            Best regards,
            Order Fulfillment Team
            """,
            request.getOrderId()
        );
    }
    
    /**
     * Build out of stock email body.
     */
    private String buildOutOfStockEmailBody(OrderRequest request) {
        return String.format("""
            Dear Customer,
            
            Unfortunately, one or more items in your order %s are currently out of stock.
            
            Your payment has been refunded.
            
            We apologize for the inconvenience. Please check back later or contact support.
            
            Best regards,
            Order Fulfillment Team
            """,
            request.getOrderId()
        );
    }
    
    /**
     * Build shipping failure email body.
     */
    private String buildShippingFailureEmailBody(OrderRequest request) {
        return String.format("""
            Dear Customer,
            
            We encountered an issue while processing the shipment for order %s.
            
            Your payment has been refunded and inventory has been released.
            
            Please try placing your order again or contact our support team for assistance.
            
            Best regards,
            Order Fulfillment Team
            """,
            request.getOrderId()
        );
    }
}
