package com.inventory.dto.inventory;

import com.inventory.entity.enums.MovementType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockMovementResponse {

    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private MovementType movementType;
    private Integer quantityChange;
    private Integer previousQuantity;
    private Integer newQuantity;
    private String referenceType;
    private Long referenceId;
    private String referenceNumber;
    private String notes;
    private String performedBy;
    private LocalDateTime createdAt;
}
