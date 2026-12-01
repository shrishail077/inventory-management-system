package com.inventory.repository;

import com.inventory.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    boolean existsByCategoryId(Long categoryId);

    boolean existsBySupplierId(Long supplierId);

    @EntityGraph(attributePaths = {"category", "supplier", "inventory"})
    Optional<Product> findWithDetailsById(Long id);

    @Override
    @EntityGraph(attributePaths = {"category", "supplier", "inventory"})
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            JOIN FETCH p.category
            JOIN FETCH p.inventory i
            LEFT JOIN FETCH p.supplier
            WHERE p.active = true AND i.quantity <= i.reorderLevel
            ORDER BY i.quantity ASC
            """)
    List<Product> findLowStockProducts();
}
