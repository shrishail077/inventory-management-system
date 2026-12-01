package com.inventory.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.dto.alert.AcknowledgeAlertRequest;
import com.inventory.dto.category.CategoryRequest;
import com.inventory.dto.inventory.StockAdjustmentRequest;
import com.inventory.dto.inventory.StockOperationRequest;
import com.inventory.dto.product.ProductRequest;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryWorkflowIntegrationTest {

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
    void endToEndInventoryStockAndAlertLifecycle() throws Exception {
        // 1. Create Category
        CategoryRequest categoryReq = CategoryRequest.builder()
                .name("Peripherals")
                .description("Computer accessories")
                .build();
        MvcResult catRes = mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(categoryReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Peripherals"))
                .andReturn();
        Long categoryId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Create Supplier
        SupplierRequest supplierReq = SupplierRequest.builder()
                .code("SUP-100")
                .name("Global Tech Supply")
                .email("supply@globaltech.com")
                .phone("+1-555-0100")
                .build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/suppliers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supplierReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("SUP-100"))
                .andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Create Product with initial stock = 15, reorderLevel = 10
        ProductRequest productReq = ProductRequest.builder()
                .sku("MOUSE-01")
                .name("Ergonomic Wireless Mouse")
                .unitPrice(BigDecimal.valueOf(39.99))
                .unitOfMeasure("PCS")
                .categoryId(categoryId)
                .supplierId(supplierId)
                .initialStock(15)
                .reorderLevel(10)
                .maxStockLevel(100)
                .warehouseLocation("BIN-A1")
                .build();
        MvcResult prodRes = mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("MOUSE-01"))
                .andExpect(jsonPath("$.currentStock").value(15))
                .andExpect(jsonPath("$.lowStock").value(false))
                .andReturn();
        Long productId = objectMapper.readTree(prodRes.getResponse().getContentAsString()).get("id").asLong();

        // 4. Stock-Out 8 units -> remaining 7 (<= reorderLevel 10) -> triggers ACTIVE low-stock alert
        StockOperationRequest stockOutReq = StockOperationRequest.builder()
                .productId(productId)
                .quantity(8)
                .referenceNumber("ORD-9001")
                .notes("Dispatched to retail store")
                .performedBy("clerk-1")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockOutReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(7))
                .andExpect(jsonPath("$.lowStock").value(true));

        // 5. Verify negative stock prevention (trying to stock-out 10 when only 7 left -> 422)
        StockOperationRequest excessiveOut = StockOperationRequest.builder()
                .productId(productId)
                .quantity(10)
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(excessiveOut)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", containsString("Insufficient stock")));

        // 6. Verify ACTIVE low-stock alert exists and acknowledge it
        MvcResult alertsRes = mockMvc.perform(get("/api/v1/alerts")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].productSku").value("MOUSE-01"))
                .andReturn();
        Long alertId = objectMapper.readTree(alertsRes.getResponse().getContentAsString())
                .get("content").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/alerts/{id}/acknowledge", alertId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                AcknowledgeAlertRequest.builder().acknowledgedBy("ops-lead").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.acknowledgedBy").value("ops-lead"));

        // 7. Stock-In 20 units -> new stock 27 -> automatically resolves alert
        StockOperationRequest stockInReq = StockOperationRequest.builder()
                .productId(productId)
                .quantity(20)
                .referenceNumber("RESTK-500")
                .performedBy("receiver-1")
                .build();
        mockMvc.perform(post("/api/v1/inventory/stock-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stockInReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(27))
                .andExpect(jsonPath("$.lowStock").value(false));

        mockMvc.perform(get("/api/v1/alerts/{id}", alertId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());

        // 8. Stock adjustment to 25
        StockAdjustmentRequest adjustReq = StockAdjustmentRequest.builder()
                .productId(productId)
                .newQuantity(25)
                .notes("Physical audit count")
                .performedBy("auditor")
                .build();
        mockMvc.perform(post("/api/v1/inventory/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjustReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(25));

        // 9. Verify Stock Movement History contains all 4 movements (Initial + Out + In + Adjust)
        mockMvc.perform(get("/api/v1/stock-movements/product/{productId}", productId)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void searchSortingPaginationAndValidation() throws Exception {
        CategoryRequest categoryReq = CategoryRequest.builder().name("Monitors").build();
        MvcResult catRes = mockMvc.perform(post("/api/v1/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(categoryReq)))
                .andExpect(status().isCreated())
                .andReturn();
        Long categoryId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();

        // Validation failure check (blank SKU, negative price)
        ProductRequest invalidReq = ProductRequest.builder()
                .sku("")
                .name("Invalid")
                .unitPrice(BigDecimal.valueOf(-5))
                .categoryId(categoryId)
                .build();
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.sku").exists())
                .andExpect(jsonPath("$.validationErrors.unitPrice").exists());

        // Create 3 products
        for (int i = 1; i <= 3; i++) {
            ProductRequest req = ProductRequest.builder()
                    .sku("MON-0" + i)
                    .name("Studio Monitor " + i)
                    .unitPrice(BigDecimal.valueOf(100 * i))
                    .categoryId(categoryId)
                    .initialStock(i == 1 ? 3 : 25)
                    .reorderLevel(5)
                    .build();
            mockMvc.perform(post("/api/v1/products")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated());
        }

        // Duplicate SKU -> 409 Conflict
        ProductRequest dupReq = ProductRequest.builder()
                .sku("MON-01")
                .name("Duplicate Monitor")
                .unitPrice(BigDecimal.valueOf(150))
                .categoryId(categoryId)
                .build();
        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupReq)))
                .andExpect(status().isConflict());

        // Search with price filter, sorting desc, and pagination
        mockMvc.perform(get("/api/v1/products")
                        .param("keyword", "Monitor")
                        .param("minPrice", "150")
                        .param("sortBy", "unitPrice")
                        .param("sortDir", "desc")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].sku").value("MON-03"));

        // Filter lowStockOnly=true
        mockMvc.perform(get("/api/v1/products")
                        .param("lowStockOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("MON-01"));

        // Swagger OpenAPI docs check
        MvcResult docsRes = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode openApi = objectMapper.readTree(docsRes.getResponse().getContentAsString());
        assert openApi.has("paths");
    }
}
