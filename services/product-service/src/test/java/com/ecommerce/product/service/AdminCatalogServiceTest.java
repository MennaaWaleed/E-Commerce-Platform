package com.ecommerce.product.service;

import com.ecommerce.product.domain.Category;
import com.ecommerce.product.domain.Product;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.dto.CategoryUpsertRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.dto.ProductUpsertRequest;
import com.ecommerce.product.exception.ConflictException;
import com.ecommerce.product.exception.UnprocessableEntityException;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminCatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    private AdminCatalogService adminCatalogService;

    @BeforeEach
    void setUp() {
        adminCatalogService = new AdminCatalogService(categoryRepository, productRepository);
    }

    @Test
    void createCategoryNormalizesSlugAndRejectsDuplicates() {
        when(categoryRepository.existsBySlugIgnoreCase("smart-home")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryResponse created = adminCatalogService.createCategory(
                new CategoryUpsertRequest("Smart Home!", null, "Connected devices", null)
        );
        assertThat(created.slug()).isEqualTo("smart-home");
        assertThat(created.active()).isTrue();

        when(categoryRepository.existsBySlugIgnoreCase("smart-home")).thenReturn(true);
        assertThatThrownBy(() -> adminCatalogService.createCategory(
                new CategoryUpsertRequest("Smart Home", "smart-home", null, true)
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void createProductRejectsNegativePriceWith422AndDuplicateSkuWith409() {
        UUID categoryId = UUID.randomUUID();
        assertThatThrownBy(() -> adminCatalogService.createProduct(
                new ProductUpsertRequest(
                        categoryId, "SKU-1", "Item", null, null,
                        new BigDecimal("-1.00"), null, null, true
                )
        )).isInstanceOf(UnprocessableEntityException.class);

        Category category = new Category(categoryId, "Audio", "audio", null, true);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(productRepository.existsBySkuIgnoreCase("SKU-1")).thenReturn(true);

        assertThatThrownBy(() -> adminCatalogService.createProduct(
                new ProductUpsertRequest(
                        categoryId, "SKU-1", "Headphones", null, null,
                        new BigDecimal("999.00"), null, null, true
                )
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void createProductDefaultsCurrencyToEgpAndArchivesOnStatusUpdate() {
        UUID categoryId = UUID.randomUUID();
        Category category = new Category(categoryId, "Audio", "audio", null, true);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(productRepository.existsBySkuIgnoreCase("SKU-100")).thenReturn(false);
        when(productRepository.existsBySlugIgnoreCase("wireless-earbuds")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse created = adminCatalogService.createProduct(
                new ProductUpsertRequest(
                        categoryId, "SKU-100", "Wireless Earbuds", null, "ANC earbuds",
                        new BigDecimal("1999.50"), null, null, null
                )
        );

        assertThat(created.currency()).isEqualTo("EGP");
        assertThat(created.slug()).isEqualTo("wireless-earbuds");
        assertThat(created.active()).isTrue();

        Product entity = new Product(
                created.id(), category, created.sku(), created.name(), created.slug(),
                created.description(), created.priceAmount(), created.currency(), null, true
        );
        when(productRepository.findByIdWithCategory(created.id())).thenReturn(Optional.of(entity));

        ProductResponse archived = adminCatalogService.updateProductStatus(created.id(), false);
        assertThat(archived.active()).isFalse();
    }
}
