package com.ecommerce.product.service;

import com.ecommerce.product.domain.Category;
import com.ecommerce.product.domain.Product;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.dto.CategoryUpsertRequest;
import com.ecommerce.product.dto.PagedResponse;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.dto.ProductUpsertRequest;
import com.ecommerce.product.exception.ConflictException;
import com.ecommerce.product.exception.ResourceNotFoundException;
import com.ecommerce.product.exception.UnprocessableEntityException;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ProductSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Admin CRUD and soft-archive operations for categories and products.
 */
@Service
public class AdminCatalogService {

    private static final String DEFAULT_CURRENCY = "EGP";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public AdminCatalogService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAllCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse createCategory(CategoryUpsertRequest request) {
        String slug = resolveSlug(request.slug(), request.name());
        if (categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("CATEGORY_SLUG_EXISTS", "Category slug already exists");
        }
        boolean active = request.active() == null || request.active();
        Category category = new Category(
                UUID.randomUUID(),
                request.name().trim(),
                slug,
                trimOrNull(request.description()),
                active
        );
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategory(UUID categoryId, CategoryUpsertRequest request) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));
        String slug = resolveSlug(request.slug(), request.name());
        if (categoryRepository.existsBySlugIgnoreCaseAndIdNot(slug, categoryId)) {
            throw new ConflictException("CATEGORY_SLUG_EXISTS", "Category slug already exists");
        }
        boolean active = request.active() != null ? request.active() : category.isActive();
        category.update(request.name().trim(), slug, trimOrNull(request.description()), active);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategoryStatus(UUID categoryId, boolean active) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));
        category.setActive(active);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> listAdminProducts(Boolean active, UUID categoryId, String query, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<Product> productPage = productRepository.findAll(
                ProductSpecifications.adminFilter(active, categoryId, query),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.desc("createdAt")))
        );
        return PagedResponse.from(productPage.map(p -> ProductResponse.from(p, null)));
    }

    @Transactional
    public ProductResponse createProduct(ProductUpsertRequest request) {
        validatePrice(request.priceAmount());
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        String sku = request.sku().trim();
        String slug = resolveSlug(request.slug(), request.name());
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new ConflictException("PRODUCT_SKU_EXISTS", "Product SKU already exists");
        }
        if (productRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("PRODUCT_SLUG_EXISTS", "Product slug already exists");
        }

        boolean active = request.active() == null || request.active();
        String currency = StringUtils.hasText(request.currency())
                ? request.currency().trim().toUpperCase(Locale.ROOT)
                : DEFAULT_CURRENCY;

        Product product = new Product(
                UUID.randomUUID(),
                category,
                sku,
                request.name().trim(),
                slug,
                trimOrNull(request.description()),
                request.priceAmount(),
                currency,
                trimOrNull(request.imageUrl()),
                active
        );
        return ProductResponse.from(productRepository.save(product), null);
    }

    @Transactional
    public ProductResponse updateProduct(UUID productId, ProductUpsertRequest request) {
        validatePrice(request.priceAmount());
        Product product = productRepository.findByIdWithCategory(productId)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("CATEGORY_NOT_FOUND", "Category not found"));

        String sku = request.sku().trim();
        String slug = resolveSlug(request.slug(), request.name());
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(sku, productId)) {
            throw new ConflictException("PRODUCT_SKU_EXISTS", "Product SKU already exists");
        }
        if (productRepository.existsBySlugIgnoreCaseAndIdNot(slug, productId)) {
            throw new ConflictException("PRODUCT_SLUG_EXISTS", "Product slug already exists");
        }

        boolean active = request.active() != null ? request.active() : product.isActive();
        String currency = StringUtils.hasText(request.currency())
                ? request.currency().trim().toUpperCase(Locale.ROOT)
                : product.getCurrency();

        product.update(
                category,
                sku,
                request.name().trim(),
                slug,
                trimOrNull(request.description()),
                request.priceAmount(),
                currency,
                trimOrNull(request.imageUrl()),
                active
        );
        return ProductResponse.from(productRepository.save(product), null);
    }

    @Transactional
    public ProductResponse updateProductStatus(UUID productId, boolean active) {
        Product product = productRepository.findByIdWithCategory(productId)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found"));
        product.setActive(active);
        return ProductResponse.from(productRepository.save(product), null);
    }

    private static void validatePrice(BigDecimal priceAmount) {
        if (priceAmount == null || priceAmount.signum() < 0) {
            throw new UnprocessableEntityException("INVALID_PRICE", "Product price must be greater than or equal to 0");
        }
    }

    private static String resolveSlug(String explicitSlug, String name) {
        try {
            return SlugUtils.resolveSlug(explicitSlug, name);
        } catch (IllegalArgumentException ex) {
            throw new UnprocessableEntityException("INVALID_SLUG", ex.getMessage());
        }
    }

    private static String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
