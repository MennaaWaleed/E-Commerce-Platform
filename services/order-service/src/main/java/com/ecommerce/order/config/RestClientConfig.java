package com.ecommerce.order.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures bounded-timeout RestClients for product-service and inventory-service.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient productRestClient(AppProductProperties props) {
        return buildClient(props.baseUrl(), props.connectTimeoutMs(), props.readTimeoutMs());
    }

    @Bean
    public RestClient inventoryRestClient(AppInventoryProperties props) {
        return buildClient(props.baseUrl(), props.connectTimeoutMs(), props.readTimeoutMs());
    }

    private static RestClient buildClient(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}
