package com.example.orderfulfillment.domain;

/**
 * Result of the order fulfillment workflow.
 */
public class OrderResult {
    
    private String orderId;
    private String status; // COMPLETED, PAYMENT_FAILED, INSUFFICIENT_STOCK, SHIPPING_FAILED, CANCELLED
    private PaymentResult paymentResult;
    private InventoryResult inventoryResult;
    private ShipmentInfo shipmentInfo;
    private String failureReason;
    
    public OrderResult() {}
    
    public static OrderResult success(String orderId, PaymentResult paymentResult,
                                     InventoryResult inventoryResult, ShipmentInfo shipmentInfo) {
        OrderResult result = new OrderResult();
        result.orderId = orderId;
        result.status = "COMPLETED";
        result.paymentResult = paymentResult;
        result.inventoryResult = inventoryResult;
        result.shipmentInfo = shipmentInfo;
        return result;
    }
    
    public static OrderResult paymentFailed(String orderId, String reason) {
        OrderResult result = new OrderResult();
        result.orderId = orderId;
        result.status = "PAYMENT_FAILED";
        result.failureReason = reason;
        return result;
    }
    
    public static OrderResult insufficientStock(String orderId, String reason) {
        OrderResult result = new OrderResult();
        result.orderId = orderId;
        result.status = "INSUFFICIENT_STOCK";
        result.failureReason = reason;
        return result;
    }
    
    public static OrderResult shippingFailed(String orderId, String reason) {
        OrderResult result = new OrderResult();
        result.orderId = orderId;
        result.status = "SHIPPING_FAILED";
        result.failureReason = reason;
        return result;
    }
    
    public static OrderResult cancelled(String orderId, String reason) {
        OrderResult result = new OrderResult();
        result.orderId = orderId;
        result.status = "CANCELLED";
        result.failureReason = reason;
        return result;
    }
    
    // Getters and Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    
    public PaymentResult getPaymentResult() { return paymentResult; }
    public void setPaymentResult(PaymentResult paymentResult) { 
        this.paymentResult = paymentResult; 
    }
    
    public InventoryResult getInventoryResult() { return inventoryResult; }
    public void setInventoryResult(InventoryResult inventoryResult) { 
        this.inventoryResult = inventoryResult; 
    }
    
    public ShipmentInfo getShipmentInfo() { return shipmentInfo; }
    public void setShipmentInfo(ShipmentInfo shipmentInfo) { this.shipmentInfo = shipmentInfo; }
    
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}
