package com.inventory.service.impl;

import com.inventory.dto.alert.AcknowledgeAlertRequest;
import com.inventory.dto.alert.LowStockAlertResponse;
import com.inventory.dto.common.PagedResponse;
import com.inventory.entity.Inventory;
import com.inventory.entity.LowStockAlert;
import com.inventory.entity.Product;
import com.inventory.entity.enums.AlertStatus;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.LowStockAlertRepository;
import com.inventory.service.LowStockAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LowStockAlertServiceImpl implements LowStockAlertService {

    private static final Set<AlertStatus> OPEN_STATUSES = EnumSet.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED);

    private final LowStockAlertRepository lowStockAlertRepository;

    @Override
    @Transactional
    public void evaluateInventory(Inventory inventory) {
        Product product = inventory.getProduct();
        boolean shouldAlert = Boolean.TRUE.equals(product.getActive()) && inventory.isLowStock();

        if (shouldAlert) {
            String message = String.format(
                    "Low stock alert for product '%s' (SKU: %s): current stock (%d) is at or below reorder level (%d)",
                    product.getName(), product.getSku(), inventory.getQuantity(), inventory.getReorderLevel());

            Optional<LowStockAlert> existingOpen = lowStockAlertRepository
                    .findFirstByProductIdAndStatusInOrderByCreatedAtDesc(product.getId(), OPEN_STATUSES);

            if (existingOpen.isPresent()) {
                LowStockAlert alert = existingOpen.get();
                alert.setCurrentQuantity(inventory.getQuantity());
                alert.setReorderLevel(inventory.getReorderLevel());
                alert.setMessage(message);
                lowStockAlertRepository.save(alert);
            } else {
                LowStockAlert newAlert = LowStockAlert.builder()
                        .product(product)
                        .currentQuantity(inventory.getQuantity())
                        .reorderLevel(inventory.getReorderLevel())
                        .status(AlertStatus.ACTIVE)
                        .message(message)
                        .build();
                lowStockAlertRepository.save(newAlert);
                log.warn("Triggered low-stock alert for product SKU={}, qty={}, reorderLevel={}",
                        product.getSku(), inventory.getQuantity(), inventory.getReorderLevel());
            }
        } else {
            List<LowStockAlert> openAlerts = lowStockAlertRepository
                    .findByProductIdAndStatusIn(product.getId(), OPEN_STATUSES);
            if (!openAlerts.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                for (LowStockAlert alert : openAlerts) {
                    alert.setStatus(AlertStatus.RESOLVED);
                    alert.setCurrentQuantity(inventory.getQuantity());
                    alert.setResolvedAt(now);
                }
                lowStockAlertRepository.saveAll(openAlerts);
                log.info("Resolved {} low-stock alert(s) for product SKU={}", openAlerts.size(), product.getSku());
            }
        }
    }

    @Override
    public PagedResponse<LowStockAlertResponse> getAlerts(AlertStatus status, Pageable pageable) {
        Page<LowStockAlert> page = (status != null)
                ? lowStockAlertRepository.findByStatus(status, pageable)
                : lowStockAlertRepository.findAllBy(pageable);

        return PagedResponse.from(page.map(DtoMapper::toLowStockAlertResponse));
    }

    @Override
    public LowStockAlertResponse getAlertById(Long id) {
        LowStockAlert alert = lowStockAlertRepository.findWithProductById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LowStockAlert", id));
        return DtoMapper.toLowStockAlertResponse(alert);
    }

    @Override
    @Transactional
    public LowStockAlertResponse acknowledgeAlert(Long id, AcknowledgeAlertRequest request) {
        LowStockAlert alert = lowStockAlertRepository.findWithProductById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LowStockAlert", id));

        if (alert.getStatus() == AlertStatus.RESOLVED) {
            throw new InvalidOperationException("Cannot acknowledge an alert that is already resolved");
        }
        if (alert.getStatus() == AlertStatus.ACKNOWLEDGED) {
            throw new InvalidOperationException("Alert is already acknowledged");
        }

        alert.setStatus(AlertStatus.ACKNOWLEDGED);
        alert.setAcknowledgedBy(request.getAcknowledgedBy().trim());
        alert.setAcknowledgedAt(LocalDateTime.now());

        LowStockAlert saved = lowStockAlertRepository.save(alert);
        log.info("Acknowledged low-stock alert id={} by {}", id, saved.getAcknowledgedBy());
        return DtoMapper.toLowStockAlertResponse(saved);
    }
}
