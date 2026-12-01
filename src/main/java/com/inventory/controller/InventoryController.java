package com.inventory.controller;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.inventory.*;
import com.inventory.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
@Tag(name = "Inventory", description = "Endpoints for inventory tracking, stock-in, stock-out, and adjustments")
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    @Operation(summary = "List all inventory records with pagination and sorting")
    public ResponseEntity<PagedResponse<InventoryResponse>> getAllInventories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "quantity") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {

        Pageable pageable = PaginationUtils.createPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(inventoryService.getAllInventories(pageable));
    }

    @GetMapping("/product/{productId}")
    @Operation(summary = "Get inventory details for a specific product")
    public ResponseEntity<InventoryResponse> getInventoryByProductId(@PathVariable Long productId) {
        return ResponseEntity.ok(inventoryService.getInventoryByProductId(productId));
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Get active products whose stock is at or below reorder level")
    public ResponseEntity<PagedResponse<InventoryResponse>> getLowStockInventories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "quantity") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {

        Pageable pageable = PaginationUtils.createPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(inventoryService.getLowStockInventories(pageable));
    }

    @PutMapping("/product/{productId}/settings")
    @Operation(summary = "Update reorder level, max stock level, and warehouse location for a product")
    public ResponseEntity<InventoryResponse> updateInventorySettings(
            @PathVariable Long productId,
            @Valid @RequestBody InventorySettingsRequest request) {
        return ResponseEntity.ok(inventoryService.updateInventorySettings(productId, request));
    }

    @PostMapping("/stock-in")
    @Operation(summary = "Add stock quantity to a product (transactional)")
    public ResponseEntity<InventoryResponse> stockIn(@Valid @RequestBody StockOperationRequest request) {
        return ResponseEntity.ok(inventoryService.stockIn(request));
    }

    @PostMapping("/stock-out")
    @Operation(summary = "Deduct stock quantity from a product with negative-stock prevention")
    public ResponseEntity<InventoryResponse> stockOut(@Valid @RequestBody StockOperationRequest request) {
        return ResponseEntity.ok(inventoryService.stockOut(request));
    }

    @PostMapping("/adjust")
    @Operation(summary = "Adjust stock to an exact audited count")
    public ResponseEntity<InventoryResponse> adjustStock(@Valid @RequestBody StockAdjustmentRequest request) {
        return ResponseEntity.ok(inventoryService.adjustStock(request));
    }
}
