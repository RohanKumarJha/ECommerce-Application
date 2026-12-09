package com.ecommerce.controller;

import com.ecommerce.dto.request.*;
import com.ecommerce.dto.response.InventoryResponse;
import com.ecommerce.dto.response.PageResponse;
import com.ecommerce.dto.response.StockReservationBatchResponse;
import com.ecommerce.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ecommerce.dto.response.StockReservationResponse;

@Slf4j
@RestController
@RequestMapping("/api/v1/inventories")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @PostMapping
    public ResponseEntity<InventoryResponse> createInventory(
            @Valid @RequestBody InventoryRequest request) {

        log.info(
                "Create Inventory API called for productId: {}",
                request.getProductId()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventoryService.createInventory(request));
    }

    @GetMapping
    public ResponseEntity<PageResponse<InventoryResponse>> getAllInventories(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir) {

        log.info("Get All Inventories API called");

        return ResponseEntity.ok(
                inventoryService.getAllInventories(
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }

    @GetMapping("/{inventoryId}")
    public ResponseEntity<InventoryResponse> getInventoryById(
            @PathVariable Long inventoryId) {

        log.info(
                "Get Inventory API called for inventoryId: {}",
                inventoryId
        );

        return ResponseEntity.ok(
                inventoryService.getInventoryById(inventoryId)
        );
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<InventoryResponse> getInventoryByProductId(
            @PathVariable Long productId) {

        log.info(
                "Get Inventory API called for productId: {}",
                productId
        );

        return ResponseEntity.ok(
                inventoryService.getInventoryByProductId(productId)
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @PutMapping("/{inventoryId}")
    public ResponseEntity<InventoryResponse> updateInventory(
            @PathVariable Long inventoryId,
            @Valid @RequestBody UpdateInventoryRequest request) {

        log.info(
                "Update Inventory API called for inventoryId: {}",
                inventoryId
        );

        return ResponseEntity.ok(
                inventoryService.updateInventory(
                        inventoryId,
                        request
                )
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @PatchMapping("/{inventoryId}/stock")
    public ResponseEntity<InventoryResponse> updateStock(
            @PathVariable Long inventoryId,
            @Valid @RequestBody UpdateStockRequest request) {

        log.info(
                "Update Stock API called for inventoryId: {}",
                inventoryId
        );

        return ResponseEntity.ok(
                inventoryService.updateStock(
                        inventoryId,
                        request
                )
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @DeleteMapping("/{inventoryId}")
    public ResponseEntity<Void> deleteInventory(
            @PathVariable Long inventoryId) {

        log.info(
                "Delete Inventory API called for inventoryId: {}",
                inventoryId
        );

        inventoryService.deleteInventory(inventoryId);

        return ResponseEntity.noContent().build();
    }


    @PostMapping("/reserve")
    public ResponseEntity<StockReservationResponse> reserveStock(
            @Valid @RequestBody ReserveStockRequest request) {

        log.info(
                "Reserve Stock API called for productId: {}, quantity: {}",
                request.getProductId(),
                request.getQuantity()
        );

        return ResponseEntity.ok(
                inventoryService.reserveStock(request)
        );
    }

    @PostMapping("/reserve/batch")
    public ResponseEntity<StockReservationBatchResponse> reserveStockBatch(
            @Valid @RequestBody ReserveStockBatchRequest request) {

        log.info(
                "Batch Stock Reservation API called for {} products",
                request.getItems().size()
        );

        return ResponseEntity.ok(
                inventoryService.reserveStockBatch(request)
        );
    }

}