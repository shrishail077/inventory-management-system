package com.inventory.repository;

import com.inventory.entity.PurchaseOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {

    boolean existsByOrderNumberIgnoreCase(String orderNumber);

    boolean existsBySupplierId(Long supplierId);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM PurchaseOrderItem i WHERE i.product.id = :productId")
    boolean existsItemByProductId(@Param("productId") Long productId);

    @EntityGraph(attributePaths = {"supplier", "items", "items.product"})
    Optional<PurchaseOrder> findDetailedById(Long id);

    @Override
    @EntityGraph(attributePaths = {"supplier"})
    Page<PurchaseOrder> findAll(Specification<PurchaseOrder> spec, Pageable pageable);
}
