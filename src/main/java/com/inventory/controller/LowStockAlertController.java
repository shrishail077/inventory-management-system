package com.inventory.controller;

import com.inventory.dto.alert.AcknowledgeAlertRequest;
import com.inventory.dto.alert.LowStockAlertResponse;
import com.inventory.dto.common.PagedResponse;
import com.inventory.entity.enums.AlertStatus;
import com.inventory.service.LowStockAlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
@Tag(name = "Low-Stock Alerts", description = "Endpoints for viewing and acknowledging low-stock notifications")
public class LowStockAlertController {

    private final LowStockAlertService lowStockAlertService;

    @GetMapping
    @Operation(summary = "List low-stock alerts with optional status filter and pagination")
    public ResponseEntity<PagedResponse<LowStockAlertResponse>> getAlerts(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Pageable pageable = PaginationUtils.createPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(lowStockAlertService.getAlerts(status, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get low-stock alert by ID")
    public ResponseEntity<LowStockAlertResponse> getAlertById(@PathVariable Long id) {
        return ResponseEntity.ok(lowStockAlertService.getAlertById(id));
    }

    @PostMapping("/{id}/acknowledge")
    @Operation(summary = "Acknowledge an active low-stock alert")
    public ResponseEntity<LowStockAlertResponse> acknowledgeAlert(
            @PathVariable Long id,
            @Valid @RequestBody AcknowledgeAlertRequest request) {
        return ResponseEntity.ok(lowStockAlertService.acknowledgeAlert(id, request));
    }
}
