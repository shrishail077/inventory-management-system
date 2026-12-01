package com.inventory.service.impl;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.inventory.*;
import com.inventory.entity.Inventory;
import com.inventory.entity.Product;
import com.inventory.entity.StockMovement;
import com.inventory.entity.enums.MovementType;
import com.inventory.exception.InsufficientStockException;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.InventoryRepository;
import com.inventory.repository.StockMovementRepository;
import com.inventory.service.InventoryService;
import com.inventory.service.LowStockAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryServiceImpl implements InventoryService {

    private static final String DEFAULT_PERFORMER = "SYSTEM";

    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final LowStockAlertService lowStockAlertService;

    @Override
    public InventoryResponse getInventoryByProductId(Long productId) {
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));
        return DtoMapper.toInventoryResponse(inventory);
    }

    @Override
    public PagedResponse<InventoryResponse> getAllInventories(Pageable pageable) {
        Page<InventoryResponse> page = inventoryRepository.findAllWithProduct(pageable)
                .map(DtoMapper::toInventoryResponse);
        return PagedResponse.from(page);
    }

    @Override
    public PagedResponse<InventoryResponse> getLowStockInventories(Pageable pageable) {
        Page<InventoryResponse> page = inventoryRepository.findLowStockInventories(pageable)
                .map(DtoMapper::toInventoryResponse);
        return PagedResponse.from(page);
    }

    @Override
    @Transactional
    public InventoryResponse updateInventorySettings(Long productId, InventorySettingsRequest request) {
        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));

        if (request.getMaxStockLevel() != null && request.getMaxStockLevel() < request.getReorderLevel()) {
            throw new InvalidOperationException("Max stock level cannot be less than reorder level");
        }

        inventory.setReorderLevel(request.getReorderLevel());
        inventory.setMaxStockLevel(request.getMaxStockLevel());
        inventory.setWarehouseLocation(request.getWarehouseLocation());

        Inventory saved = inventoryRepository.save(inventory);
        lowStockAlertService.evaluateInventory(saved);

        log.info("Updated inventory settings for product id={}, reorderLevel={}",
                productId, saved.getReorderLevel());
        return DtoMapper.toInventoryResponse(saved);
    }

    @Override
    @Transactional
    public InventoryResponse stockIn(StockOperationRequest request) {
        Inventory inventory = getActiveLockedInventory(request.getProductId());
        int previousQty = inventory.getQuantity();
        int newQty = Math.addExact(previousQty, request.getQuantity());

        inventory.setQuantity(newQty);
        inventory.setLastRestockedAt(LocalDateTime.now());
        Inventory saved = inventoryRepository.save(inventory);

        recordMovement(
                inventory.getProduct(),
                MovementType.STOCK_IN,
                request.getQuantity(),
                previousQty,
                newQty,
                "MANUAL",
                null,
                request.getReferenceNumber(),
                request.getNotes(),
                request.getPerformedBy()
        );

        lowStockAlertService.evaluateInventory(saved);
        log.info("Stock-IN productId={}, qty={}, prev={}, new={}",
                request.getProductId(), request.getQuantity(), previousQty, newQty);
        return DtoMapper.toInventoryResponse(saved);
    }

    @Override
    @Transactional
    public InventoryResponse stockOut(StockOperationRequest request) {
        Inventory inventory = getActiveLockedInventory(request.getProductId());
        Product product = inventory.getProduct();
        int previousQty = inventory.getQuantity();
        int requestedQty = request.getQuantity();

        if (previousQty < requestedQty) {
            throw new InsufficientStockException(product.getSku(), previousQty, requestedQty);
        }

        int newQty = previousQty - requestedQty;
        inventory.setQuantity(newQty);
        Inventory saved = inventoryRepository.save(inventory);

        recordMovement(
                product,
                MovementType.STOCK_OUT,
                -requestedQty,
                previousQty,
                newQty,
                "MANUAL",
                null,
                request.getReferenceNumber(),
                request.getNotes(),
                request.getPerformedBy()
        );

        lowStockAlertService.evaluateInventory(saved);
        log.info("Stock-OUT productId={}, qty={}, prev={}, new={}",
                request.getProductId(), requestedQty, previousQty, newQty);
        return DtoMapper.toInventoryResponse(saved);
    }

    @Override
    @Transactional
    public InventoryResponse adjustStock(StockAdjustmentRequest request) {
        Inventory inventory = getActiveLockedInventory(request.getProductId());
        int previousQty = inventory.getQuantity();
        int newQty = request.getNewQuantity();

        if (newQty < 0) {
            throw new InvalidOperationException("Adjusted stock quantity cannot be negative");
        }
        if (newQty == previousQty) {
            throw new InvalidOperationException("New stock quantity is identical to current stock (" + previousQty + ")");
        }

        int delta = newQty - previousQty;
        inventory.setQuantity(newQty);
        if (delta > 0) {
            inventory.setLastRestockedAt(LocalDateTime.now());
        }
        Inventory saved = inventoryRepository.save(inventory);

        recordMovement(
                inventory.getProduct(),
                MovementType.ADJUSTMENT,
                delta,
                previousQty,
                newQty,
                "STOCK_ADJUSTMENT",
                null,
                null,
                request.getNotes(),
                request.getPerformedBy()
        );

        lowStockAlertService.evaluateInventory(saved);
        log.info("Stock-ADJUSTMENT productId={}, delta={}, prev={}, new={}",
                request.getProductId(), delta, previousQty, newQty);
        return DtoMapper.toInventoryResponse(saved);
    }

    @Override
    @Transactional
    public void receivePurchaseOrderStock(
            Product product,
            int quantity,
            Long purchaseOrderId,
            String orderNumber,
            String performedBy,
            String notes) {

        if (quantity <= 0) {
            throw new InvalidOperationException("Received quantity must be greater than zero");
        }

        Inventory inventory = inventoryRepository.findByProductIdForUpdate(product.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product id: " + product.getId()));

        int previousQty = inventory.getQuantity();
        int newQty = Math.addExact(previousQty, quantity);

        inventory.setQuantity(newQty);
        inventory.setLastRestockedAt(LocalDateTime.now());
        Inventory saved = inventoryRepository.save(inventory);

        recordMovement(
                product,
                MovementType.PURCHASE_ORDER_RECEIPT,
                quantity,
                previousQty,
                newQty,
                "PURCHASE_ORDER",
                purchaseOrderId,
                orderNumber,
                notes != null ? notes : "Stock received from purchase order " + orderNumber,
                performedBy
        );

        lowStockAlertService.evaluateInventory(saved);
        log.info("PO Stock-IN poNumber={}, productId={}, qty={}, prev={}, new={}",
                orderNumber, product.getId(), quantity, previousQty, newQty);
    }

    private Inventory getActiveLockedInventory(Long productId) {
        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));

        if (!Boolean.TRUE.equals(inventory.getProduct().getActive())) {
            throw new InvalidOperationException(
                    "Stock operations are not allowed on inactive product SKU: " + inventory.getProduct().getSku());
        }
        return inventory;
    }

    private void recordMovement(
            Product product,
            MovementType movementType,
            int quantityChange,
            int previousQuantity,
            int newQuantity,
            String referenceType,
            Long referenceId,
            String referenceNumber,
            String notes,
            String performedBy) {

        String actor = (performedBy != null && !performedBy.isBlank())
                ? performedBy.trim()
                : DEFAULT_PERFORMER;

        StockMovement movement = StockMovement.builder()
                .product(product)
                .movementType(movementType)
                .quantityChange(quantityChange)
                .previousQuantity(previousQuantity)
                .newQuantity(newQuantity)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .referenceNumber(referenceNumber)
                .notes(notes)
                .performedBy(actor)
                .build();

        stockMovementRepository.save(movement);
    }
}
