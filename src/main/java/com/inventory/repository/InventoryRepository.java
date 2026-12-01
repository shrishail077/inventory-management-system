package com.inventory.repository;

import com.inventory.entity.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @EntityGraph(attributePaths = {"product", "product.category", "product.supplier"})
    Optional<Inventory> findByProductId(Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i JOIN FETCH i.product p WHERE p.id = :productId")
    Optional<Inventory> findByProductIdForUpdate(@Param("productId") Long productId);

    @Query(value = """
            SELECT i FROM Inventory i
            JOIN FETCH i.product p
            JOIN FETCH p.category
            WHERE p.active = true AND i.quantity <= i.reorderLevel
            """,
            countQuery = """
            SELECT COUNT(i) FROM Inventory i
            JOIN i.product p
            WHERE p.active = true AND i.quantity <= i.reorderLevel
            """)
    Page<Inventory> findLowStockInventories(Pageable pageable);

    @Query(value = """
            SELECT i FROM Inventory i
            JOIN FETCH i.product p
            JOIN FETCH p.category
            """,
            countQuery = "SELECT COUNT(i) FROM Inventory i")
    Page<Inventory> findAllWithProduct(Pageable pageable);
}
