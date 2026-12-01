package com.inventory.controller;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.purchaseorder.PurchaseOrderRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderResponse;
import com.inventory.dto.purchaseorder.ReceivePurchaseOrderRequest;
import com.inventory.entity.enums.PurchaseOrderStatus;
import com.inventory.service.PurchaseOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/purchase-orders")
@RequiredArgsConstructor
@Tag(name = "Purchase Orders", description = "Endpoints for purchase order lifecycle and stock receiving")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @PostMapping
    @Operation(summary = "Create a new purchase order in DRAFT status")
    public ResponseEntity<PurchaseOrderResponse> createPurchaseOrder(
            @Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(purchaseOrderService.createPurchaseOrder(request));
    }

    @GetMapping
    @Operation(summary = "Search and paginate purchase orders")
    public ResponseEntity<PagedResponse<PurchaseOrderResponse>> searchPurchaseOrders(
            @RequestParam(required = false) String orderNumber,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "orderDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Pageable pageable = PaginationUtils.createPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(purchaseOrderService.searchPurchaseOrders(
                orderNumber, supplierId, status, fromDate, toDate, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get purchase order details and line items by ID")
    public ResponseEntity<PurchaseOrderResponse> getPurchaseOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.getPurchaseOrderById(id));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a DRAFT purchase order")
    public ResponseEntity<PurchaseOrderResponse> submitPurchaseOrder(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.submitPurchaseOrder(id));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a SUBMITTED purchase order")
    public ResponseEntity<PurchaseOrderResponse> approvePurchaseOrder(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.approvePurchaseOrder(id));
    }

    @PostMapping("/{id}/receive")
    @Operation(summary = "Receive full or partial items from an APPROVED purchase order into inventory")
    public ResponseEntity<PurchaseOrderResponse> receivePurchaseOrder(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ReceivePurchaseOrderRequest request) {
        return ResponseEntity.ok(purchaseOrderService.receivePurchaseOrder(id, request));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a DRAFT, SUBMITTED, or APPROVED purchase order")
    public ResponseEntity<PurchaseOrderResponse> cancelPurchaseOrder(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.cancelPurchaseOrder(id));
    }
}
