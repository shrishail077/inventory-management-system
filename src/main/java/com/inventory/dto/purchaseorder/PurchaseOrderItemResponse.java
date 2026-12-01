package com.inventory.dto.purchaseorder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderItemResponse {

    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private Integer orderedQuantity;
    private Integer receivedQuantity;
    private Integer remainingQuantity;
    private BigDecimal unitCost;
    private BigDecimal lineTotal;
}
