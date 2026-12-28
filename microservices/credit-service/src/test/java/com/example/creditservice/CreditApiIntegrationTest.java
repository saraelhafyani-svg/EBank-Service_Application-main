package com.example.creditservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;

/** Real HTTP, security and database. Kafka is mocked, and so is the token signature check. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "spring.mvc.problemdetails.enabled=true", "spring.kafka.admin.auto-create=false",
        "spring.datasource.url=jdbc:h2:mem:credit-it", "spring.jpa.hibernate.ddl-auto=create-drop"})
class CreditApiIntegrationTest {

    @TestConfiguration
    static class FakeTokens {
        /** The token value is "ROLE~subject" */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none")
                    .subject(token.substring(token.indexOf('~') + 1))
                    .claim("realm_access", Map.of("roles", List.of(token.substring(0, token.indexOf('~')))))
                    .build();
        }
    }

    @MockitoBean
    private KafkaTemplate<String, String> kafka;
    @Value("${local.server.port}")
    private int port;

    private ResponseEntity<String> call(String method, String path, String token, String json) {
        var request = RestClient.create("http://localhost:" + port).method(HttpMethod.valueOf(method)).uri(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).body(json);
        return request.retrieve().onStatus(s -> true, (q, r) -> {}).toEntity(String.class);
    }

    @Test
    void clientRequestsAndAdvisorDecides() {
        var created = call("POST", "/credits", "CLIENT~alice", "{\"amount\":50000,\"months\":24}");
        assertEquals(200, created.getStatusCode().value());
        String reference = created.getBody().replaceAll(".*\"reference\":\"([^\"]+)\".*", "$1");

        assertTrue(call("GET", "/credits/mine", "CLIENT~alice", null).getBody().contains(reference));
        assertFalse(call("GET", "/credits/mine", "CLIENT~bob", null).getBody().contains(reference));
        assertEquals(403, call("GET", "/credits/" + reference, "CLIENT~bob", null).getStatusCode().value());

        String decision = "{\"accepted\":true,\"reason\":\"Stable income\"}";
        assertEquals(403, call("PUT", "/credits/" + reference + "/decision", "CLIENT~alice", decision)
                .getStatusCode().value());
        assertTrue(call("PUT", "/credits/" + reference + "/decision", "ADVISOR~eve", decision)
                .getBody().contains("ACCEPTED"));
        assertEquals(409, call("PUT", "/credits/" + reference + "/decision", "ADVISOR~eve", decision)
                .getStatusCode().value());
        verify(kafka).send(eq(KafkaConfig.TOPIC), eq(reference), contains("\"type\":\"ACCEPTED\""));
    }

    @Test
    void refusesAnonymousAndInvalidRequests() {
        assertEquals(401, call("GET", "/credits", null, null).getStatusCode().value());
        assertEquals(403, call("GET", "/credits/stats", "CLIENT~alice", null).getStatusCode().value());
        assertEquals(400, call("POST", "/credits", "CLIENT~alice", "{\"amount\":-1,\"months\":24}")
                .getStatusCode().value());
        assertEquals(403, call("POST", "/mcp", "CLIENT~alice", "{}").getStatusCode().value());
    }
}
