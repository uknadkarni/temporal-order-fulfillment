package com.example.orderfulfillment.domain;

import java.math.BigDecimal;

/**
 * Represents an item in an order.
 */
public class OrderItem {
    
    private String sku;
    private String productName;
    private int quantity;
    private BigDecimal price;
    
    public OrderItem() {}
    
    public OrderItem(String sku, String productName, int quantity, BigDecimal price) {
        this.sku = sku;
        this.productName = productName;
        this.quantity = quantity;
        this.price = price;
    }
    
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
