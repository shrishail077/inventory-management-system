package com.inventory.repository.spec;

import com.inventory.entity.PurchaseOrder;
import com.inventory.entity.enums.PurchaseOrderStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class PurchaseOrderSpecification {

    private PurchaseOrderSpecification() {
    }

    public static Specification<PurchaseOrder> withFilters(
            String orderNumber,
            Long supplierId,
            PurchaseOrderStatus status,
            LocalDate fromDate,
            LocalDate toDate) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (orderNumber != null && !orderNumber.isBlank()) {
                String pattern = "%" + orderNumber.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("orderNumber")), pattern));
            }

            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), fromDate));
            }

            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("orderDate"), toDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
