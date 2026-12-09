package com.ecommerce.client.inventory;

import com.ecommerce.dto.request.ReserveStockBatchRequest;
import com.ecommerce.dto.response.StockReservationBatchResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "inventory-service"
)
public interface InventoryClient {

    @PostMapping("/api/v1/inventories/reserve/batch")
    StockReservationBatchResponse reserveStockBatch(
            @RequestBody ReserveStockBatchRequest request
    );
}