package com.ecommerce.product.repository;

import com.ecommerce.product.domain.Product;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * JPA Specifications for catalog filtering and search.
 */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> storefrontFilter(String query,
                                                          UUID categoryId,
                                                          String categorySlug,
                                                          BigDecimal minPrice,
                                                          BigDecimal maxPrice) {
        return (root, cq, cb) -> {
            var category = root.join("category", JoinType.INNER);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.isTrue(category.get("active")));

            if (categoryId != null) {
                predicates.add(cb.equal(category.get("id"), categoryId));
            }
            if (StringUtils.hasText(categorySlug)) {
                predicates.add(cb.equal(cb.lower(category.get("slug")), categorySlug.trim().toLowerCase(Locale.ROOT)));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("priceAmount"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("priceAmount"), maxPrice));
            }
            if (StringUtils.hasText(query)) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                Predicate byName = cb.like(cb.lower(root.get("name")), pattern);
                Predicate byDescription = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                Predicate bySku = cb.like(cb.lower(root.get("sku")), pattern);
                predicates.add(cb.or(byName, byDescription, bySku));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Product> adminFilter(Boolean active, UUID categoryId, String query) {
        return (root, cq, cb) -> {
            var category = root.join("category", JoinType.INNER);
            List<Predicate> predicates = new ArrayList<>();
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(category.get("id"), categoryId));
            }
            if (StringUtils.hasText(query)) {
                String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("sku")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
