
package com.ecommerce.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReserveStockBatchRequest {

    @NotEmpty(message = "Reservation items cannot be empty")
    private List<@Valid ReserveStockRequest> items;
}
