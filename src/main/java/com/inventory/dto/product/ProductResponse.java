package com.inventory.dto.product;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {

    private Long id;
    private String sku;
    private String name;
    private String description;
    private BigDecimal unitPrice;
    private String unitOfMeasure;
    private Boolean active;

    private Long categoryId;
    private String categoryName;

    private Long supplierId;
    private String supplierName;

    private Integer currentStock;
    private Integer reorderLevel;
    private Integer maxStockLevel;
    private String warehouseLocation;
    private boolean lowStock;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
