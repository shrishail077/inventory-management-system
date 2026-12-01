package com.inventory.service;

import com.inventory.dto.purchaseorder.PurchaseOrderItemRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderResponse;
import com.inventory.dto.purchaseorder.ReceiveItemRequest;
import com.inventory.dto.purchaseorder.ReceivePurchaseOrderRequest;
import com.inventory.entity.Product;
import com.inventory.entity.PurchaseOrder;
import com.inventory.entity.PurchaseOrderItem;
import com.inventory.entity.Supplier;
import com.inventory.entity.enums.PurchaseOrderStatus;
import com.inventory.exception.InvalidOperationException;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.PurchaseOrderRepository;
import com.inventory.repository.SupplierRepository;
import com.inventory.service.impl.PurchaseOrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceImplTest {

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InventoryService inventoryService;

    @InjectMocks
    private PurchaseOrderServiceImpl purchaseOrderService;

    private Supplier supplier;
    private Product product;

    @BeforeEach
    void setUp() {
        supplier = Supplier.builder()
                .id(1L)
                .code("SUP-01")
                .name("Tech Distributors")
                .email("orders@techdist.com")
                .active(true)
                .build();

        product = Product.builder()
                .id(10L)
                .sku("SKU-100")
                .name("Mechanical Keyboard")
                .unitPrice(BigDecimal.valueOf(80.00))
                .active(true)
                .build();
    }

    @Test
    void createPurchaseOrder_calculatesTotalAndSetsDraftStatus() {
        when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(purchaseOrderRepository.existsByOrderNumberIgnoreCase(anyString())).thenReturn(false);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder po = inv.getArgument(0);
            po.setId(50L);
            return po;
        });

        PurchaseOrderRequest request = PurchaseOrderRequest.builder()
                .supplierId(1L)
                .expectedDeliveryDate(LocalDate.now().plusDays(5))
                .items(List.of(PurchaseOrderItemRequest.builder()
                        .productId(10L)
                        .orderedQuantity(5)
                        .unitCost(BigDecimal.valueOf(60.00))
                        .build()))
                .build();

        PurchaseOrderResponse response = purchaseOrderService.createPurchaseOrder(request);

        assertThat(response.getId()).isEqualTo(50L);
        assertThat(response.getStatus()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(response.getTotalAmount()).isEqualByComparingTo("300.00");
        assertThat(response.getItems()).hasSize(1);
    }

    @Test
    void createPurchaseOrder_duplicateProductLines_throwsInvalidOperationException() {
        when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));

        PurchaseOrderRequest request = PurchaseOrderRequest.builder()
                .supplierId(1L)
                .items(List.of(
                        PurchaseOrderItemRequest.builder().productId(10L).orderedQuantity(2).build(),
                        PurchaseOrderItemRequest.builder().productId(10L).orderedQuantity(3).build()
                ))
                .build();

        assertThatThrownBy(() -> purchaseOrderService.createPurchaseOrder(request))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("Duplicate product ID");
    }

    @Test
    void approvePurchaseOrder_whenDraft_throwsInvalidOperationException() {
        PurchaseOrder order = PurchaseOrder.builder()
                .id(50L)
                .orderNumber("PO-20261201-ABC123")
                .supplier(supplier)
                .status(PurchaseOrderStatus.DRAFT)
                .build();
        when(purchaseOrderRepository.findDetailedById(50L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> purchaseOrderService.approvePurchaseOrder(50L))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("SUBMITTED");
    }

    @Test
    void receivePurchaseOrder_fullReceipt_updatesInventoryAndSetsReceived() {
        PurchaseOrder order = buildApprovedOrder(10);
        when(purchaseOrderRepository.findDetailedById(50L)).thenReturn(Optional.of(order));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseOrderResponse response = purchaseOrderService.receivePurchaseOrder(50L, null);

        assertThat(response.getStatus()).isEqualTo(PurchaseOrderStatus.RECEIVED);
        assertThat(response.getReceivedDate()).isNotNull();
        verify(inventoryService).receivePurchaseOrderStock(
                eq(product), eq(10), eq(50L), eq("PO-20261201-ABC123"), isNull(), isNull());
    }

    @Test
    void receivePurchaseOrder_partialReceipt_setsPartiallyReceived() {
        PurchaseOrder order = buildApprovedOrder(10);
        when(purchaseOrderRepository.findDetailedById(50L)).thenReturn(Optional.of(order));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        ReceivePurchaseOrderRequest request = ReceivePurchaseOrderRequest.builder()
                .receivedBy("warehouse-1")
                .items(List.of(ReceiveItemRequest.builder().itemId(500L).quantityReceived(4).build()))
                .build();

        PurchaseOrderResponse response = purchaseOrderService.receivePurchaseOrder(50L, request);

        assertThat(response.getStatus()).isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        assertThat(response.getItems().get(0).getReceivedQuantity()).isEqualTo(4);
        assertThat(response.getItems().get(0).getRemainingQuantity()).isEqualTo(6);
        verify(inventoryService).receivePurchaseOrderStock(
                eq(product), eq(4), eq(50L), eq("PO-20261201-ABC123"), eq("warehouse-1"), isNull());
    }

    @Test
    void receivePurchaseOrder_overReceive_throwsInvalidOperationException() {
        PurchaseOrder order = buildApprovedOrder(10);
        when(purchaseOrderRepository.findDetailedById(50L)).thenReturn(Optional.of(order));

        ReceivePurchaseOrderRequest request = ReceivePurchaseOrderRequest.builder()
                .items(List.of(ReceiveItemRequest.builder().itemId(500L).quantityReceived(12).build()))
                .build();

        assertThatThrownBy(() -> purchaseOrderService.receivePurchaseOrder(50L, request))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("only 10 remaining");

        verify(inventoryService, never()).receivePurchaseOrderStock(any(), anyInt(), any(), any(), any(), any());
    }

    private PurchaseOrder buildApprovedOrder(int orderedQty) {
        PurchaseOrder order = PurchaseOrder.builder()
                .id(50L)
                .orderNumber("PO-20261201-ABC123")
                .supplier(supplier)
                .status(PurchaseOrderStatus.APPROVED)
                .orderDate(LocalDate.now())
                .totalAmount(BigDecimal.valueOf(60.00 * orderedQty))
                .build();

        PurchaseOrderItem item = PurchaseOrderItem.builder()
                .id(500L)
                .product(product)
                .orderedQuantity(orderedQty)
                .receivedQuantity(0)
                .unitCost(BigDecimal.valueOf(60.00))
                .lineTotal(BigDecimal.valueOf(60.00 * orderedQty))
                .build();
        order.addItem(item);
        return order;
    }
}
