package com.ecommerce.user;

import com.ecommerce.user.repository.EmailVerificationTokenRepository;
import com.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class UserServiceApplicationTests {

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void contextLoads() {
    }
}
