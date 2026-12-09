
package com.ecommerce.client.cart.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateCartStatusRequest {

    private String status;
}
