package com.ecommerce.product.service;

import com.ecommerce.product.client.InventoryAvailabilityItem;
import com.ecommerce.product.client.InventoryClient;
import com.ecommerce.product.domain.Product;
import com.ecommerce.product.dto.BulkProductItemResponse;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.dto.PagedResponse;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.exception.ResourceNotFoundException;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ProductSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Storefront catalog queries and internal bulk lookup.
 */
@Service
public class CatalogService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final InventoryClient inventoryClient;

    public CatalogService(CategoryRepository categoryRepository,
                          ProductRepository productRepository,
                          InventoryClient inventoryClient) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.inventoryClient = inventoryClient;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> searchActiveProducts(String query,
                                                               UUID categoryId,
                                                               String categorySlug,
                                                               BigDecimal minPrice,
                                                               BigDecimal maxPrice,
                                                               String sortParam,
                                                               int page,
                                                               int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, resolveSort(sortParam));

        Page<Product> productPage = productRepository.findAll(
                ProductSpecifications.storefrontFilter(query, categoryId, categorySlug, minPrice, maxPrice),
                pageable
        );

        List<UUID> productIds = productPage.getContent().stream().map(Product::getId).toList();
        Map<UUID, InventoryAvailabilityItem> availability = inventoryClient.fetchAvailability(productIds);

        Page<ProductResponse> responsePage = productPage.map(
                product -> ProductResponse.from(product, availability.get(product.getId()))
        );
        return PagedResponse.from(responsePage);
    }

    @Transactional(readOnly = true)
    public ProductResponse getActiveProduct(UUID productId) {
        Product product = productRepository.findActiveById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));
        Map<UUID, InventoryAvailabilityItem> availability = inventoryClient.fetchAvailability(List.of(product.getId()));
        return ProductResponse.from(product, availability.get(product.getId()));
    }

    @Transactional(readOnly = true)
    public List<BulkProductItemResponse> getProductsBulk(List<UUID> productIds) {
        return productRepository.findAllByIdIn(productIds).stream()
                .map(BulkProductItemResponse::from)
                .toList();
    }

    private static Sort resolveSort(String sortParam) {
        if ("price_asc".equalsIgnoreCase(sortParam)) {
            return Sort.by(Sort.Order.asc("priceAmount"), Sort.Order.desc("createdAt"));
        }
        if ("price_desc".equalsIgnoreCase(sortParam)) {
            return Sort.by(Sort.Order.desc("priceAmount"), Sort.Order.desc("createdAt"));
        }
        return Sort.by(Sort.Order.desc("createdAt"));
    }
}
