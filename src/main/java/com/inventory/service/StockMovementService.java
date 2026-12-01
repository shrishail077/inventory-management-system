package com.inventory.service;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.inventory.StockMovementResponse;
import com.inventory.entity.enums.MovementType;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface StockMovementService {

    PagedResponse<StockMovementResponse> searchStockMovements(
            Long productId,
            MovementType movementType,
            String referenceNumber,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Pageable pageable);

    PagedResponse<StockMovementResponse> getMovementsByProduct(Long productId, Pageable pageable);
}
