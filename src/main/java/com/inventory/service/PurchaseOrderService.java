package com.inventory.service;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.purchaseorder.PurchaseOrderRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderResponse;
import com.inventory.dto.purchaseorder.ReceivePurchaseOrderRequest;
import com.inventory.entity.enums.PurchaseOrderStatus;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface PurchaseOrderService {

    PurchaseOrderResponse createPurchaseOrder(PurchaseOrderRequest request);

    PurchaseOrderResponse getPurchaseOrderById(Long id);

    PagedResponse<PurchaseOrderResponse> searchPurchaseOrders(
            String orderNumber,
            Long supplierId,
            PurchaseOrderStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable);

    PurchaseOrderResponse submitPurchaseOrder(Long id);

    PurchaseOrderResponse approvePurchaseOrder(Long id);

    PurchaseOrderResponse receivePurchaseOrder(Long id, ReceivePurchaseOrderRequest request);

    PurchaseOrderResponse cancelPurchaseOrder(Long id);
}
