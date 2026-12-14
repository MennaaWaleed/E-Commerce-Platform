package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.AvailabilityRequest;
import com.ecommerce.inventory.dto.AvailabilityResponse;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;
import com.ecommerce.inventory.dto.ReservationResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Internal endpoints for catalog availability checks and atomic checkout stock operations.
 */
@RestController
@RequestMapping("/internal/inventory")
public class InternalInventoryController {

    private final InventoryService inventoryService;

    public InternalInventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/availability")
    public ResponseEntity<AvailabilityResponse> availability(@RequestBody(required = false) AvailabilityRequest request) {
        List<java.util.UUID> productIds = request != null ? request.productIds() : List.of();
        return ResponseEntity.ok(new AvailabilityResponse(inventoryService.getAvailability(productIds)));
    }

    @PostMapping("/reserve")
    public ResponseEntity<ReservationResponse> reserve(@Valid @RequestBody ReserveInventoryRequest request) {
        return ResponseEntity.ok(inventoryService.reserve(request));
    }

    @PostMapping("/release")
    public ResponseEntity<ReservationResponse> release(@RequestBody(required = false) ReleaseInventoryRequest request) {
        return ResponseEntity.ok(inventoryService.release(request));
    }
}
