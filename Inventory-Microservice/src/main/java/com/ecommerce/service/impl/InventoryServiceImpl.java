package com.ecommerce.service.impl;

import com.ecommerce.dto.request.*;
import com.ecommerce.dto.response.InventoryResponse;
import com.ecommerce.dto.response.PageResponse;
import com.ecommerce.dto.response.StockReservationBatchResponse;
import com.ecommerce.dto.response.StockReservationResponse;
import com.ecommerce.exception.AccessDeniedException;
import com.ecommerce.exception.BadRequestException;
import com.ecommerce.mapper.InventoryMapper;
import com.ecommerce.model.Inventory;
import com.ecommerce.repository.InventoryRepository;
import com.ecommerce.security.UserContext;
import com.ecommerce.service.InventoryService;
import com.ecommerce.service.factory.InventoryFactory;
import com.ecommerce.util.PageRequestUtil;
import com.ecommerce.util.PageResponseUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryFactory inventoryFactory;
    private final InventoryMapper inventoryMapper;

    @Override
    @Transactional
    public InventoryResponse createInventory(InventoryRequest request) {

        Inventory inventory = inventoryFactory.create(request);

        Long userId = UserContext.getCurrentUserId();

        inventory.setCreatedBy(userId);
        inventory.setUpdatedBy(userId);

        Inventory savedInventory =
                inventoryRepository.save(inventory);

        log.info(
                "Inventory created successfully with id: {}",
                savedInventory.getInventoryId()
        );

        return inventoryMapper.toResponse(savedInventory);
    }

    @Override
    public PageResponse<InventoryResponse> getAllInventories(
            Integer page,
            Integer size,
            String sortBy,
            String sortDir) {

        log.info(
                "Fetching inventories. page={}, size={}, sortBy={}, sortDir={}",
                page,
                size,
                sortBy,
                sortDir
        );

        Page<InventoryResponse> result =
                inventoryRepository.findAll(
                                PageRequestUtil.createPageRequest(
                                        page,
                                        size,
                                        sortBy,
                                        sortDir
                                )
                        )
                        .map(inventoryMapper::toResponse);

        log.info(
                "Fetched {} inventories",
                result.getNumberOfElements()
        );

        return PageResponseUtil.from(result);
    }

    @Override
    public InventoryResponse getInventoryById(Long inventoryId) {

        Inventory inventory =
                inventoryFactory.getById(inventoryId);

        log.info(
                "Inventory fetched successfully with id: {}",
                inventoryId
        );

        return inventoryMapper.toResponse(inventory);
    }

    @Override
    public InventoryResponse getInventoryByProductId(Long productId) {

        Inventory inventory =
                inventoryFactory.getByProductId(productId);

        log.info(
                "Inventory fetched successfully for productId: {}",
                productId
        );

        return inventoryMapper.toResponse(inventory);
    }

    @Override
    @Transactional
    public InventoryResponse updateInventory(
            Long inventoryId,
            UpdateInventoryRequest request) {

        Inventory inventory =
                inventoryFactory.getById(inventoryId);

        validateOwnership(inventory);

        inventoryFactory.validateSkuForUpdate(
                inventoryId,
                request.getSku()
        );

        inventoryMapper.updateEntity(
                request,
                inventory
        );

        inventory.setUpdatedBy(
                UserContext.getCurrentUserId()
        );

        Inventory updatedInventory =
                inventoryRepository.save(inventory);

        log.info(
                "Inventory updated successfully with id: {}",
                inventoryId
        );

        return inventoryMapper.toResponse(updatedInventory);
    }

    @Override
    @Transactional
    public InventoryResponse updateStock(
            Long inventoryId,
            UpdateStockRequest request) {

        Inventory inventory =
                inventoryFactory.getById(inventoryId);

        validateOwnership(inventory);

        inventory.setAvailableQuantity(
                request.getQuantity()
        );

        inventory.setUpdatedBy(
                UserContext.getCurrentUserId()
        );

        Inventory updatedInventory =
                inventoryRepository.save(inventory);

        log.info(
                "Stock updated successfully for inventory id: {}",
                inventoryId
        );

        return inventoryMapper.toResponse(updatedInventory);
    }

    @Override
    @Transactional
    public void deleteInventory(Long inventoryId) {

        Inventory inventory =
                inventoryFactory.getById(inventoryId);

        validateOwnership(inventory);

        inventoryRepository.delete(inventory);

        log.info(
                "Inventory deleted successfully with id: {}",
                inventoryId
        );
    }


    @Override
    @Transactional
    public StockReservationResponse reserveStock(
            ReserveStockRequest request) {

        if (request == null ||
                request.getProductId() == null ||
                request.getQuantity() == null ||
                request.getQuantity() <= 0) {

            throw new BadRequestException(
                    "Valid product ID and reservation quantity are required."
            );
        }

        Inventory inventory = inventoryRepository
                .findByProductIdForUpdate(request.getProductId())
                .orElseThrow(() -> new BadRequestException(
                        "Inventory not found for product ID: "
                                + request.getProductId()
                ));

        if (!Boolean.TRUE.equals(inventory.getActive())) {
            throw new BadRequestException(
                    "Inventory is inactive for product ID: "
                            + request.getProductId()
            );
        }

        if (inventory.getAvailableQuantity() < request.getQuantity()) {
            throw new BadRequestException(
                    "Insufficient stock for product ID: "
                            + request.getProductId()
            );
        }

        inventory.setAvailableQuantity(
                inventory.getAvailableQuantity() - request.getQuantity()
        );

        inventory.setReservedQuantity(
                inventory.getReservedQuantity() + request.getQuantity()
        );

        inventory.setUpdatedBy(UserContext.getCurrentUserId());

        Inventory updatedInventory =
                inventoryRepository.save(inventory);

        log.info(
                "Stock reserved successfully. productId={}, quantity={}",
                request.getProductId(),
                request.getQuantity()
        );

        return StockReservationResponse.builder()
                .productId(updatedInventory.getProductId())
                .reservedQuantity(updatedInventory.getReservedQuantity())
                .availableQuantity(updatedInventory.getAvailableQuantity())
                .reservationSuccessful(true)
                .message("Stock reserved successfully")
                .build();
    }


    @Override
    @Transactional
    public StockReservationBatchResponse reserveStockBatch(
            ReserveStockBatchRequest request) {

        // 1. Validate request
        if (request == null ||
                request.getItems() == null ||
                request.getItems().isEmpty()) {

            throw new BadRequestException(
                    "Reservation items cannot be empty."
            );
        }

        // 2. Validate product IDs and quantities
        for (ReserveStockRequest item : request.getItems()) {

            if (item == null ||
                    item.getProductId() == null ||
                    item.getProductId() <= 0 ||
                    item.getQuantity() == null ||
                    item.getQuantity() <= 0) {

                throw new BadRequestException(
                        "Invalid product ID or reservation quantity."
                );
            }
        }

        // 3. Extract product IDs
        List<Long> productIds = request.getItems()
                .stream()
                .map(ReserveStockRequest::getProductId)
                .toList();

        // 4. Prevent duplicate product IDs
        if (productIds.stream().distinct().count() != productIds.size()) {

            throw new BadRequestException(
                    "Duplicate products are not allowed in a reservation."
            );
        }

        // 5. Lock all requested inventory records
        List<Inventory> inventories =
                inventoryRepository.findAllByProductIdInForUpdate(productIds);

        if (inventories.size() != productIds.size()) {

            throw new BadRequestException(
                    "One or more inventory records were not found."
            );
        }

        // 6. Create product-to-inventory lookup
        Map<Long, Inventory> inventoryMap = inventories.stream()
                .collect(Collectors.toMap(
                        Inventory::getProductId,
                        Function.identity()
                ));

        // 7. Validate ALL products before changing stock
        for (ReserveStockRequest item : request.getItems()) {

            Inventory inventory = inventoryMap.get(item.getProductId());

            if (!Boolean.TRUE.equals(inventory.getActive())) {

                throw new BadRequestException(
                        "Inventory is inactive for product ID: "
                                + item.getProductId()
                );
            }

            if (inventory.getAvailableQuantity() < item.getQuantity()) {

                throw new BadRequestException(
                        "Insufficient stock for product ID: "
                                + item.getProductId()
                );
            }
        }

        // 8. Reserve stock for all products
        Long currentUserId = UserContext.getCurrentUserId();

        for (ReserveStockRequest item : request.getItems()) {

            Inventory inventory = inventoryMap.get(item.getProductId());

            inventory.setAvailableQuantity(
                    inventory.getAvailableQuantity() - item.getQuantity()
            );

            inventory.setReservedQuantity(
                    inventory.getReservedQuantity() + item.getQuantity()
            );

            inventory.setUpdatedBy(currentUserId);
        }

        // 9. Save all inventory records
        List<Inventory> updatedInventories =
                inventoryRepository.saveAll(inventories);

        // 10. Build reservation responses
        List<StockReservationResponse> reservations =
                updatedInventories.stream()
                        .map(inventory -> StockReservationResponse.builder()
                                .productId(inventory.getProductId())
                                .reservedQuantity(inventory.getReservedQuantity())
                                .availableQuantity(inventory.getAvailableQuantity())
                                .reservationSuccessful(true)
                                .message("Stock reserved successfully")
                                .build())
                        .toList();

        log.info(
                "Batch stock reservation completed successfully for {} products",
                reservations.size()
        );

        return StockReservationBatchResponse.builder()
                .reservationSuccessful(true)
                .message("All products reserved successfully")
                .reservations(reservations)
                .build();
    }



    private void validateOwnership(Inventory inventory) {

        Long currentUserId =
                UserContext.getCurrentUserId();

        if (!currentUserId.equals(inventory.getCreatedBy())) {
            throw new AccessDeniedException(
                    "You are not authorized to modify this inventory"
            );
        }
    }
}