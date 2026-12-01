package com.inventory.repository.spec;

import com.inventory.entity.Inventory;
import com.inventory.entity.Product;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class ProductSpecification {

    private ProductSpecification() {
    }

    public static Specification<Product> withFilters(
            String keyword,
            Long categoryId,
            Long supplierId,
            Boolean active,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean lowStockOnly) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("sku")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)
                ));
            }

            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }

            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }

            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }

            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("unitPrice"), minPrice));
            }

            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("unitPrice"), maxPrice));
            }

            if (Boolean.TRUE.equals(lowStockOnly)) {
                Join<Product, Inventory> inventoryJoin = root.join("inventory", JoinType.INNER);
                predicates.add(cb.lessThanOrEqualTo(
                        inventoryJoin.get("quantity"), inventoryJoin.get("reorderLevel")));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
