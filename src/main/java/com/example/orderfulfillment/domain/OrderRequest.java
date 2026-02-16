package com.example.orderfulfillment.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request object for order fulfillment workflow.
 * Contains all necessary information to process an order.
 */
public class OrderRequest {
    
    private String orderId;
    private String customerId;
    private String customerEmail;
    private String customerPhone;
    private List<OrderItem> items;
    private BigDecimal totalAmount;
    private String shippingMethod; // STANDARD, EXPRESS, OVERNIGHT
    private ShippingAddress shippingAddress;
    private PaymentDetails paymentDetails;
    
    public OrderRequest() {}
    
    public OrderRequest(String orderId, String customerId, String customerEmail,
                       String customerPhone, List<OrderItem> items, BigDecimal totalAmount,
                       String shippingMethod, ShippingAddress shippingAddress,
                       PaymentDetails paymentDetails) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.customerEmail = customerEmail;
        this.customerPhone = customerPhone;
        this.items = items;
        this.totalAmount = totalAmount;
        this.shippingMethod = shippingMethod;
        this.shippingAddress = shippingAddress;
        this.paymentDetails = paymentDetails;
    }
    
    // Getters and Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    
    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }
    
    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }
    
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    
    public String getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(String shippingMethod) { this.shippingMethod = shippingMethod; }
    
    public ShippingAddress getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(ShippingAddress shippingAddress) { 
        this.shippingAddress = shippingAddress; 
    }
    
    public PaymentDetails getPaymentDetails() { return paymentDetails; }
    public void setPaymentDetails(PaymentDetails paymentDetails) { 
        this.paymentDetails = paymentDetails; 
    }
}
