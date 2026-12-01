package com.inventory.service;

import com.inventory.dto.inventory.InventoryResponse;
import com.inventory.dto.inventory.InventorySettingsRequest;
import com.inventory.dto.inventory.StockAdjustmentRequest;
import com.inventory.dto.inventory.StockOperationRequest;
import com.inventory.entity.Category;
import com.inventory.entity.Inventory;
import com.inventory.entity.Product;
import com.inventory.entity.StockMovement;
import com.inventory.entity.enums.MovementType;
import com.inventory.exception.InsufficientStockException;
import com.inventory.exception.InvalidOperationException;
import com.inventory.repository.InventoryRepository;
import com.inventory.repository.StockMovementRepository;
import com.inventory.service.impl.InventoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private LowStockAlertService lowStockAlertService;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        Category category = Category.builder().id(1L).name("Electronics").active(true).build();
        product = Product.builder()
                .id(10L)
                .sku("SKU-100")
                .name("Wireless Mouse")
                .unitPrice(BigDecimal.valueOf(25.00))
                .active(true)
                .category(category)
                .build();

        inventory = Inventory.builder()
                .id(100L)
                .product(product)
                .quantity(20)
                .reorderLevel(10)
                .maxStockLevel(100)
                .warehouseLocation("A-01")
                .build();
        product.setInventory(inventory);
    }

    @Test
    void stockIn_increasesQuantityAndRecordsMovement() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        StockOperationRequest request = StockOperationRequest.builder()
                .productId(10L)
                .quantity(15)
                .referenceNumber("REF-001")
                .notes("Restock batch")
                .performedBy("alice")
                .build();

        InventoryResponse response = inventoryService.stockIn(request);

        assertThat(response.getQuantity()).isEqualTo(35);
        assertThat(response.isLowStock()).isFalse();

        ArgumentCaptor<StockMovement> movementCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(movementCaptor.capture());
        StockMovement movement = movementCaptor.getValue();
        assertThat(movement.getMovementType()).isEqualTo(MovementType.STOCK_IN);
        assertThat(movement.getQuantityChange()).isEqualTo(15);
        assertThat(movement.getPreviousQuantity()).isEqualTo(20);
        assertThat(movement.getNewQuantity()).isEqualTo(35);
        assertThat(movement.getPerformedBy()).isEqualTo("alice");
        verify(lowStockAlertService).evaluateInventory(inventory);
    }

    @Test
    void stockOut_decreasesQuantityAndTriggersLowStockEvaluation() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        StockOperationRequest request = StockOperationRequest.builder()
                .productId(10L)
                .quantity(12)
                .notes("Customer shipment")
                .build();

        InventoryResponse response = inventoryService.stockOut(request);

        assertThat(response.getQuantity()).isEqualTo(8);
        assertThat(response.isLowStock()).isTrue();

        ArgumentCaptor<StockMovement> movementCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(movementCaptor.capture());
        assertThat(movementCaptor.getValue().getMovementType()).isEqualTo(MovementType.STOCK_OUT);
        assertThat(movementCaptor.getValue().getQuantityChange()).isEqualTo(-12);
        verify(lowStockAlertService).evaluateInventory(inventory);
    }

    @Test
    void stockOut_exceedingAvailableQuantity_throwsInsufficientStockException() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));

        StockOperationRequest request = StockOperationRequest.builder()
                .productId(10L)
                .quantity(25)
                .build();

        assertThatThrownBy(() -> inventoryService.stockOut(request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Available: 20, Requested: 25");

        assertThat(inventory.getQuantity()).isEqualTo(20);
        verify(inventoryRepository, never()).save(any());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void stockOut_inactiveProduct_throwsInvalidOperationException() {
        product.setActive(false);
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));

        StockOperationRequest request = StockOperationRequest.builder()
                .productId(10L)
                .quantity(5)
                .build();

        assertThatThrownBy(() -> inventoryService.stockOut(request))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("inactive product");
    }

    @Test
    void adjustStock_recordsDeltaMovement() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        StockAdjustmentRequest request = StockAdjustmentRequest.builder()
                .productId(10L)
                .newQuantity(16)
                .notes("Damaged units removed during cycle count")
                .performedBy("auditor")
                .build();

        InventoryResponse response = inventoryService.adjustStock(request);

        assertThat(response.getQuantity()).isEqualTo(16);
        ArgumentCaptor<StockMovement> movementCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).save(movementCaptor.capture());
        assertThat(movementCaptor.getValue().getMovementType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(movementCaptor.getValue().getQuantityChange()).isEqualTo(-4);
    }

    @Test
    void adjustStock_withUnchangedQuantity_throwsInvalidOperationException() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));

        StockAdjustmentRequest request = StockAdjustmentRequest.builder()
                .productId(10L)
                .newQuantity(20)
                .notes("No change")
                .build();

        assertThatThrownBy(() -> inventoryService.adjustStock(request))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("identical");
    }

    @Test
    void updateInventorySettings_maxLessThanReorder_throwsInvalidOperationException() {
        when(inventoryRepository.findByProductIdForUpdate(10L)).thenReturn(Optional.of(inventory));

        InventorySettingsRequest request = InventorySettingsRequest.builder()
                .reorderLevel(50)
                .maxStockLevel(20)
                .build();

        assertThatThrownBy(() -> inventoryService.updateInventorySettings(10L, request))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("Max stock level");
    }
}
