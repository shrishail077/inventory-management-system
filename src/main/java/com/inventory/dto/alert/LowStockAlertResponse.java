package com.inventory.dto.alert;

import com.inventory.entity.enums.AlertStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LowStockAlertResponse {

    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private String categoryName;
    private Integer currentQuantity;
    private Integer reorderLevel;
    private AlertStatus status;
    private String message;
    private String acknowledgedBy;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
