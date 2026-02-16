package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.ShipmentInfo;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

/**
 * Activity interface for customer notification operations.
 * 
 * This activity handles:
 * - Sending order confirmation emails/SMS
 * - Sending failure notifications
 * - Sending shipping updates
 */
@ActivityInterface
public interface NotificationActivity {
    
    /**
     * Send order confirmation notification to customer.
     * 
     * @param request Order request containing customer contact info
     * @param shipmentInfo Shipment details for tracking
     */
    @ActivityMethod
    void sendOrderConfirmation(OrderRequest request, ShipmentInfo shipmentInfo);
    
    /**
     * Send payment failure notification to customer.
     * 
     * @param request Order request containing customer contact info
     */
    @ActivityMethod
    void sendPaymentFailureNotification(OrderRequest request);
    
    /**
     * Send out of stock notification to customer.
     * 
     * @param request Order request containing customer contact info
     */
    @ActivityMethod
    void sendOutOfStockNotification(OrderRequest request);
    
    /**
     * Send shipping failure notification to customer.
     * 
     * @param request Order request containing customer contact info
     */
    @ActivityMethod
    void sendShippingFailureNotification(OrderRequest request);
}
