package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.*;
import com.example.orderfulfillment.repository.ShipmentRepository;
import io.temporal.activity.Activity;
import io.temporal.spring.boot.ActivityImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Implementation of ShippingActivity integrating with 3PL API.
 * 
 * ** PoC IMPLEMENTATION **
 * 3PL API calls are STUBBED for demonstration purposes.
 * In production, integrate with real shipping providers (FedEx, UPS, DHL, ShipStation, etc.)
 * 
 * This implementation demonstrates:
 * - Integration pattern for external shipping APIs
 * - Idempotent shipment creation
 * - Activity heartbeats for long-running operations
 * - Proper error handling and retry logic
 * 
 * TO SIMULATE FAILURES:
 * - Set environment variable: SHIPPING_FAILURE_RATE=0.1 (for 10% failures)
 */
@Component
@ActivityImpl(workers = "order-fulfillment-queue")
public class ShippingActivityImpl implements ShippingActivity {
    
    private static final Logger logger = LoggerFactory.getLogger(ShippingActivityImpl.class);
    
    private final ShipmentRepository shipmentRepository;
    
    // PoC: Configurable failure rate for testing
    private final double failureRate;
    
    public ShippingActivityImpl(ShipmentRepository shipmentRepository,
                               @org.springframework.beans.factory.annotation.Value("${poc.shipping.failure-rate:0.02}") double failureRate) {
        this.shipmentRepository = shipmentRepository;
        this.failureRate = failureRate;
        logger.info("ShippingActivityImpl initialized with failure rate: {}%", failureRate * 100);
    }
    
    @Override
    @Transactional
    public ShipmentInfo createShipment(OrderRequest request, InventoryResult inventoryResult) {
        String activityId = Activity.getExecutionContext().getInfo().getActivityId();
        String workflowId = Activity.getExecutionContext().getInfo().getWorkflowId();
        
        logger.info("Creating shipment for order: {}, workflowId: {}", 
                    request.getOrderId(), workflowId);
        
        // Check if shipment already exists (idempotency)
        String idempotencyKey = "shipment-" + request.getOrderId();
        ShipmentRecord existingShipment = shipmentRepository
            .findByIdempotencyKey(idempotencyKey);
        
        if (existingShipment != null && !"CANCELLED".equals(existingShipment.getStatus())) {
            logger.info("Shipment already created for order: {}, returning cached result", 
                       request.getOrderId());
            return existingShipment.toShipmentInfo();
        }
        
        try {
            // Heartbeat to indicate activity is alive
            Activity.getExecutionContext().heartbeat("Preparing shipment request");
            
            // Call 3PL API to create shipment
            logger.info("Calling 3PL API to create shipment for order: {}", request.getOrderId());
            ThreePLResponse response = call3PLApi(request);
            
            // Heartbeat after API call
            Activity.getExecutionContext().heartbeat("Shipment created, processing response");
            
            // Save shipment record
            ShipmentRecord shipmentRecord = new ShipmentRecord();
            shipmentRecord.setIdempotencyKey(idempotencyKey);
            shipmentRecord.setOrderId(request.getOrderId());
            shipmentRecord.setTrackingNumber(response.getTrackingNumber());
            shipmentRecord.setCarrier(response.getCarrier());
            shipmentRecord.setEstimatedDeliveryDate(response.getEstimatedDeliveryDate());
            shipmentRecord.setShippingLabel(response.getShippingLabel());
            shipmentRecord.setStatus("CREATED");
            shipmentRecord.setCreatedAt(LocalDateTime.now());
            
            shipmentRepository.save(shipmentRecord);
            
            logger.info("Shipment created successfully for order: {}, trackingNumber: {}", 
                       request.getOrderId(), response.getTrackingNumber());
            
            return new ShipmentInfo(
                response.getTrackingNumber(),
                response.getCarrier(),
                response.getEstimatedDeliveryDate(),
                response.getShippingLabel()
            );
            
        } catch (Exception e) {
            logger.error("Error creating shipment for order: {}", request.getOrderId(), e);
            throw new RuntimeException("Shipping API error: " + e.getMessage(), e);
        }
    }
    
    @Override
    @Transactional
    public void cancelShipment(String trackingNumber) {
        logger.info("Canceling shipment with tracking number: {}", trackingNumber);
        
        // Find the shipment
        ShipmentRecord shipment = shipmentRepository.findByTrackingNumber(trackingNumber);
        
        if (shipment == null) {
            logger.error("Shipment not found: {}", trackingNumber);
            throw new IllegalArgumentException("Shipment not found: " + trackingNumber);
        }
        
        // Check if already cancelled (idempotency)
        if ("CANCELLED".equals(shipment.getStatus())) {
            logger.info("Shipment already cancelled: {}", trackingNumber);
            return;
        }
        
        try {
            // Call 3PL API to cancel shipment
            call3PLCancelApi(trackingNumber);
            
            // Update shipment record
            shipment.setStatus("CANCELLED");
            shipment.setCancelledAt(LocalDateTime.now());
            shipmentRepository.save(shipment);
            
            logger.info("Shipment cancelled successfully: {}", trackingNumber);
            
        } catch (Exception e) {
            logger.error("Error canceling shipment: {}", trackingNumber, e);
            throw new RuntimeException("Shipping cancellation error: " + e.getMessage(), e);
        }
    }
    
    /**
     * Simulate 3PL API call to create shipment.
     * PoC: In production, replace with actual 3PL integration (FedEx, UPS, ShipStation, etc.)
     */
    private ThreePLResponse call3PLApi(OrderRequest request) {
        // Simulate network latency and processing time
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // PoC: Use configurable failure rate
        if (Math.random() < failureRate) {
            logger.error("[STUB] 3PL API temporarily unavailable - simulated failure");
            throw new RuntimeException("[STUB] 3PL API temporarily unavailable");
        }
        
        // Generate mock shipment details
        String carrier = selectCarrier(request);
        String trackingNumber = generateTrackingNumber(carrier);
        LocalDateTime estimatedDelivery = LocalDateTime.now().plusDays(
            "STANDARD".equals(request.getShippingMethod()) ? 5 : 2
        );
        String shippingLabel = "https://3pl-api.example.com/labels/" + trackingNumber + ".pdf";
        
        logger.info("[STUB] 3PL Shipment Created - Carrier: {}, Tracking: {}, ETA: {}",
                   carrier, trackingNumber, estimatedDelivery);
        
        return new ThreePLResponse(
            trackingNumber,
            carrier,
            estimatedDelivery,
            shippingLabel
        );
    }
    
    /**
     * Simulate 3PL API call to cancel shipment.
     */
    private void call3PLCancelApi(String trackingNumber) {
        // Simulate network latency
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        logger.info("Called 3PL cancel API for tracking: {}", trackingNumber);
    }
    
    /**
     * Select carrier based on shipping method.
     */
    private String selectCarrier(OrderRequest request) {
        return switch (request.getShippingMethod()) {
            case "EXPRESS" -> "FedEx";
            case "OVERNIGHT" -> "UPS";
            default -> "USPS";
        };
    }
    
    /**
     * Generate mock tracking number.
     */
    private String generateTrackingNumber(String carrier) {
        String prefix = switch (carrier) {
            case "FedEx" -> "FX";
            case "UPS" -> "1Z";
            case "USPS" -> "US";
            default -> "TN";
        };
        
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
    
    /**
     * Internal class to represent 3PL API response.
     */
    private static class ThreePLResponse {
        private final String trackingNumber;
        private final String carrier;
        private final LocalDateTime estimatedDeliveryDate;
        private final String shippingLabel;
        
        public ThreePLResponse(String trackingNumber, String carrier, 
                              LocalDateTime estimatedDeliveryDate, String shippingLabel) {
            this.trackingNumber = trackingNumber;
            this.carrier = carrier;
            this.estimatedDeliveryDate = estimatedDeliveryDate;
            this.shippingLabel = shippingLabel;
        }
        
        public String getTrackingNumber() { return trackingNumber; }
        public String getCarrier() { return carrier; }
        public LocalDateTime getEstimatedDeliveryDate() { return estimatedDeliveryDate; }
        public String getShippingLabel() { return shippingLabel; }
    }
}
