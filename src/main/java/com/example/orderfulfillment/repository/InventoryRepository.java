package com.example.orderfulfillment.repository;

import com.example.orderfulfillment.domain.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for InventoryItem entities.
 * Uses pessimistic locking to prevent race conditions during inventory updates.
 */
@Repository
public interface InventoryRepository extends JpaRepository<InventoryItem, Long> {
    
    /**
     * Find inventory item by SKU with pessimistic write lock.
     * This prevents other transactions from reading or writing the same row
     * until this transaction completes.
     * 
     * @param sku Product SKU
     * @return Optional containing the inventory item if found
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItem i WHERE i.sku = :sku")
    Optional<InventoryItem> findBySkuWithLock(@Param("sku") String sku);
    
    /**
     * Find inventory item by SKU without locking (for read-only queries).
     * 
     * @param sku Product SKU
     * @return Optional containing the inventory item if found
     */
    Optional<InventoryItem> findBySku(String sku);
}
