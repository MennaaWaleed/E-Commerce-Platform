package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.AdjustStockRequest;
import com.ecommerce.inventory.dto.PagedResponse;
import com.ecommerce.inventory.dto.SetStockRequest;
import com.ecommerce.inventory.dto.StockItemResponse;
import com.ecommerce.inventory.service.AdminInventoryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Admin endpoints for viewing and updating product stock quantities.
 */
@RestController
@RequestMapping("/api/v1/admin/inventory")
public class AdminInventoryController {

    private final AdminInventoryService adminInventoryService;

    public AdminInventoryController(AdminInventoryService adminInventoryService) {
        this.adminInventoryService = adminInventoryService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<StockItemResponse>> listStock(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(adminInventoryService.listStock(page, size));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<StockItemResponse> getStock(@PathVariable UUID productId) {
        return ResponseEntity.ok(adminInventoryService.getStock(productId));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<StockItemResponse> setStock(@PathVariable UUID productId,
                                                      @Valid @RequestBody SetStockRequest request) {
        return ResponseEntity.ok(adminInventoryService.setStock(productId, request.availableQty()));
    }

    @PostMapping("/{productId}/adjust")
    public ResponseEntity<StockItemResponse> adjustStock(@PathVariable UUID productId,
                                                         @Valid @RequestBody AdjustStockRequest request) {
        return ResponseEntity.ok(adminInventoryService.adjustStock(productId, request.delta()));
    }
}
