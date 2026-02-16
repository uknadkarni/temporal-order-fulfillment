package com.example.orderfulfillment.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * JPA Entity for shipment records.
 */
@Entity
@Table(name = "shipment_records", indexes = {
    @Index(name = "idx_tracking_number", columnList = "tracking_number", unique = true),
    @Index(name = "idx_idempotency_key_shipment", columnList = "idempotency_key", unique = true),
    @Index(name = "idx_order_id_shipment", columnList = "order_id")
})
public class ShipmentRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;
    
    @Column(name = "order_id", nullable = false, length = 100)
    private String orderId;
    
    @Column(name = "tracking_number", nullable = false, unique = true, length = 100)
    private String trackingNumber;
    
    @Column(nullable = false, length = 50)
    private String carrier;
    
    @Column(name = "estimated_delivery_date")
    private LocalDateTime estimatedDeliveryDate;
    
    @Column(name = "shipping_label", length = 500)
    private String shippingLabel;
    
    @Column(nullable = false, length = 20)
    private String status; // CREATED, CANCELLED
    
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;
    
    public ShipmentInfo toShipmentInfo() {
        return new ShipmentInfo(trackingNumber, carrier, estimatedDeliveryDate, shippingLabel);
    }
    
    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    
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
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
}
