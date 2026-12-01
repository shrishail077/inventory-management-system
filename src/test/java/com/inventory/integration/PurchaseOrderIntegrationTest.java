package com.inventory.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.dto.category.CategoryRequest;
import com.inventory.dto.product.ProductRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderItemRequest;
import com.inventory.dto.purchaseorder.PurchaseOrderRequest;
import com.inventory.dto.purchaseorder.ReceiveItemRequest;
import com.inventory.dto.purchaseorder.ReceivePurchaseOrderRequest;
import com.inventory.dto.supplier.SupplierRequest;
import com.inventory.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PurchaseOrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LowStockAlertRepository lowStockAlertRepository;

    @Autowired
    private StockMovementRepository stockMovementRepository;

    @Autowired
    private PurchaseOrderRepository purchaseOrderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @BeforeEach
    void cleanDatabase() {
        lowStockAlertRepository.deleteAll();
        stockMovementRepository.deleteAll();
        purchaseOrderRepository.deleteAll();
        productRepository.deleteAll();
        supplierRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void purchaseOrderPartialAndFullReceiveUpdatesInventoryAndMovements() throws Exception {
        // Setup Category, Supplier, and Low-Stock Product
        Long categoryId = createCategory("Networking");
        Long supplierId = createSupplier("SUP-NET", "NetGear Distributors", "net@dist.com");
        Long productId = createProduct("RTR-500", "Enterprise Router", categoryId, supplierId, 2, 5);

        // Create Purchase Order for 10 units
        PurchaseOrderRequest poReq = PurchaseOrderRequest.builder()
                .supplierId(supplierId)
                .expectedDeliveryDate(LocalDate.now().plusDays(7))
                .notes("Quarterly router restock")
                .items(List.of(PurchaseOrderItemRequest.builder()
                        .productId(productId)
                        .orderedQuantity(10)
                        .unitCost(BigDecimal.valueOf(120.00))
                        .build()))
                .build();

        MvcResult poRes = mockMvc.perform(post("/api/v1/purchase-orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalAmount").value(1200.00))
                .andReturn();

        JsonNode poJson = objectMapper.readTree(poRes.getResponse().getContentAsString());
        Long poId = poJson.get("id").asLong();
        Long poItemId = poJson.get("items").get(0).get("id").asLong();

        // Submit and Approve PO
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/submit", poId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mockMvc.perform(post("/api/v1/purchase-orders/{id}/approve", poId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Partial Receive: 3 units (stock becomes 2 + 3 = 5, still <= reorderLevel 5)
        ReceivePurchaseOrderRequest partialReceive = ReceivePurchaseOrderRequest.builder()
                .receivedBy("dock-team")
                .notes("Batch 1 arrived")
                .items(List.of(ReceiveItemRequest.builder().itemId(poItemId).quantityReceived(3).build()))
                .build();

        mockMvc.perform(post("/api/v1/purchase-orders/{id}/receive", poId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partialReceive)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIALLY_RECEIVED"))
                .andExpect(jsonPath("$.items[0].receivedQuantity").value(3))
                .andExpect(jsonPath("$.items[0].remainingQuantity").value(7));

        mockMvc.perform(get("/api/v1/inventory/product/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.lowStock").value(true));

        // Receive remaining 7 units with empty body -> stock becomes 12, PO becomes RECEIVED, alert RESOLVED
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/receive", poId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.items[0].receivedQuantity").value(10))
                .andExpect(jsonPath("$.items[0].remainingQuantity").value(0));

        mockMvc.perform(get("/api/v1/inventory/product/{productId}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(12))
                .andExpect(jsonPath("$.lowStock").value(false));

        // Verify cancelling an already received PO fails with 400
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/cancel", poId))
                .andExpect(status().isBadRequest());

        // Verify PURCHASE_ORDER_RECEIPT movements recorded
        mockMvc.perform(get("/api/v1/stock-movements")
                        .param("productId", productId.toString())
                        .param("movementType", "PURCHASE_ORDER_RECEIPT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    private Long createCategory(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                CategoryRequest.builder().name(name).build())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createSupplier(String code, String name, String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/suppliers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                SupplierRequest.builder().code(code).name(name).email(email).build())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createProduct(String sku, String name, Long categoryId, Long supplierId,
                               int initialStock, int reorderLevel) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ProductRequest.builder()
                                .sku(sku)
                                .name(name)
                                .unitPrice(BigDecimal.valueOf(150.00))
                                .categoryId(categoryId)
                                .supplierId(supplierId)
                                .initialStock(initialStock)
                                .reorderLevel(reorderLevel)
                                .build())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
