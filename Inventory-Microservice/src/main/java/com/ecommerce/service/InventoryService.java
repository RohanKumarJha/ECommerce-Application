package com.ecommerce.service;

import com.ecommerce.dto.request.*;
import com.ecommerce.dto.response.InventoryResponse;
import com.ecommerce.dto.response.PageResponse;
import com.ecommerce.dto.response.StockReservationBatchResponse;
import com.ecommerce.dto.response.StockReservationResponse;

public interface InventoryService {

    InventoryResponse createInventory(InventoryRequest request);

    PageResponse<InventoryResponse> getAllInventories(
            Integer page,
            Integer size,
            String sortBy,
            String sortDir
    );

    InventoryResponse getInventoryById(Long inventoryId);

    InventoryResponse getInventoryByProductId(Long productId);

    InventoryResponse updateInventory(
            Long inventoryId,
            UpdateInventoryRequest request
    );

    InventoryResponse updateStock(
            Long inventoryId,
            UpdateStockRequest request
    );

    void deleteInventory(Long inventoryId);

    StockReservationResponse reserveStock(ReserveStockRequest request);

    StockReservationBatchResponse reserveStockBatch(
            ReserveStockBatchRequest request
    );
}