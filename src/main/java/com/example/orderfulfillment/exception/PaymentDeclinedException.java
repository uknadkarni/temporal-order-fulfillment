package com.example.orderfulfillment.exception;

/**
 * Exception thrown when payment is declined.
 * This is a non-retryable error.
 */
public class PaymentDeclinedException extends RuntimeException {
    
    public PaymentDeclinedException(String message) {
        super(message);
    }
    
    public PaymentDeclinedException(String message, Throwable cause) {
        super(message, cause);
    }
}
