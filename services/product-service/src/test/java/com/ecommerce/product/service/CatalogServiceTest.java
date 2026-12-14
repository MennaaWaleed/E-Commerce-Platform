package com.ecommerce.product.service;

import com.ecommerce.product.client.InventoryAvailabilityItem;
import com.ecommerce.product.client.InventoryAvailabilityStatus;
import com.ecommerce.product.client.InventoryClient;
import com.ecommerce.product.domain.Category;
import com.ecommerce.product.domain.Product;
import com.ecommerce.product.dto.BulkProductItemResponse;
import com.ecommerce.product.dto.PagedResponse;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.exception.ResourceNotFoundException;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InventoryClient inventoryClient;

    private CatalogService catalogService;

    @BeforeEach
    void setUp() {
        catalogService = new CatalogService(categoryRepository, productRepository, inventoryClient);
    }

    @Test
    void searchActiveProductsCombinesInventoryAvailabilityAndDegradesUnknownWhenMissing() {
        Category category = new Category(UUID.randomUUID(), "Electronics", "electronics", null, true);
        Product inStockProduct = new Product(
                UUID.randomUUID(), category, "SKU-1", "Phone", "phone", "Smart phone",
                new BigDecimal("15000.00"), "EGP", null, true
        );
        Product unknownStockProduct = new Product(
                UUID.randomUUID(), category, "SKU-2", "Tablet", "tablet", "Tablet device",
                new BigDecimal("12000.00"), "EGP", null, true
        );

        when(productRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(inStockProduct, unknownStockProduct)));
        when(inventoryClient.fetchAvailability(List.of(inStockProduct.getId(), unknownStockProduct.getId())))
                .thenReturn(Map.of(
                        inStockProduct.getId(),
                        new InventoryAvailabilityItem(inStockProduct.getId(), 4, true)
                ));

        PagedResponse<ProductResponse> result = catalogService.searchActiveProducts(
                "phone", null, null, null, null, "price_asc", -1, 500
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("priceAmount").getDirection())
                .isEqualTo(Sort.Direction.ASC);

        assertThat(result.items()).hasSize(2);
        assertThat(result.items().get(0).availabilityStatus()).isEqualTo(InventoryAvailabilityStatus.IN_STOCK);
        assertThat(result.items().get(0).availableQty()).isEqualTo(4);
        assertThat(result.items().get(1).availabilityStatus()).isEqualTo(InventoryAvailabilityStatus.UNKNOWN);
        assertThat(result.items().get(1).availableQty()).isNull();
    }

    @Test
    void getActiveProductThrows404WhenNotFoundOrInactive() {
        UUID missingId = UUID.randomUUID();
        when(productRepository.findActiveById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalogService.getActiveProduct(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getProductsBulkMarksProductInactiveIfCategoryIsArchived() {
        Category archivedCategory = new Category(UUID.randomUUID(), "Archived", "archived", null, false);
        Product product = new Product(
                UUID.randomUUID(), archivedCategory, "SKU-OLD", "Old Item", "old-item", null,
                new BigDecimal("250.00"), "EGP", null, true
        );
        when(productRepository.findAllByIdIn(List.of(product.getId()))).thenReturn(List.of(product));

        List<BulkProductItemResponse> items = catalogService.getProductsBulk(List.of(product.getId()));

        assertThat(items).hasSize(1);
        assertThat(items.get(0).active()).isFalse();
        assertThat(items.get(0).priceAmount()).isEqualByComparingTo("250.00");
    }
}
