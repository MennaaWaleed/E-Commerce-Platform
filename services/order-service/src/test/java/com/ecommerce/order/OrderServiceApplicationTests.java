package com.ecommerce.order;

import com.ecommerce.order.repository.CartRepository;
import com.ecommerce.order.repository.IdempotencyRecordRepository;
import com.ecommerce.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest
@ActiveProfiles("test")
class OrderServiceApplicationTests {

    @MockitoBean
    private CartRepository cartRepository;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @Test
    void contextLoads() {
    }
}
