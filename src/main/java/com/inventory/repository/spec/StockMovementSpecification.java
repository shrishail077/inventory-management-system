package com.inventory.repository.spec;

import com.inventory.entity.StockMovement;
import com.inventory.entity.enums.MovementType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class StockMovementSpecification {

    private StockMovementSpecification() {
    }

    public static Specification<StockMovement> withFilters(
            Long productId,
            MovementType movementType,
            String referenceNumber,
            LocalDateTime fromDate,
            LocalDateTime toDate) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (productId != null) {
                predicates.add(cb.equal(root.get("product").get("id"), productId));
            }

            if (movementType != null) {
                predicates.add(cb.equal(root.get("movementType"), movementType));
            }

            if (referenceNumber != null && !referenceNumber.isBlank()) {
                String pattern = "%" + referenceNumber.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("referenceNumber")), pattern));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }

            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
