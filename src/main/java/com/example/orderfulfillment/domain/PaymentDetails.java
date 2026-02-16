package com.example.orderfulfillment.domain;

/**
 * Payment details for processing.
 */
public class PaymentDetails {
    
    private String paymentMethod; // CREDIT_CARD, PAYPAL, etc.
    private String token; // Payment token from frontend
    
    public PaymentDetails() {}
    
    public PaymentDetails(String paymentMethod, String token) {
        this.paymentMethod = paymentMethod;
        this.token = token;
    }
    
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
}
