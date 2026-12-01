package com.inventory.dto.inventory;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryResponse {

    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private String categoryName;
    private Integer quantity;
    private Integer reorderLevel;
    private Integer maxStockLevel;
    private String warehouseLocation;
    private boolean lowStock;
    private LocalDateTime lastRestockedAt;
    private LocalDateTime updatedAt;
}
