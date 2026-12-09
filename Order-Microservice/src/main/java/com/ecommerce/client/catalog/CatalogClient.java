
package com.ecommerce.client.catalog;

import com.ecommerce.client.catalog.response.ProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "catalog-service")
public interface CatalogClient {

    @GetMapping("/api/v1/products/{productId}")
    ProductResponse getProductById(
            @PathVariable("productId") Long productId
    );
}
