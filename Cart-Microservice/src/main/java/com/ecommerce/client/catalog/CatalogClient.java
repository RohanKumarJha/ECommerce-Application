package com.ecommerce.client.catalog;

import com.ecommerce.client.product.ProductResponse;
import com.ecommerce.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "catalog-service", configuration = FeignClientConfig.class)
public interface CatalogClient {

    @GetMapping("/api/v1/products/{productId}")
    ProductResponse getProductById(Long productId);
}