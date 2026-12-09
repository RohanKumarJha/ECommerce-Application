
package com.ecommerce.client.cart;

import com.ecommerce.client.cart.request.UpdateCartStatusRequest;
import com.ecommerce.client.cart.response.CartResponse;
import com.ecommerce.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "cart-service"
)
public interface CartClient {

    @GetMapping("/api/v1/carts/user/{userId}")
    CartResponse getCartByUserId(
            @PathVariable("userId") Long userId
    );

    @PutMapping("/api/v1/carts/{cartId}/status")
    CartResponse updateCartStatus(
            @PathVariable("cartId") Long cartId,
            @RequestBody UpdateCartStatusRequest request
    );
}
