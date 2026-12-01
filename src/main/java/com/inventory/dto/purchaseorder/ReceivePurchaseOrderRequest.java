package com.inventory.dto.purchaseorder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReceivePurchaseOrderRequest {

    @Valid
    private List<ReceiveItemRequest> items;

    @Size(max = 100, message = "Received by must not exceed 100 characters")
    private String receivedBy;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;
}
