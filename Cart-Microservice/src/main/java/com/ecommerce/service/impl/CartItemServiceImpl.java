
package com.ecommerce.service.impl;

import com.ecommerce.client.inventory.InventoryClient;
import com.ecommerce.dto.request.CartItemRequest;
import com.ecommerce.dto.request.UpdateCartItemQuantityRequest;
import com.ecommerce.dto.response.CartItemResponse;
import com.ecommerce.dto.response.InventoryResponse;
import com.ecommerce.exception.AccessDeniedException;
import com.ecommerce.exception.BadRequestException;
import com.ecommerce.mapper.CartItemMapper;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.security.UserContext;
import com.ecommerce.service.CartItemService;
import com.ecommerce.service.factory.CartItemFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

@Service
@RequiredArgsConstructor
@Slf4j
public class CartItemServiceImpl implements CartItemService {

    private final CartRepository cartRepository;
    private final CartItemFactory cartItemFactory;
    private final CartItemMapper cartItemMapper;
    private final InventoryClient inventoryClient;

    @Override
    public CartItemResponse addItem(CartItemRequest request) {

        Cart cart = cartItemFactory.getCartById(request.getCartId());

        validateCartOwnership(cart);

        CartItem existingCartItem = cart.getCartItems()
                .stream()
                .filter(item ->
                        item.getProductId().equals(request.getProductId()))
                .findFirst()
                .orElse(null);

        int currentQuantity = existingCartItem == null
                ? 0
                : existingCartItem.getQuantity();

        int requestedTotalQuantity = Math.addExact(
                currentQuantity,
                request.getQuantity()
        );

        validateStockAvailability(
                request.getProductId(),
                requestedTotalQuantity
        );

        CartItem cartItem;

        if (existingCartItem != null) {

            cartItem = existingCartItem;

            cartItem.setQuantity(requestedTotalQuantity);

            cartItem.setLineTotal(
                    cartItem.getSpecialPriceSnapshot()
                            .multiply(
                                    BigDecimal.valueOf(
                                            cartItem.getQuantity()
                                    )
                            )
            );

        } else {

            cartItem = cartItemFactory.createCartItem(
                    cart,
                    request
            );

            cart.getCartItems().add(cartItem);
        }

        recalculateCart(cart);

        cartRepository.save(cart);

        log.info(
                "Cart item added successfully. Cart ID: {}, Product ID: {}, Quantity: {}",
                cart.getCartId(),
                request.getProductId(),
                cartItem.getQuantity()
        );

        return cartItemMapper.toResponse(cartItem);
    }

    @Override
    public List<CartItemResponse> getItemsByCart(Long cartId) {

        Cart cart = cartItemFactory.getCartById(cartId);

        validateCartOwnership(cart);

        List<CartItem> cartItems =
                new ArrayList<>(cart.getCartItems());

        log.info(
                "Fetched {} cart items for cart ID: {}",
                cartItems.size(),
                cartId
        );

        return cartItems.stream()
                .map(cartItemMapper::toResponse)
                .toList();
    }

    @Override
    public CartItemResponse getItemById(Long cartItemId) {

        CartItemWithCart result = findCartItemWithCart(cartItemId);

        validateCartOwnership(result.cart());

        log.info(
                "Cart item fetched successfully with ID: {}",
                cartItemId
        );

        return cartItemMapper.toResponse(result.cartItem());
    }

    @Override
    public CartItemResponse updateQuantity(
            Long cartItemId,
            UpdateCartItemQuantityRequest request) {

        CartItemWithCart result = findCartItemWithCart(cartItemId);

        Cart cart = result.cart();
        CartItem cartItem = result.cartItem();

        validateCartOwnership(cart);

        int newQuantity = request.getQuantity();

        validateStockAvailability(
                cartItem.getProductId(),
                newQuantity
        );

        int oldQuantity = cartItem.getQuantity();

        cartItem.setQuantity(newQuantity);

        cartItem.setLineTotal(
                cartItem.getSpecialPriceSnapshot()
                        .multiply(
                                BigDecimal.valueOf(newQuantity)
                        )
        );

        recalculateCart(cart);

        cartRepository.save(cart);

        log.info(
                "Cart item quantity updated successfully. Cart Item ID: {}, Old Quantity: {}, New Quantity: {}",
                cartItemId,
                oldQuantity,
                newQuantity
        );

        return cartItemMapper.toResponse(cartItem);
    }

    @Override
    public void removeItem(Long cartItemId) {

        CartItemWithCart result = findCartItemWithCart(cartItemId);

        Cart cart = result.cart();
        CartItem cartItem = result.cartItem();

        validateCartOwnership(cart);

        cart.getCartItems().remove(cartItem);

        log.info(
                "Cart item deleted successfully with ID: {}",
                cartItemId
        );

        recalculateCart(cart);

        cartRepository.save(cart);

        log.info(
                "Cart updated successfully after item removal. Cart ID: {}",
                cart.getCartId()
        );
    }

    // ************************ Helper Methods *******************************

    private void validateStockAvailability(
            Long productId,
            int requestedQuantity) {

        InventoryResponse inventory =
                inventoryClient.getInventoryByProductId(productId);

        if (inventory == null) {

            throw new BadRequestException(
                    "Inventory information is unavailable for product ID: "
                            + productId
            );
        }

        if (!Boolean.TRUE.equals(inventory.getActive())) {

            throw new BadRequestException(
                    "Product is currently unavailable"
            );
        }

        if (inventory.getAvailableQuantity() == null ||
                inventory.getAvailableQuantity() < requestedQuantity) {

            throw new BadRequestException(
                    "Insufficient stock for product ID: " + productId
                            + ". Available quantity: "
                            + inventory.getAvailableQuantity()
                            + ", Requested quantity: "
                            + requestedQuantity
            );
        }

        log.info(
                "Stock availability verified. Product ID: {}, Available: {}, Requested: {}",
                productId,
                inventory.getAvailableQuantity(),
                requestedQuantity
        );
    }

    private void validateCartOwnership(Cart cart) {

        Long currentUserId = UserContext.getCurrentUserId();

        if (!cart.getUserId().equals(currentUserId)) {

            log.warn(
                    "Unauthorized cart access. Cart ID: {}, Owner ID: {}, Current User ID: {}",
                    cart.getCartId(),
                    cart.getUserId(),
                    currentUserId
            );

            throw new AccessDeniedException(
                    "You are not authorized to access this cart"
            );
        }
    }

    private void recalculateCart(Cart cart) {

        List<CartItem> cartItems =
                new ArrayList<>(cart.getCartItems());

        int totalItems = cartItems.size();

        int totalQuantity = cartItems.stream()
                .mapToInt(CartItem::getQuantity)
                .sum();

        BigDecimal totalAmount = cartItems.stream()
                .map(item ->
                        item.getPriceSnapshot()
                                .multiply(
                                        BigDecimal.valueOf(
                                                item.getQuantity()
                                        )
                                )
                )
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal grandTotal = cartItems.stream()
                .map(CartItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDiscount =
                totalAmount.subtract(grandTotal);

        cart.setTotalItems(totalItems);
        cart.setTotalQuantity(totalQuantity);
        cart.setTotalAmount(totalAmount);
        cart.setTotalDiscount(totalDiscount);
        cart.setGrandTotal(grandTotal);

        log.info(
                "Cart recalculated successfully. Cart ID: {}, " +
                        "Total Items: {}, Total Quantity: {}, Grand Total: {}",
                cart.getCartId(),
                totalItems,
                totalQuantity,
                grandTotal
        );
    }

    private CartItemWithCart findCartItemWithCart(Long cartItemId) {

        return StreamSupport.stream(
                        cartRepository.findAll().spliterator(),
                        false
                )
                .flatMap(cart ->
                        cart.getCartItems()
                                .stream()
                                .map(item ->
                                        new CartItemWithCart(cart, item)
                                )
                )
                .filter(result ->
                        result.cartItem()
                                .getCartItemId()
                                .equals(cartItemId)
                )
                .findFirst()
                .orElseThrow(() ->
                        new com.ecommerce.exception.ResourceNotFoundException(
                                "Cart Item",
                                "id",
                                cartItemId
                        )
                );
    }

    private record CartItemWithCart(
            Cart cart,
            CartItem cartItem
    ) {
    }
}
