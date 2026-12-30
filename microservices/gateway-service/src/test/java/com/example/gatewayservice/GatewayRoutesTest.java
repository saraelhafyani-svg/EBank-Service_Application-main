package com.example.gatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.TestPropertySource;

import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Loads the real configuration file served by config-service. */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false", "server.port=0"})
@TestPropertySource(locations = "file:../config-service/src/main/resources/config/gateway-service.properties")
class GatewayRoutesTest {
    @Autowired
    private RouteLocator routes;

    @Test
    void routesEveryBusinessServiceThroughEureka() {
        var uris = routes.getRoutes().collect(Collectors.toMap(Route::getId, r -> r.getUri().toString())).block();
        assertNotNull(uris);
        assertEquals("lb://CUSTOMER-SERVICE", uris.get("customers"));
        assertEquals("lb://EBANK-SERVICE", uris.get("accounts"));
        assertEquals("lb://CREDIT-SERVICE", uris.get("credits"));
        assertEquals("lb://NOTIFICATION-SERVICE", uris.get("notifications"));
        assertEquals("lb://TELEGRAM-BOT-SERVICE", uris.get("assistant"));
    }
}
