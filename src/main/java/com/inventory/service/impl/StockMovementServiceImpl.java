package com.inventory.service.impl;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.inventory.StockMovementResponse;
import com.inventory.entity.enums.MovementType;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.StockMovementRepository;
import com.inventory.repository.spec.StockMovementSpecification;
import com.inventory.service.StockMovementService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StockMovementServiceImpl implements StockMovementService {

    private final StockMovementRepository stockMovementRepository;
    private final ProductRepository productRepository;

    @Override
    public PagedResponse<StockMovementResponse> searchStockMovements(
            Long productId,
            MovementType movementType,
            String referenceNumber,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            Pageable pageable) {

        Page<StockMovementResponse> page = stockMovementRepository
                .findAll(StockMovementSpecification.withFilters(
                        productId, movementType, referenceNumber, fromDate, toDate), pageable)
                .map(DtoMapper::toStockMovementResponse);
        return PagedResponse.from(page);
    }

    @Override
    public PagedResponse<StockMovementResponse> getMovementsByProduct(Long productId, Pageable pageable) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", productId);
        }
        Page<StockMovementResponse> page = stockMovementRepository
                .findByProductId(productId, pageable)
                .map(DtoMapper::toStockMovementResponse);
        return PagedResponse.from(page);
    }
}
