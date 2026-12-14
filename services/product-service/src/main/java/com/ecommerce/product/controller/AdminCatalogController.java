package com.ecommerce.product.controller;

import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.dto.CategoryUpsertRequest;
import com.ecommerce.product.dto.PagedResponse;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.dto.ProductUpsertRequest;
import com.ecommerce.product.dto.StatusUpdateRequest;
import com.ecommerce.product.service.AdminCatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Admin endpoints for managing categories and products.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminCatalogController {

    private final AdminCatalogService adminCatalogService;

    public AdminCatalogController(AdminCatalogService adminCatalogService) {
        this.adminCatalogService = adminCatalogService;
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryResponse>> listCategories() {
        return ResponseEntity.ok(adminCatalogService.listAllCategories());
    }

    @PostMapping("/categories")
    public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CategoryUpsertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminCatalogService.createCategory(request));
    }

    @PutMapping("/categories/{categoryId}")
    public ResponseEntity<CategoryResponse> updateCategory(@PathVariable UUID categoryId,
                                                           @Valid @RequestBody CategoryUpsertRequest request) {
        return ResponseEntity.ok(adminCatalogService.updateCategory(categoryId, request));
    }

    @PatchMapping("/categories/{categoryId}/status")
    public ResponseEntity<CategoryResponse> updateCategoryStatus(@PathVariable UUID categoryId,
                                                                 @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(adminCatalogService.updateCategoryStatus(categoryId, request.active()));
    }

    @GetMapping("/products")
    public ResponseEntity<PagedResponse<ProductResponse>> listProducts(
            @RequestParam(value = "active", required = false) Boolean active,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(adminCatalogService.listAdminProducts(active, categoryId, query, page, size));
    }

    @PostMapping("/products")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductUpsertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminCatalogService.createProduct(request));
    }

    @PutMapping("/products/{productId}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable UUID productId,
                                                         @Valid @RequestBody ProductUpsertRequest request) {
        return ResponseEntity.ok(adminCatalogService.updateProduct(productId, request));
    }

    @PatchMapping("/products/{productId}/status")
    public ResponseEntity<ProductResponse> updateProductStatus(@PathVariable UUID productId,
                                                               @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(adminCatalogService.updateProductStatus(productId, request.active()));
    }
}
