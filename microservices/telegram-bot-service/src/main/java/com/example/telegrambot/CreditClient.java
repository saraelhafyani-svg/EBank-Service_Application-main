package com.example.telegrambot;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.http.HttpRequest;
import java.util.Map;

/** Calls the credit tools directly. They take a chat id, so they are never given to the language model. */
@Component
public class CreditClient {
    private final KeycloakTokens tokens;
    private final String url;

    public CreditClient(KeycloakTokens tokens, @Value("${ebank.credit-service.url}") String url) {
        this.tokens = tokens;
        this.url = url;
    }

    public String call(String tool, Map<String, Object> args) {
        var transport = HttpClientStreamableHttpTransport.builder(url).endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + tokens.get()))
                .build();
        try (var client = McpClient.sync(transport).build()) {
            client.initialize();
            var result = client.callTool(new McpSchema.CallToolRequest(tool, args));
            if (Boolean.TRUE.equals(result.isError())) throw new IllegalStateException(result.toString());
            return ((McpSchema.TextContent) result.content().get(0)).text();
        }
    }
}
