package com.example.ebankservice;

import com.sun.net.httpserver.HttpServer;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.*;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.http.HttpRequest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** Real HTTP, database and Feign calls. customer-service is a stub that checks the relayed token. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "spring.mvc.problemdetails.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:ebank-it",
        "spring.ai.mcp.server.protocol=STATELESS",
        "spring.cloud.openfeign.circuitbreaker.enabled=true",
        "spring.cloud.circuitbreaker.resilience4j.disable-thread-pool=true",
        "spring.cloud.circuitbreaker.resilience4j.disable-time-limiter=true"})
class AccountApiIntegrationTest {
    private static HttpServer customers;

    @TestConfiguration
    static class FakeTokens {
        /** The token value is the role */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none").subject("user-1")
                    .claim("realm_access", Map.of("roles", List.of(token))).build();
        }
    }

    @DynamicPropertySource
    static void stubCustomerService(DynamicPropertyRegistry registry) throws IOException {
        customers = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        customers.createContext("/customers/", exchange -> {
            String id = exchange.getRequestURI().getPath().substring("/customers/".length());
            boolean token = exchange.getRequestHeaders().containsKey("Authorization");
            int status = !token ? 401 : id.equals("99") ? 404 : 200;
            byte[] body = "{\"id\":%s,\"name\":\"Stub\",\"email\":\"stub@example.com\"}"
                    .formatted(id.equals("me") ? "50" : id).getBytes();
            // Errors have a JSON body, exactly like the real customer-service
            if (status != 200) body = "{\"title\":\"Error\",\"status\":%d}".formatted(status).getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        customers.start();
        registry.add("spring.cloud.openfeign.client.config.customer-service.url",
                () -> "http://localhost:" + customers.getAddress().getPort());
    }

    @AfterAll
    static void stop() { customers.stop(0); }

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private BankAccountRepository accounts;
    @Autowired
    private AccountOperationRepository operations;
    @Autowired
    private AccountService service;

    private ResponseEntity<String> call(String method, String path, String token, String json) {
        var request = RestClient.create("http://localhost:" + port).method(HttpMethod.valueOf(method)).uri(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).body(json);
        return request.retrieve().onStatus(s -> true, (q, r) -> {}).toEntity(String.class);
    }

    private String account(String balance, long customerId) {
        return accounts.save(new BankAccount(UUID.randomUUID().toString(), Instant.now(),
                new BigDecimal(balance), "CURRENT-ACCOUNT", customerId, null)).getId();
    }

    private BigDecimal balance(String id) { return accounts.findById(id).orElseThrow().getBalance(); }

    @Test
    void appliesRoles() {
        assertEquals(401, call("GET", "/accounts", null, null).getStatusCode().value());
        assertEquals(403, call("GET", "/accounts", "CLIENT", null).getStatusCode().value());
        assertEquals(200, call("GET", "/accounts", "ADVISOR", null).getStatusCode().value());
        assertEquals(403, call("POST", "/accounts/" + account("5", 1) + "/deposit", "CLIENT",
                "{\"amount\":10}").getStatusCode().value());
    }

    @Test
    void relaysTheTokenToCustomerService() {
        var response = call("GET", "/accounts/" + account("5", 1), "ADVISOR", null);
        assertTrue(response.getBody().contains("\"Stub\""), response.getBody());
    }

    @Test
    void opensAccountsAndValidatesInput() {
        assertEquals(201, call("POST", "/accounts", "ADVISOR",
                "{\"type\":\"SAVING-ACCOUNT\",\"initialBalance\":100,\"customerId\":1}").getStatusCode().value());
        assertEquals(400, call("POST", "/accounts", "ADVISOR",
                "{\"type\":\"OTHER\",\"customerId\":1}").getStatusCode().value());
        assertEquals(404, call("POST", "/accounts", "ADVISOR",
                "{\"type\":\"SAVING-ACCOUNT\",\"customerId\":99}").getStatusCode().value());
    }

    @Test
    void transfersAndKeepsTheHistory() {
        String from = account("100.00", 1), to = account("0.00", 1);
        String body = "{\"from\":\"%s\",\"to\":\"%s\",\"amount\":%s}";

        assertEquals(204, call("POST", "/accounts/transfer", "ADVISOR",
                body.formatted(from, to, "30.50")).getStatusCode().value());
        assertEquals(new BigDecimal("69.50"), balance(from));
        assertEquals(new BigDecimal("30.50"), balance(to));
        assertTrue(call("GET", "/accounts/" + to + "/operations", "ADVISOR", null).getBody().contains("CREDIT"));

        assertEquals(409, call("POST", "/accounts/transfer", "ADVISOR",
                body.formatted(from, to, "1000")).getStatusCode().value());
        assertEquals(new BigDecimal("69.50"), balance(from));
    }

    @Test
    void transferToAnUnknownAccountChangesNothing() {
        String from = account("100.00", 1);
        assertEquals(404, call("POST", "/accounts/transfer", "ADVISOR",
                "{\"from\":\"%s\",\"to\":\"zzz\",\"amount\":10}".formatted(from)).getStatusCode().value());
        assertEquals(new BigDecimal("100.00"), balance(from));
        assertTrue(operations.findByAccountIdOrderByIdDesc(from).isEmpty());
    }

    @Test
    void concurrentWithdrawalsNeverOverdraw() throws Exception {
        String id = account("100.00", 1);
        try (var pool = Executors.newFixedThreadPool(8)) {
            var tasks = Collections.nCopies(20, (Callable<Boolean>) () -> {
                try { service.withdraw(id, BigDecimal.TEN, null); return true; }
                catch (RuntimeException e) { return false; }
            });
            long accepted = 0;
            for (var result : pool.invokeAll(tasks)) if (result.get()) accepted++;
            assertEquals(10, accepted);
        }
        assertEquals(0, balance(id).signum());
    }

    @Test
    void clientReadsOnlyItsOwnAccounts() {
        String own = account("7.00", 50), other = account("8.00", 1);
        String list = call("GET", "/accounts/mine", "CLIENT", null).getBody();
        assertTrue(list.contains(own));
        assertFalse(list.contains(other));
        assertEquals(200, call("GET", "/accounts/mine/" + own + "/operations", "CLIENT", null).getStatusCode().value());
        assertEquals(404, call("GET", "/accounts/mine/" + other + "/operations", "CLIENT", null).getStatusCode().value());
        assertEquals(403, call("GET", "/accounts/" + other, "CLIENT", null).getStatusCode().value());
    }

    @Test
    void botCallsMcpToolsAndTheTokenIsRelayed() {
        String id = account("12.00", 1);
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port).endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer BOT")).build();
        try (var client = McpClient.sync(transport).build()) {
            client.initialize();
            var names = client.listTools().tools().stream().map(McpSchema.Tool::name).toList();
            assertEquals(Set.of("listAccounts", "getAccount", "listAccountsByCustomer", "listOperations"), Set.copyOf(names));
            var result = client.callTool(new McpSchema.CallToolRequest("getAccount", Map.of("id", id)));
            String text = ((McpSchema.TextContent) result.content().get(0)).text();
            assertTrue(text.contains("Stub"), text);
        }
    }
}
