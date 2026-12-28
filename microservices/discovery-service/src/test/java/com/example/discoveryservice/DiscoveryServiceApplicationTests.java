package com.example.discoveryservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.cloud.config.enabled=false")
class DiscoveryServiceApplicationTests {
    @Value("${local.server.port}")
    private int port;

    @Test
    void registryAnswers() {
        String registry = RestClient.create("http://localhost:" + port).get()
                .uri("/eureka/apps").retrieve().body(String.class);
        assertTrue(registry.contains("applications"), registry);
    }
}
