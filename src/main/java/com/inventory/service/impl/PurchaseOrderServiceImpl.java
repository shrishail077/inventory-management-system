package com.inventory.service.impl;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.purchaseorder.*;
import com.inventory.entity.Product;
import com.inventory.entity.PurchaseOrder;
import com.inventory.entity.PurchaseOrderItem;
import com.inventory.entity.Supplier;
import com.inventory.entity.enums.PurchaseOrderStatus;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.PurchaseOrderRepository;
import com.inventory.repository.SupplierRepository;
import com.inventory.repository.spec.PurchaseOrderSpecification;
import com.inventory.service.InventoryService;
import com.inventory.service.PurchaseOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseOrderServiceImpl implements PurchaseOrderService {

    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;

    @Override
    @Transactional
    public PurchaseOrderResponse createPurchaseOrder(PurchaseOrderRequest request) {
        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", request.getSupplierId()));

        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new InvalidOperationException("Cannot create purchase order for an inactive supplier");
        }

        if (request.getExpectedDeliveryDate() != null
                && request.getExpectedDeliveryDate().isBefore(LocalDate.now())) {
            throw new InvalidOperationException("Expected delivery date cannot be in the past");
        }

        PurchaseOrder order = PurchaseOrder.builder()
                .orderNumber(generateOrderNumber())
                .supplier(supplier)
                .status(PurchaseOrderStatus.DRAFT)
                .orderDate(LocalDate.now())
                .expectedDeliveryDate(request.getExpectedDeliveryDate())
                .notes(request.getNotes())
                .build();

        Set<Long> seenProductIds = new HashSet<>();
        for (PurchaseOrderItemRequest itemReq : request.getItems()) {
            if (!seenProductIds.add(itemReq.getProductId())) {
                throw new InvalidOperationException(
                        "Duplicate product ID " + itemReq.getProductId() + " in purchase order items");
            }
        }

        for (PurchaseOrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", itemReq.getProductId()));
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new InvalidOperationException(
                        "Cannot order inactive product SKU: " + product.getSku());
            }

            BigDecimal unitCost = itemReq.getUnitCost() != null ? itemReq.getUnitCost() : product.getUnitPrice();
            BigDecimal lineTotal = unitCost.multiply(BigDecimal.valueOf(itemReq.getOrderedQuantity()));

            PurchaseOrderItem item = PurchaseOrderItem.builder()
                    .product(product)
                    .orderedQuantity(itemReq.getOrderedQuantity())
                    .receivedQuantity(0)
                    .unitCost(unitCost)
                    .lineTotal(lineTotal)
                    .build();

            order.addItem(item);
        }

        order.recalculateTotalAmount();
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        log.info("Created purchase order id={}, orderNumber={}, supplierId={}, total={}",
                saved.getId(), saved.getOrderNumber(), supplier.getId(), saved.getTotalAmount());

        return DtoMapper.toPurchaseOrderResponse(saved, true);
    }

    @Override
    public PurchaseOrderResponse getPurchaseOrderById(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));
        return DtoMapper.toPurchaseOrderResponse(order, true);
    }

    @Override
    public PagedResponse<PurchaseOrderResponse> searchPurchaseOrders(
            String orderNumber,
            Long supplierId,
            PurchaseOrderStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable) {

        Page<PurchaseOrderResponse> page = purchaseOrderRepository
                .findAll(PurchaseOrderSpecification.withFilters(
                        orderNumber, supplierId, status, fromDate, toDate), pageable)
                .map(po -> DtoMapper.toPurchaseOrderResponse(po, false));
        return PagedResponse.from(page);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse submitPurchaseOrder(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));

        if (order.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new InvalidOperationException(
                    "Only DRAFT purchase orders can be submitted. Current status: " + order.getStatus());
        }

        order.setStatus(PurchaseOrderStatus.SUBMITTED);
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        log.info("Submitted purchase order orderNumber={}", saved.getOrderNumber());
        return DtoMapper.toPurchaseOrderResponse(saved, true);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse approvePurchaseOrder(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));

        if (order.getStatus() != PurchaseOrderStatus.SUBMITTED) {
            throw new InvalidOperationException(
                    "Only SUBMITTED purchase orders can be approved. Current status: " + order.getStatus());
        }

        order.setStatus(PurchaseOrderStatus.APPROVED);
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        log.info("Approved purchase order orderNumber={}", saved.getOrderNumber());
        return DtoMapper.toPurchaseOrderResponse(saved, true);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse receivePurchaseOrder(Long id, ReceivePurchaseOrderRequest request) {
        PurchaseOrder order = purchaseOrderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));

        if (order.getStatus() != PurchaseOrderStatus.APPROVED
                && order.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new InvalidOperationException(
                    "Purchase order must be APPROVED or PARTIALLY_RECEIVED before receiving stock. Current status: "
                            + order.getStatus());
        }

        String performedBy = request != null ? request.getReceivedBy() : null;
        String notes = request != null ? request.getNotes() : null;
        List<ReceiveItemRequest> requestedItems = request != null ? request.getItems() : null;

        if (requestedItems == null || requestedItems.isEmpty()) {
            receiveAllRemainingItems(order, performedBy, notes);
        } else {
            receiveSelectedItems(order, requestedItems, performedBy, notes);
        }

        boolean allReceived = order.getItems().stream()
                .allMatch(item -> item.getRemainingQuantity() == 0);

        if (allReceived) {
            order.setStatus(PurchaseOrderStatus.RECEIVED);
            order.setReceivedDate(LocalDateTime.now());
        } else {
            order.setStatus(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        }

        PurchaseOrder saved = purchaseOrderRepository.save(order);
        log.info("Processed receipt for purchase order orderNumber={}, newStatus={}",
                saved.getOrderNumber(), saved.getStatus());
        return DtoMapper.toPurchaseOrderResponse(saved, true);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse cancelPurchaseOrder(Long id) {
        PurchaseOrder order = purchaseOrderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));

        if (order.getStatus() == PurchaseOrderStatus.RECEIVED
                || order.getStatus() == PurchaseOrderStatus.PARTIALLY_RECEIVED
                || order.getStatus() == PurchaseOrderStatus.CANCELLED) {
            throw new InvalidOperationException(
                    "Cannot cancel purchase order with status: " + order.getStatus());
        }

        order.setStatus(PurchaseOrderStatus.CANCELLED);
        PurchaseOrder saved = purchaseOrderRepository.save(order);
        log.info("Cancelled purchase order orderNumber={}", saved.getOrderNumber());
        return DtoMapper.toPurchaseOrderResponse(saved, true);
    }

    private void receiveAllRemainingItems(PurchaseOrder order, String performedBy, String notes) {
        boolean anyReceived = false;
        for (PurchaseOrderItem item : order.getItems()) {
            int remaining = item.getRemainingQuantity();
            if (remaining > 0) {
                applyItemReceipt(order, item, remaining, performedBy, notes);
                anyReceived = true;
            }
        }
        if (!anyReceived) {
            throw new InvalidOperationException("All items on this purchase order have already been received");
        }
    }

    private void receiveSelectedItems(
            PurchaseOrder order,
            List<ReceiveItemRequest> requestedItems,
            String performedBy,
            String notes) {

        Map<Long, PurchaseOrderItem> itemMap = order.getItems().stream()
                .collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));

        Set<Long> seenItemIds = new HashSet<>();
        for (ReceiveItemRequest reqItem : requestedItems) {
            if (!seenItemIds.add(reqItem.getItemId())) {
                throw new InvalidOperationException("Duplicate item ID " + reqItem.getItemId() + " in receive request");
            }

            PurchaseOrderItem item = itemMap.get(reqItem.getItemId());
            if (item == null) {
                throw new ResourceNotFoundException(
                        "PurchaseOrderItem not found with id " + reqItem.getItemId() + " in order " + order.getOrderNumber());
            }

            int remaining = item.getRemainingQuantity();
            if (reqItem.getQuantityReceived() > remaining) {
                throw new InvalidOperationException(String.format(
                        "Cannot receive %d units for product SKU '%s'; only %d remaining",
                        reqItem.getQuantityReceived(), item.getProduct().getSku(), remaining));
            }

            applyItemReceipt(order, item, reqItem.getQuantityReceived(), performedBy, notes);
        }
    }

    private void applyItemReceipt(
            PurchaseOrder order,
            PurchaseOrderItem item,
            int quantityReceived,
            String performedBy,
            String notes) {

        item.setReceivedQuantity(item.getReceivedQuantity() + quantityReceived);
        inventoryService.receivePurchaseOrderStock(
                item.getProduct(),
                quantityReceived,
                order.getId(),
                order.getOrderNumber(),
                performedBy,
                notes
        );
    }

    private String generateOrderNumber() {
        String datePart = LocalDate.now().format(ORDER_DATE_FMT);
        String candidate;
        do {
            String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            candidate = "PO-" + datePart + "-" + suffix;
        } while (purchaseOrderRepository.existsByOrderNumberIgnoreCase(candidate));
        return candidate;
    }
}
