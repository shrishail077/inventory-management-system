package com.inventory.dto.product;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequest {

    @NotBlank(message = "SKU is required")
    @Size(max = 64, message = "SKU must not exceed 64 characters")
    private String sku;

    @NotBlank(message = "Product name is required")
    @Size(max = 200, message = "Product name must not exceed 200 characters")
    private String name;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Unit price is required")
    @DecimalMin(value = "0.01", message = "Unit price must be greater than zero")
    @Digits(integer = 10, fraction = 2, message = "Unit price must have at most 10 integer digits and 2 decimals")
    private BigDecimal unitPrice;

    @Size(max = 30, message = "Unit of measure must not exceed 30 characters")
    private String unitOfMeasure;

    @NotNull(message = "Category ID is required")
    private Long categoryId;

    private Long supplierId;

    private Boolean active;

    @Min(value = 0, message = "Initial stock cannot be negative")
    private Integer initialStock;

    @Min(value = 0, message = "Reorder level cannot be negative")
    private Integer reorderLevel;

    @Min(value = 1, message = "Max stock level must be at least 1")
    private Integer maxStockLevel;

    @Size(max = 100, message = "Warehouse location must not exceed 100 characters")
    private String warehouseLocation;
}
