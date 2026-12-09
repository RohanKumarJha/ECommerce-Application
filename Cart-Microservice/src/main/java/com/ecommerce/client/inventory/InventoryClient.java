
package com.ecommerce.client.inventory;

import com.ecommerce.config.FeignClientConfig;
import com.ecommerce.dto.response.InventoryResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "inventory-service",
        configuration = FeignClientConfig.class
)
public interface InventoryClient {

    @GetMapping("/api/v1/inventories/product/{productId}")
    InventoryResponse getInventoryByProductId(
            @PathVariable("productId") Long productId
    );
}
