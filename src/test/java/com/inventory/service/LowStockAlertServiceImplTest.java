package com.inventory.service;

import com.inventory.dto.alert.AcknowledgeAlertRequest;
import com.inventory.dto.alert.LowStockAlertResponse;
import com.inventory.entity.Category;
import com.inventory.entity.Inventory;
import com.inventory.entity.LowStockAlert;
import com.inventory.entity.Product;
import com.inventory.entity.enums.AlertStatus;
import com.inventory.exception.InvalidOperationException;
import com.inventory.repository.LowStockAlertRepository;
import com.inventory.service.impl.LowStockAlertServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LowStockAlertServiceImplTest {

    @Mock
    private LowStockAlertRepository lowStockAlertRepository;

    @InjectMocks
    private LowStockAlertServiceImpl alertService;

    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        Category category = Category.builder().id(1L).name("Cables").build();
        product = Product.builder()
                .id(10L)
                .sku("CAB-001")
                .name("USB-C Cable")
                .active(true)
                .category(category)
                .build();

        inventory = Inventory.builder()
                .id(100L)
                .product(product)
                .quantity(5)
                .reorderLevel(10)
                .build();
    }

    @Test
    void evaluateInventory_whenLowStockAndNoOpenAlert_createsActiveAlert() {
        when(lowStockAlertRepository.findFirstByProductIdAndStatusInOrderByCreatedAtDesc(
                eq(10L), anyCollection())).thenReturn(Optional.empty());

        alertService.evaluateInventory(inventory);

        ArgumentCaptor<LowStockAlert> captor = ArgumentCaptor.forClass(LowStockAlert.class);
        verify(lowStockAlertRepository).save(captor.capture());
        LowStockAlert created = captor.getValue();
        assertThat(created.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(created.getCurrentQuantity()).isEqualTo(5);
        assertThat(created.getReorderLevel()).isEqualTo(10);
        assertThat(created.getMessage()).contains("CAB-001");
    }

    @Test
    void evaluateInventory_whenStockReplenished_resolvesOpenAlerts() {
        inventory.setQuantity(25);
        LowStockAlert existing = LowStockAlert.builder()
                .id(1L)
                .product(product)
                .currentQuantity(5)
                .reorderLevel(10)
                .status(AlertStatus.ACTIVE)
                .message("Low stock")
                .build();

        when(lowStockAlertRepository.findByProductIdAndStatusIn(eq(10L), anyCollection()))
                .thenReturn(List.of(existing));

        alertService.evaluateInventory(inventory);

        assertThat(existing.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(existing.getResolvedAt()).isNotNull();
        verify(lowStockAlertRepository).saveAll(List.of(existing));
    }

    @Test
    void acknowledgeAlert_activeAlert_transitionsToAcknowledged() {
        LowStockAlert alert = LowStockAlert.builder()
                .id(1L)
                .product(product)
                .currentQuantity(4)
                .reorderLevel(10)
                .status(AlertStatus.ACTIVE)
                .message("Low stock")
                .build();

        when(lowStockAlertRepository.findWithProductById(1L)).thenReturn(Optional.of(alert));
        when(lowStockAlertRepository.save(any(LowStockAlert.class))).thenAnswer(inv -> inv.getArgument(0));

        LowStockAlertResponse response = alertService.acknowledgeAlert(
                1L, AcknowledgeAlertRequest.builder().acknowledgedBy("manager").build());

        assertThat(response.getStatus()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(response.getAcknowledgedBy()).isEqualTo("manager");
        assertThat(response.getAcknowledgedAt()).isNotNull();
    }

    @Test
    void acknowledgeAlert_resolvedAlert_throwsInvalidOperationException() {
        LowStockAlert alert = LowStockAlert.builder()
                .id(1L)
                .product(product)
                .status(AlertStatus.RESOLVED)
                .build();
        when(lowStockAlertRepository.findWithProductById(1L)).thenReturn(Optional.of(alert));

        assertThatThrownBy(() -> alertService.acknowledgeAlert(
                1L, AcknowledgeAlertRequest.builder().acknowledgedBy("manager").build()))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("already resolved");
    }
}
