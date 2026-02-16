package com.example.orderfulfillment.domain;

import java.util.List;

/**
 * Result of inventory check and reservation activity.
 */
public class InventoryResult {
    
    private String reservationId;
    private List<ReservedItem> reservedItems;
    
    public InventoryResult() {}
    
    public InventoryResult(String reservationId, List<ReservedItem> reservedItems) {
        this.reservationId = reservationId;
        this.reservedItems = reservedItems;
    }
    
    public String getReservationId() { return reservationId; }
    public void setReservationId(String reservationId) { this.reservationId = reservationId; }
    
    public List<ReservedItem> getReservedItems() { return reservedItems; }
    public void setReservedItems(List<ReservedItem> reservedItems) { 
        this.reservedItems = reservedItems; 
    }
}
