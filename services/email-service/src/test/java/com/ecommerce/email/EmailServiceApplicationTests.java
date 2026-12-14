package com.ecommerce.email;

import com.ecommerce.email.repository.EmailDeliveryLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class EmailServiceApplicationTests {

    @MockitoBean
    private EmailDeliveryLogRepository emailDeliveryLogRepository;

    @MockitoBean
    private JavaMailSenderImpl javaMailSender;

    @Test
    void contextLoads() {
    }
}
