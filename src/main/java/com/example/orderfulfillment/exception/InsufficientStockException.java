package com.example.orderfulfillment.exception;

/**
 * Exception thrown when inventory is insufficient to fulfill an order.
 * This is a non-retryable error.
 */
public class InsufficientStockException extends RuntimeException {
    
    public InsufficientStockException(String message) {
        super(message);
    }
    
    public InsufficientStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
