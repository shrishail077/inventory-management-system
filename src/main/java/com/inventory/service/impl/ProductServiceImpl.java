package com.inventory.service.impl;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.product.ProductRequest;
import com.inventory.dto.product.ProductResponse;
import com.inventory.entity.*;
import com.inventory.entity.enums.MovementType;
import com.inventory.exception.DuplicateResourceException;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.*;
import com.inventory.repository.spec.ProductSpecification;
import com.inventory.service.LowStockAlertService;
import com.inventory.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private static final int DEFAULT_REORDER_LEVEL = 10;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final StockMovementRepository stockMovementRepository;
    private final LowStockAlertRepository lowStockAlertRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final LowStockAlertService lowStockAlertService;

    @Override
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String normalizedSku = request.getSku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new DuplicateResourceException("Product already exists with SKU: " + normalizedSku);
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.getCategoryId()));
        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new InvalidOperationException("Cannot assign product to an inactive category");
        }

        Supplier supplier = resolveSupplier(request.getSupplierId());

        int initialStock = request.getInitialStock() != null ? request.getInitialStock() : 0;
        int reorderLevel = request.getReorderLevel() != null ? request.getReorderLevel() : DEFAULT_REORDER_LEVEL;
        validateStockThresholds(reorderLevel, request.getMaxStockLevel());

        Product product = Product.builder()
                .sku(normalizedSku)
                .name(request.getName().trim())
                .description(request.getDescription())
                .unitPrice(request.getUnitPrice())
                .unitOfMeasure(request.getUnitOfMeasure() != null && !request.getUnitOfMeasure().isBlank()
                        ? request.getUnitOfMeasure().trim().toUpperCase()
                        : "PCS")
                .active(request.getActive() != null ? request.getActive() : true)
                .category(category)
                .supplier(supplier)
                .build();

        Inventory inventory = Inventory.builder()
                .quantity(initialStock)
                .reorderLevel(reorderLevel)
                .maxStockLevel(request.getMaxStockLevel())
                .warehouseLocation(request.getWarehouseLocation())
                .lastRestockedAt(initialStock > 0 ? LocalDateTime.now() : null)
                .build();

        product.assignInventory(inventory);
        Product saved = productRepository.save(product);

        if (initialStock > 0) {
            StockMovement initialMovement = StockMovement.builder()
                    .product(saved)
                    .movementType(MovementType.STOCK_IN)
                    .quantityChange(initialStock)
                    .previousQuantity(0)
                    .newQuantity(initialStock)
                    .referenceType("INITIAL_STOCK")
                    .notes("Initial stock on product creation")
                    .performedBy("SYSTEM")
                    .build();
            stockMovementRepository.save(initialMovement);
        }

        lowStockAlertService.evaluateInventory(saved.getInventory());
        log.info("Created product id={}, sku={}, initialStock={}", saved.getId(), saved.getSku(), initialStock);
        return DtoMapper.toProductResponse(saved);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        String normalizedSku = request.getSku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, id)) {
            throw new DuplicateResourceException("Product already exists with SKU: " + normalizedSku);
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.getCategoryId()));
        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new InvalidOperationException("Cannot assign product to an inactive category");
        }

        Supplier supplier = resolveSupplier(request.getSupplierId());

        product.setSku(normalizedSku);
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setUnitPrice(request.getUnitPrice());
        if (request.getUnitOfMeasure() != null && !request.getUnitOfMeasure().isBlank()) {
            product.setUnitOfMeasure(request.getUnitOfMeasure().trim().toUpperCase());
        }
        if (request.getActive() != null) {
            product.setActive(request.getActive());
        }
        product.setCategory(category);
        product.setSupplier(supplier);

        Inventory inventory = product.getInventory();
        if (inventory != null) {
            int reorderLevel = request.getReorderLevel() != null
                    ? request.getReorderLevel()
                    : inventory.getReorderLevel();
            Integer maxStockLevel = request.getMaxStockLevel() != null
                    ? request.getMaxStockLevel()
                    : inventory.getMaxStockLevel();
            validateStockThresholds(reorderLevel, maxStockLevel);

            inventory.setReorderLevel(reorderLevel);
            inventory.setMaxStockLevel(maxStockLevel);
            if (request.getWarehouseLocation() != null) {
                inventory.setWarehouseLocation(request.getWarehouseLocation());
            }
        }

        Product updated = productRepository.save(product);
        if (updated.getInventory() != null) {
            lowStockAlertService.evaluateInventory(updated.getInventory());
        }

        log.info("Updated product id={}, sku={}", updated.getId(), updated.getSku());
        return DtoMapper.toProductResponse(updated);
    }

    @Override
    public ProductResponse getProductById(Long id) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return DtoMapper.toProductResponse(product);
    }

    @Override
    public PagedResponse<ProductResponse> searchProducts(
            String keyword,
            Long categoryId,
            Long supplierId,
            Boolean active,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean lowStockOnly,
            Pageable pageable) {

        Page<ProductResponse> page = productRepository
                .findAll(ProductSpecification.withFilters(
                        keyword, categoryId, supplierId, active, minPrice, maxPrice, lowStockOnly), pageable)
                .map(DtoMapper::toProductResponse);

        return PagedResponse.from(page);
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        Product product = productRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        if (purchaseOrderRepository.existsItemByProductId(id)) {
            throw new InvalidOperationException(
                    "Cannot delete product SKU '" + product.getSku()
                            + "' because it is referenced in purchase orders. Deactivate it instead.");
        }

        lowStockAlertRepository.deleteByProductId(id);
        stockMovementRepository.deleteByProductId(id);
        productRepository.delete(product);
        log.info("Deleted product id={}, sku={}", id, product.getSku());
    }

    private Supplier resolveSupplier(Long supplierId) {
        if (supplierId == null) {
            return null;
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", supplierId));
        if (!Boolean.TRUE.equals(supplier.getActive())) {
            throw new InvalidOperationException("Cannot assign an inactive supplier to a product");
        }
        return supplier;
    }

    private void validateStockThresholds(int reorderLevel, Integer maxStockLevel) {
        if (maxStockLevel != null && maxStockLevel < reorderLevel) {
            throw new InvalidOperationException("Max stock level cannot be less than reorder level");
        }
    }
}
