
package com.ecommerce.service.impl;

import com.ecommerce.client.cart.CartClient;
import com.ecommerce.client.cart.request.UpdateCartStatusRequest;
import com.ecommerce.client.cart.response.CartItemResponse;
import com.ecommerce.client.cart.response.CartResponse;
import com.ecommerce.client.catalog.CatalogClient;
import com.ecommerce.client.catalog.response.ProductResponse;
import com.ecommerce.client.inventory.InventoryClient;
import com.ecommerce.client.notification.NotificationClient;
import com.ecommerce.client.payment.PaymentClient;
import com.ecommerce.dto.request.OrderRequest;
import com.ecommerce.dto.request.ReserveStockBatchRequest;
import com.ecommerce.dto.request.ReserveStockRequest;
import com.ecommerce.dto.request.UpdateOrderStatusRequest;
import com.ecommerce.dto.response.OrderResponse;
import com.ecommerce.dto.response.PageResponse;
import com.ecommerce.dto.response.StockReservationBatchResponse;
import com.ecommerce.exception.BadRequestException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.mapper.OrderMapper;
import com.ecommerce.model.Order;
import com.ecommerce.model.OrderItem;
import com.ecommerce.model.enums.OrderStatus;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.security.UserContext;
import com.ecommerce.service.OrderService;
import com.ecommerce.service.factory.OrderFactory;
import com.ecommerce.service.factory.OrderItemFactory;
import com.ecommerce.service.state.OrderState;
import com.ecommerce.util.PageRequestUtil;
import com.ecommerce.util.PageResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final OrderFactory orderFactory;
    private final CartClient cartClient;
    private final CatalogClient catalogClient;
    private final InventoryClient inventoryClient;
    private final OrderItemFactory orderItemFactory;
    private final PaymentClient paymentClient;
    private final NotificationClient notificationClient;
    private final OrderMapper orderMapper;

    private final OrderState pendingState;
    private final OrderState confirmedState;
    private final OrderState shippedState;
    private final OrderState deliveredState;
    private final OrderState cancelledState;

    @Override
    @Transactional
    public OrderResponse createOrder(OrderRequest request) {

        Order order = orderFactory.createOrder(request);

        Long userId = UserContext.getCurrentUserId();

        // Fetch authenticated user's cart from Cart Service
        CartResponse cart = cartClient.getCartByUserId(userId);

        // Validate cart existence
        if (cart == null) {
            throw new BadRequestException("Cart not found");
        }

        // Only ACTIVE carts can be used for order creation
        if (!"ACTIVE".equalsIgnoreCase(cart.getCartStatus())) {
            throw new BadRequestException(
                    "Only active carts can be used to create an order."
            );
        }

        // Validate cart items
        if (cart.getCartItems() == null ||
                cart.getCartItems().isEmpty()) {

            throw new BadRequestException("Cart is empty");
        }

        // Prepare batch stock reservation request
        List<ReserveStockRequest> reservationItems =
                cart.getCartItems()
                        .stream()
                        .map(cartItem -> ReserveStockRequest.builder()
                                .productId(cartItem.getProductId())
                                .quantity(cartItem.getQuantity())
                                .build())
                        .toList();

        ReserveStockBatchRequest reservationRequest =
                ReserveStockBatchRequest.builder()
                        .items(reservationItems)
                        .build();

        // Reserve stock for all products in one Inventory Service call
        StockReservationBatchResponse reservationResponse =
                inventoryClient.reserveStockBatch(reservationRequest);

        if (reservationResponse == null ||
                !Boolean.TRUE.equals(
                        reservationResponse.getReservationSuccessful()
                )) {

            throw new BadRequestException(
                    reservationResponse != null
                            ? reservationResponse.getMessage()
                            : "Stock reservation failed."
            );
        }

        // Create order items after successful stock reservation
        for (CartItemResponse cartItem : cart.getCartItems()) {

            ProductResponse product =
                    catalogClient.getProductById(
                            cartItem.getProductId()
                    );

            OrderItem orderItem =
                    orderItemFactory.createOrderItem(
                            order,
                            cartItem,
                            product
                    );

            order.getOrderItems().add(orderItem);
        }

        // Recalculate order totals
        orderFactory.recalculateOrder(order);

        // Initiate payment
        Long paymentId = paymentClient.createPayment(
                order.getOrderId(),
                order.getTotalAmount()
        );

        order.setPaymentId(paymentId);

        // Save order
        Order savedOrder = orderRepository.save(order);

        // Mark the cart as CHECKED_OUT
        cartClient.updateCartStatus(
                cart.getCartId(),
                UpdateCartStatusRequest.builder()
                        .status("CHECKED_OUT")
                        .build()
        );

        // Send order placed notification
        notificationClient.sendOrderPlacedNotification(
                savedOrder.getUserId(),
                savedOrder.getOrderId()
        );

        return orderMapper.toResponse(savedOrder);
    }

    @Override
    public PageResponse<OrderResponse> getAllOrders(
            Integer page,
            Integer size,
            String sortBy,
            String sortDir) {

        Page<OrderResponse> result =
                orderRepository.findAll(
                        PageRequestUtil.createPageRequest(
                                page,
                                size,
                                sortBy,
                                sortDir
                        )
                ).map(orderMapper::toResponse);

        return PageResponseUtil.from(result);
    }

    @Override
    public OrderResponse getOrderById(Long orderId) {

        Order order = findOrderById(orderId);

        return orderMapper.toResponse(order);
    }

    @Override
    public PageResponse<OrderResponse> getOrdersByUserId(
            Long userId,
            Integer page,
            Integer size,
            String sortBy,
            String sortDir) {

        Page<OrderResponse> result =
                orderRepository.findByUserId(
                        userId,
                        PageRequestUtil.createPageRequest(
                                page,
                                size,
                                sortBy,
                                sortDir
                        )
                ).map(orderMapper::toResponse);

        return PageResponseUtil.from(result);
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(
            Long orderId,
            UpdateOrderStatusRequest request) {

        if (request == null) {
            throw new BadRequestException(
                    "Update order status request cannot be null."
            );
        }

        Order order = findOrderById(orderId);

        changeOrderState(
                order,
                request.getOrderStatus()
        );

        Order updatedOrder = orderRepository.save(order);

        return orderMapper.toResponse(updatedOrder);
    }

    @Override
    @Transactional
    public void deleteOrder(Long orderId) {

        Order order = findOrderById(orderId);

        if (order.getStatus() != OrderStatus.PENDING
                && order.getStatus() != OrderStatus.CANCELLED) {

            throw new BadRequestException(
                    "Only pending or cancelled orders can be deleted."
            );
        }

        orderRepository.delete(order);
    }

    private Order findOrderById(Long orderId) {

        if (orderId == null) {
            throw new BadRequestException(
                    "Order id cannot be null."
            );
        }

        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Order",
                                "id",
                                orderId
                        )
                );
    }

    private void changeOrderState(
            Order order,
            OrderStatus status) {

        switch (status) {

            case PENDING ->
                    pendingState.handle(order);

            case CONFIRMED ->
                    confirmedState.handle(order);

            case SHIPPED ->
                    shippedState.handle(order);

            case DELIVERED ->
                    deliveredState.handle(order);

            case CANCELLED ->
                    cancelledState.handle(order);

            default -> {
                throw new BadRequestException(
                        "Unsupported order status."
                );
            }
        }
    }
}
