package com.ecommerce.inventory.service;

import com.ecommerce.inventory.domain.StockItem;
import com.ecommerce.inventory.dto.StockItemResponse;
import com.ecommerce.inventory.exception.UnprocessableEntityException;
import com.ecommerce.inventory.repository.StockItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInventoryServiceTest {

    @Mock
    private StockItemRepository stockItemRepository;

    private AdminInventoryService adminInventoryService;

    @BeforeEach
    void setUp() {
        adminInventoryService = new AdminInventoryService(stockItemRepository);
    }

    @Test
    void setStockRejectsNegativeQuantityWith422AndSavesValidQuantity() {
        UUID productId = UUID.randomUUID();

        assertThatThrownBy(() -> adminInventoryService.setStock(productId, -1))
                .isInstanceOf(UnprocessableEntityException.class);

        when(stockItemRepository.findByProductIdForUpdate(productId)).thenReturn(Optional.empty());
        when(stockItemRepository.save(any(StockItem.class))).thenAnswer(inv -> inv.getArgument(0));

        StockItemResponse saved = adminInventoryService.setStock(productId, 25);
        assertThat(saved.availableQty()).isEqualTo(25);
        assertThat(saved.inStock()).isTrue();
    }

    @Test
    void adjustStockRejectsNegativeResultWith422() {
        UUID productId = UUID.randomUUID();
        StockItem existing = new StockItem(productId, 3);
        when(stockItemRepository.findByProductIdForUpdate(productId)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> adminInventoryService.adjustStock(productId, -5))
                .isInstanceOf(UnprocessableEntityException.class);

        when(stockItemRepository.save(any(StockItem.class))).thenAnswer(inv -> inv.getArgument(0));
        StockItemResponse adjusted = adminInventoryService.adjustStock(productId, 4);
        assertThat(adjusted.availableQty()).isEqualTo(7);
    }
}
