package com.inventory.mapper;

import com.inventory.dto.alert.LowStockAlertResponse;
import com.inventory.dto.category.CategoryResponse;
import com.inventory.dto.inventory.InventoryResponse;
import com.inventory.dto.inventory.StockMovementResponse;
import com.inventory.dto.product.ProductResponse;
import com.inventory.dto.purchaseorder.PurchaseOrderItemResponse;
import com.inventory.dto.purchaseorder.PurchaseOrderResponse;
import com.inventory.dto.supplier.SupplierResponse;
import com.inventory.entity.*;

import java.util.Collections;
import java.util.List;

public final class DtoMapper {

    private DtoMapper() {
    }

    public static CategoryResponse toCategoryResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .description(category.getDescription())
                .active(category.getActive())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }

    public static SupplierResponse toSupplierResponse(Supplier supplier) {
        return SupplierResponse.builder()
                .id(supplier.getId())
                .code(supplier.getCode())
                .name(supplier.getName())
                .contactPerson(supplier.getContactPerson())
                .email(supplier.getEmail())
                .phone(supplier.getPhone())
                .address(supplier.getAddress())
                .active(supplier.getActive())
                .createdAt(supplier.getCreatedAt())
                .updatedAt(supplier.getUpdatedAt())
                .build();
    }

    public static ProductResponse toProductResponse(Product product) {
        Inventory inventory = product.getInventory();
        Category category = product.getCategory();
        Supplier supplier = product.getSupplier();

        return ProductResponse.builder()
                .id(product.getId())
                .sku(product.getSku())
                .name(product.getName())
                .description(product.getDescription())
                .unitPrice(product.getUnitPrice())
                .unitOfMeasure(product.getUnitOfMeasure())
                .active(product.getActive())
                .categoryId(category != null ? category.getId() : null)
                .categoryName(category != null ? category.getName() : null)
                .supplierId(supplier != null ? supplier.getId() : null)
                .supplierName(supplier != null ? supplier.getName() : null)
                .currentStock(inventory != null ? inventory.getQuantity() : 0)
                .reorderLevel(inventory != null ? inventory.getReorderLevel() : 0)
                .maxStockLevel(inventory != null ? inventory.getMaxStockLevel() : null)
                .warehouseLocation(inventory != null ? inventory.getWarehouseLocation() : null)
                .lowStock(inventory != null && inventory.isLowStock())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    public static InventoryResponse toInventoryResponse(Inventory inventory) {
        Product product = inventory.getProduct();
        Category category = product.getCategory();

        return InventoryResponse.builder()
                .id(inventory.getId())
                .productId(product.getId())
                .productSku(product.getSku())
                .productName(product.getName())
                .categoryName(category != null ? category.getName() : null)
                .quantity(inventory.getQuantity())
                .reorderLevel(inventory.getReorderLevel())
                .maxStockLevel(inventory.getMaxStockLevel())
                .warehouseLocation(inventory.getWarehouseLocation())
                .lowStock(inventory.isLowStock())
                .lastRestockedAt(inventory.getLastRestockedAt())
                .updatedAt(inventory.getUpdatedAt())
                .build();
    }

    public static StockMovementResponse toStockMovementResponse(StockMovement movement) {
        Product product = movement.getProduct();

        return StockMovementResponse.builder()
                .id(movement.getId())
                .productId(product.getId())
                .productSku(product.getSku())
                .productName(product.getName())
                .movementType(movement.getMovementType())
                .quantityChange(movement.getQuantityChange())
                .previousQuantity(movement.getPreviousQuantity())
                .newQuantity(movement.getNewQuantity())
                .referenceType(movement.getReferenceType())
                .referenceId(movement.getReferenceId())
                .referenceNumber(movement.getReferenceNumber())
                .notes(movement.getNotes())
                .performedBy(movement.getPerformedBy())
                .createdAt(movement.getCreatedAt())
                .build();
    }

    public static PurchaseOrderResponse toPurchaseOrderResponse(PurchaseOrder order, boolean includeItems) {
        Supplier supplier = order.getSupplier();
        List<PurchaseOrderItemResponse> itemResponses = includeItems && order.getItems() != null
                ? order.getItems().stream().map(DtoMapper::toPurchaseOrderItemResponse).toList()
                : Collections.emptyList();

        return PurchaseOrderResponse.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .supplierId(supplier.getId())
                .supplierCode(supplier.getCode())
                .supplierName(supplier.getName())
                .status(order.getStatus())
                .orderDate(order.getOrderDate())
                .expectedDeliveryDate(order.getExpectedDeliveryDate())
                .receivedDate(order.getReceivedDate())
                .totalAmount(order.getTotalAmount())
                .notes(order.getNotes())
                .items(itemResponses)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    public static PurchaseOrderItemResponse toPurchaseOrderItemResponse(PurchaseOrderItem item) {
        Product product = item.getProduct();
        return PurchaseOrderItemResponse.builder()
                .id(item.getId())
                .productId(product.getId())
                .productSku(product.getSku())
                .productName(product.getName())
                .orderedQuantity(item.getOrderedQuantity())
                .receivedQuantity(item.getReceivedQuantity())
                .remainingQuantity(item.getRemainingQuantity())
                .unitCost(item.getUnitCost())
                .lineTotal(item.getLineTotal())
                .build();
    }

    public static LowStockAlertResponse toLowStockAlertResponse(LowStockAlert alert) {
        Product product = alert.getProduct();
        Category category = product.getCategory();

        return LowStockAlertResponse.builder()
                .id(alert.getId())
                .productId(product.getId())
                .productSku(product.getSku())
                .productName(product.getName())
                .categoryName(category != null ? category.getName() : null)
                .currentQuantity(alert.getCurrentQuantity())
                .reorderLevel(alert.getReorderLevel())
                .status(alert.getStatus())
                .message(alert.getMessage())
                .acknowledgedBy(alert.getAcknowledgedBy())
                .acknowledgedAt(alert.getAcknowledgedAt())
                .resolvedAt(alert.getResolvedAt())
                .createdAt(alert.getCreatedAt())
                .updatedAt(alert.getUpdatedAt())
                .build();
    }
}
