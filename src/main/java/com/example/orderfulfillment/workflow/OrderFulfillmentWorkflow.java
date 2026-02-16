package com.example.orderfulfillment.workflow;

import com.example.orderfulfillment.domain.OrderRequest;
import com.example.orderfulfillment.domain.OrderResult;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

/**
 * Workflow interface for order fulfillment process.
 * This workflow orchestrates the complete order fulfillment lifecycle including
 * payment processing, inventory management, shipping, and customer notification.
 * 
 * The workflow implements the Saga pattern for distributed transaction management,
 * ensuring data consistency across multiple microservices through compensation logic.
 */
@WorkflowInterface
public interface OrderFulfillmentWorkflow {
    
    /**
     * Main workflow method that processes an order from start to finish.
     * 
     * Workflow Steps:
     * 1. Process payment through external payment gateway
     * 2. Check and reserve inventory in the database
     * 3. Create shipment via 3PL API
     * 4. Send order confirmation to customer
     * 
     * Error Handling:
     * - If payment fails: Return failure result immediately
     * - If inventory check fails: Compensate by refunding payment
     * - If shipping fails: Compensate by releasing inventory and refunding payment
     * 
     * @param request Order details including customer info, items, and payment details
     * @return OrderResult containing the outcome of the order processing
     */
    @WorkflowMethod
    OrderResult processOrder(OrderRequest request);
    
    /**
     * Query method to get the current status of the order.
     * This is a read-only operation that doesn't modify workflow state.
     * 
     * @return Current order status
     */
    @io.temporal.workflow.QueryMethod
    String getOrderStatus();
    
    /**
     * Signal method to cancel an in-progress order.
     * This allows external systems to request order cancellation.
     * The workflow will attempt to cancel and compensate any completed steps.
     * 
     * @param reason Reason for cancellation
     */
    @io.temporal.workflow.SignalMethod
    void cancelOrder(String reason);
}
