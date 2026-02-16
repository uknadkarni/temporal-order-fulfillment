package com.example.orderfulfillment.activity;

import com.example.orderfulfillment.domain.InventoryResult;
import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.ShipmentInfo;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

/**
 * Activity interface for shipping operations.
 * 
 * This activity handles:
 * - Creating shipments via 3PL (Third-Party Logistics) API
 * - Generating tracking numbers
 * - Canceling shipments for failed orders
 */
@ActivityInterface
public interface ShippingActivity {
    
    /**
     * Create a shipment for an order via 3PL API.
     * 
     * This method integrates with external shipping providers (FedEx, UPS, DHL, etc.)
     * to create a shipment and obtain tracking information.
     * 
     * @param request Order request containing shipping address
     * @param inventoryResult Inventory reservation details
     * @return ShipmentInfo with tracking number and carrier details
     */
    @ActivityMethod
    ShipmentInfo createShipment(OrderRequest request, InventoryResult inventoryResult);
    
    /**
     * Cancel a previously created shipment.
     * 
     * This is a compensating transaction, though it's rarely needed as
     * shipping is typically the last step before completion.
     * 
     * @param trackingNumber The tracking number of the shipment to cancel
     */
    @ActivityMethod
    void cancelShipment(String trackingNumber);
}
