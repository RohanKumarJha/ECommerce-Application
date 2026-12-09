
package com.ecommerce.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockReservationBatchResponse {

    private Boolean reservationSuccessful;

    private String message;

    private List<StockReservationResponse> reservations;
}
