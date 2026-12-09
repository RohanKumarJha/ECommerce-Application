
package com.ecommerce.client.cart.response;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartResponse {

    private Long cartId;

    private Long userId;

    private Integer totalItems;

    private Integer totalQuantity;

    private BigDecimal totalAmount;

    private BigDecimal totalDiscount;

    private BigDecimal grandTotal;

    private String cartStatus;

    private List<CartItemResponse> cartItems;
}
