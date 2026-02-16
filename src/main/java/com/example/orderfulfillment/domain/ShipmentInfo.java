package com.example.orderfulfillment.domain;

import java.time.LocalDateTime;

/**
 * Shipment information from 3PL.
 */
public class ShipmentInfo {
    
    private String trackingNumber;
    private String carrier;
    private LocalDateTime estimatedDeliveryDate;
    private String shippingLabel;
    
    public ShipmentInfo() {}
    
    public ShipmentInfo(String trackingNumber, String carrier, 
                       LocalDateTime estimatedDeliveryDate, String shippingLabel) {
        this.trackingNumber = trackingNumber;
        this.carrier = carrier;
        this.estimatedDeliveryDate = estimatedDeliveryDate;
        this.shippingLabel = shippingLabel;
    }
    
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
    
    public String getCarrier() { return carrier; }
    public void setCarrier(String carrier) { this.carrier = carrier; }
    
    public LocalDateTime getEstimatedDeliveryDate() { return estimatedDeliveryDate; }
    public void setEstimatedDeliveryDate(LocalDateTime estimatedDeliveryDate) { 
        this.estimatedDeliveryDate = estimatedDeliveryDate; 
    }
    
    public String getShippingLabel() { return shippingLabel; }
    public void setShippingLabel(String shippingLabel) { this.shippingLabel = shippingLabel; }
}
