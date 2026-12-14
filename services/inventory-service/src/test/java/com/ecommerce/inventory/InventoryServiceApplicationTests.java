package com.ecommerce.inventory;

import com.ecommerce.inventory.repository.ProcessedEventRepository;
import com.ecommerce.inventory.repository.StockItemRepository;
import com.ecommerce.inventory.repository.StockReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class InventoryServiceApplicationTests {

    @MockitoBean
    private StockItemRepository stockItemRepository;

    @MockitoBean
    private StockReservationRepository stockReservationRepository;

    @MockitoBean
    private ProcessedEventRepository processedEventRepository;

    @Test
    void contextLoads() {
    }
}
