
package com.ecommerce.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockReservationResponse {

    private Long productId;

    private Integer reservedQuantity;

    private Integer availableQuantity;

    private Boolean reservationSuccessful;

    private String message;
}
