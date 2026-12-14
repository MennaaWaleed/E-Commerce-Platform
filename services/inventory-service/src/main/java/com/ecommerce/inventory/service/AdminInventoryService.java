package com.ecommerce.inventory.service;

import com.ecommerce.inventory.domain.StockItem;
import com.ecommerce.inventory.dto.PagedResponse;
import com.ecommerce.inventory.dto.StockItemResponse;
import com.ecommerce.inventory.exception.ResourceNotFoundException;
import com.ecommerce.inventory.exception.UnprocessableEntityException;
import com.ecommerce.inventory.repository.StockItemRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Admin stock inspection and authoritative quantity management.
 */
@Service
public class AdminInventoryService {

    private final StockItemRepository stockItemRepository;

    public AdminInventoryService(StockItemRepository stockItemRepository) {
        this.stockItemRepository = stockItemRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<StockItemResponse> listStock(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<StockItem> stockPage = stockItemRepository.findAll(
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Order.asc("productId")))
        );
        return PagedResponse.from(stockPage.map(StockItemResponse::from));
    }

    @Transactional(readOnly = true)
    public StockItemResponse getStock(UUID productId) {
        StockItem item = stockItemRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("STOCK_ITEM_NOT_FOUND", "Stock item not found"));
        return StockItemResponse.from(item);
    }

    @Transactional
    public StockItemResponse setStock(UUID productId, Integer availableQty) {
        if (availableQty == null || availableQty < 0) {
            throw new UnprocessableEntityException("INVALID_QUANTITY", "availableQty must be greater than or equal to 0");
        }
        StockItem stockItem = stockItemRepository.findByProductIdForUpdate(productId)
                .map(existing -> {
                    existing.setAvailableQty(availableQty);
                    return existing;
                })
                .orElseGet(() -> new StockItem(productId, availableQty));
        return StockItemResponse.from(stockItemRepository.save(stockItem));
    }

    @Transactional
    public StockItemResponse adjustStock(UUID productId, Integer delta) {
        if (delta == null) {
            throw new UnprocessableEntityException("INVALID_QUANTITY", "delta is required");
        }
        StockItem existing = stockItemRepository.findByProductIdForUpdate(productId).orElse(null);
        int currentQty = existing != null ? existing.getAvailableQty() : 0;
        long nextQtyLong = (long) currentQty + delta;
        if (nextQtyLong < 0 || nextQtyLong > Integer.MAX_VALUE) {
            throw new UnprocessableEntityException(
                    "INVALID_QUANTITY",
                    "Resulting availableQty must be between 0 and " + Integer.MAX_VALUE
            );
        }
        int nextQty = (int) nextQtyLong;
        StockItem target = existing != null ? existing : new StockItem(productId, nextQty);
        target.setAvailableQty(nextQty);
        return StockItemResponse.from(stockItemRepository.save(target));
    }
}
