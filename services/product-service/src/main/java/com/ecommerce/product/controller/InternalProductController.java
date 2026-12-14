package com.ecommerce.product.controller;

import com.ecommerce.product.dto.BulkProductItemResponse;
import com.ecommerce.product.dto.BulkProductRequest;
import com.ecommerce.product.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Internal endpoints for service-to-service authoritative product lookups.
 */
@RestController
@RequestMapping("/internal/products")
public class InternalProductController {

    private final CatalogService catalogService;

    public InternalProductController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkProductListResponse> bulkLookup(@Valid @RequestBody BulkProductRequest request) {
        return ResponseEntity.ok(new BulkProductListResponse(catalogService.getProductsBulk(request.productIds())));
    }

    public record BulkProductListResponse(List<BulkProductItemResponse> items) {
    }
}
