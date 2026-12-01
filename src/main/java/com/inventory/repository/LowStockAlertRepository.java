package com.inventory.repository;

import com.inventory.entity.LowStockAlert;
import com.inventory.entity.enums.AlertStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LowStockAlertRepository extends JpaRepository<LowStockAlert, Long> {

    @EntityGraph(attributePaths = {"product", "product.category"})
    Page<LowStockAlert> findByStatus(AlertStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "product.category"})
    Page<LowStockAlert> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"product", "product.category"})
    Optional<LowStockAlert> findWithProductById(Long id);

    Optional<LowStockAlert> findFirstByProductIdAndStatusInOrderByCreatedAtDesc(
            Long productId, Collection<AlertStatus> statuses);

    List<LowStockAlert> findByProductIdAndStatusIn(Long productId, Collection<AlertStatus> statuses);

    void deleteByProductId(Long productId);
}
