package com.example.orderfulfillment.domain;

/**
 * Represents a reserved inventory item.
 */
public class ReservedItem {
    
    private Long inventoryItemId;
    private String sku;
    private int quantity;
    private String productName;
    
    public ReservedItem() {}
    
    public ReservedItem(Long inventoryItemId, String sku, int quantity, String productName) {
        this.inventoryItemId = inventoryItemId;
        this.sku = sku;
        this.quantity = quantity;
        this.productName = productName;
    }
    
    public Long getInventoryItemId() { return inventoryItemId; }
    public void setInventoryItemId(Long inventoryItemId) { 
        this.inventoryItemId = inventoryItemId; 
    }
    
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
}
