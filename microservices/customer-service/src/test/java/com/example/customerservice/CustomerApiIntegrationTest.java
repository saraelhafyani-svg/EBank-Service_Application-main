package com.example.customerservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Real HTTP calls against the running service. Only the token signature check is replaced. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "spring.mvc.problemdetails.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:customer-it"})
class CustomerApiIntegrationTest {

    @TestConfiguration
    static class FakeTokens {
        /** The token value is "ROLE~user"; the email is user@example.com */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none")
                    .subject("user-1")
                    .claim("email", token.substring(token.indexOf('~') + 1) + "@example.com")
                    .claim("realm_access", Map.of("roles", List.of(token.substring(0, token.indexOf('~')))))
                    .build();
        }
    }

    @Value("${local.server.port}")
    private int port;

    private ResponseEntity<String> call(String method, String path, String token, String json) {
        var request = RestClient.create("http://localhost:" + port)
                .method(org.springframework.http.HttpMethod.valueOf(method)).uri(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).body(json);
        return request.retrieve().onStatus(s -> true, (q, r) -> {}).toEntity(String.class);
    }

    @Test
    void refusesAnonymousCalls() {
        assertEquals(401, call("GET", "/customers", null, null).getStatusCode().value());
        assertEquals(401, call("GET", "/customers/1", null, null).getStatusCode().value());
    }

    @Test
    void onlyAdvisorsListCustomers() {
        assertEquals(403, call("GET", "/customers", "CLIENT~staff", null).getStatusCode().value());
        var response = call("GET", "/customers", "ADVISOR~staff", null);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().contains("mohamed@example.com"));
    }

    @Test
    void clientsCannotCreateOrDelete() {
        assertEquals(403, call("POST", "/customers", "CLIENT~staff",
                "{\"name\":\"X\",\"email\":\"x@example.com\"}").getStatusCode().value());
        assertEquals(403, call("DELETE", "/customers/1", "CLIENT~staff", null).getStatusCode().value());
    }

    @Test
    void advisorManagesACustomer() {
        String advisor = "ADVISOR~staff";
        var created = call("POST", "/customers", advisor, "{\"name\":\"Salma\",\"email\":\"salma@example.com\"}");
        assertEquals(201, created.getStatusCode().value());
        String id = created.getBody().replaceAll(".*\"id\":(\\d+).*", "$1");

        assertEquals(409, call("POST", "/customers", advisor,
                "{\"name\":\"Copy\",\"email\":\"salma@example.com\"}").getStatusCode().value());
        assertTrue(call("PUT", "/customers/" + id, advisor,
                "{\"name\":\"Salma B\",\"email\":\"salma@example.com\"}").getBody().contains("Salma B"));
        assertEquals(204, call("DELETE", "/customers/" + id, advisor, null).getStatusCode().value());
        assertEquals(404, call("GET", "/customers/" + id, advisor, null).getStatusCode().value());
    }

    @Test
    void rejectsInvalidCustomer() {
        assertEquals(400, call("POST", "/customers", "ADVISOR~staff",
                "{\"name\":\"\",\"email\":\"not-an-email\"}").getStatusCode().value());
    }

    @Test
    void mcpIsReservedForTheBot() {
        assertEquals(403, call("POST", "/mcp", "ADVISOR~staff", "{}").getStatusCode().value());
    }

    @Test
    void healthIsPublic() {
        assertEquals(200, call("GET", "/actuator/health", null, null).getStatusCode().value());
    }

    @Test
    void clientOnlySeesItsOwnRecord() {
        var me = call("GET", "/customers/me", "CLIENT~imane", null);
        assertEquals(200, me.getStatusCode().value());
        assertTrue(me.getBody().contains("imane@example.com"));
        assertEquals(403, call("GET", "/customers/1", "CLIENT~imane", null).getStatusCode().value());
        assertEquals(404, call("GET", "/customers/me", "CLIENT~stranger", null).getStatusCode().value());
    }
}
