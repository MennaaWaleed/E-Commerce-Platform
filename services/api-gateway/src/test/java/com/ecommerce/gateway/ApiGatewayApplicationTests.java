package com.ecommerce.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.jwk-set-uri=http://localhost:8081/.well-known/jwks.json"
})
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
    }
}
