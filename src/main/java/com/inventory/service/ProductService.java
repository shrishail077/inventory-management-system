package com.inventory.service;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.product.ProductRequest;
import com.inventory.dto.product.ProductResponse;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface ProductService {

    ProductResponse createProduct(ProductRequest request);

    ProductResponse updateProduct(Long id, ProductRequest request);

    ProductResponse getProductById(Long id);

    PagedResponse<ProductResponse> searchProducts(
            String keyword,
            Long categoryId,
            Long supplierId,
            Boolean active,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean lowStockOnly,
            Pageable pageable);

    void deleteProduct(Long id);
}
