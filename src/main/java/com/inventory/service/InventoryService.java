package com.inventory.service;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.inventory.*;
import com.inventory.entity.Product;
import org.springframework.data.domain.Pageable;

public interface InventoryService {

    InventoryResponse getInventoryByProductId(Long productId);

    PagedResponse<InventoryResponse> getAllInventories(Pageable pageable);

    PagedResponse<InventoryResponse> getLowStockInventories(Pageable pageable);

    InventoryResponse updateInventorySettings(Long productId, InventorySettingsRequest request);

    InventoryResponse stockIn(StockOperationRequest request);

    InventoryResponse stockOut(StockOperationRequest request);

    InventoryResponse adjustStock(StockAdjustmentRequest request);

    void receivePurchaseOrderStock(
            Product product,
            int quantity,
            Long purchaseOrderId,
            String orderNumber,
            String performedBy,
            String notes);
}
