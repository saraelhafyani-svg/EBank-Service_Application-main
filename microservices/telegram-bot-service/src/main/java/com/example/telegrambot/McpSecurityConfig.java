package com.example.telegrambot;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpSecurityConfig {
    /** customer-service and ebank-service only open their MCP tools to the BOT role. */
    @Bean
    McpSyncHttpClientRequestCustomizer botToken(KeycloakTokens tokens) {
        return (request, method, uri, body, context) ->
                request.setHeader("Authorization", "Bearer " + tokens.get());
    }
}
