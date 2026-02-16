package com.example.orderfulfillment.domain;

import java.math.BigDecimal;

/**
 * Result of payment processing activity.
 */
public class PaymentResult {
    
    private String paymentId;
    private BigDecimal amount;
    private String status;
    private String transactionId;
    
    public PaymentResult() {}
    
    public PaymentResult(String paymentId, BigDecimal amount, String status, String transactionId) {
        this.paymentId = paymentId;
        this.amount = amount;
        this.status = status;
        this.transactionId = transactionId;
    }
    
    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }
    
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
}
