package com.example.configservice;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigFilesTest {
    @Value("${local.server.port}")
    private int port;

    @ParameterizedTest
    @CsvSource({"customer-service,8056", "ebank-service,8057", "credit-service,8068",
            "notification-service,8069", "gateway-service,9999", "telegram-bot-service,8070"})
    void servesTheConfigurationOfEachService(String service, String servicePort) {
        String json = RestClient.create("http://localhost:" + port).get()
                .uri("/" + service + "/default").retrieve().body(String.class);
        assertTrue(json.contains("\"server.port\":\"" + servicePort + "\""), json);
        assertTrue(json.contains("eureka.client.service-url.defaultZone"), json);
    }
}
