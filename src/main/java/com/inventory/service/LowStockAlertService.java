package com.inventory.service;

import com.inventory.dto.alert.AcknowledgeAlertRequest;
import com.inventory.dto.alert.LowStockAlertResponse;
import com.inventory.dto.common.PagedResponse;
import com.inventory.entity.Inventory;
import com.inventory.entity.enums.AlertStatus;
import org.springframework.data.domain.Pageable;

public interface LowStockAlertService {

    void evaluateInventory(Inventory inventory);

    PagedResponse<LowStockAlertResponse> getAlerts(AlertStatus status, Pageable pageable);

    LowStockAlertResponse getAlertById(Long id);

    LowStockAlertResponse acknowledgeAlert(Long id, AcknowledgeAlertRequest request);
}
