package com.example.telegrambot;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.net.http.HttpRequest;
import java.util.*;

@Component
public class Bot {
    private static class Draft { BigDecimal amount; Integer months; }
    private final Map<Long, Draft> drafts = new HashMap<>();
    private final RestClient http = RestClient.create();
    private final String token;
    private final String secret;
    private long offset;

    private final Agent agent;
    @Value("${AI_ALLOWED_CHAT_IDS:}")
    private List<String> aiAllowed;

    public Bot(Agent agent, @Value("${TELEGRAM_BOT_TOKEN}") String token,
               @Value("${BOT_CLIENT_SECRET:local-demo-secret}") String secret) {
        this.agent = agent;
        this.token = token;
        this.secret = secret;
    }

    @Scheduled(fixedDelay = 1000)
    void poll() {
        JsonNode updates = http.get()
                .uri("https://api.telegram.org/bot" + token + "/getUpdates?timeout=20&offset=" + offset)
                .retrieve().body(JsonNode.class);
        for (JsonNode update : updates.path("result")) {
            offset = update.path("update_id").asLong() + 1;
            JsonNode message = update.path("message");
            if (!message.path("chat").path("type").asString("").equals("private")) continue;
            long chatId = message.path("chat").path("id").asLong();
            String reply;
            try {
                reply = answer(chatId, message.path("text").asString("").trim());
            } catch (NumberFormatException e) {
                reply = "Please send a valid number.";
            } catch (Exception e) {
                e.printStackTrace();
                reply = "Service unavailable. Check /status before trying again.";
            }
            http.post().uri("https://api.telegram.org/bot" + token + "/sendMessage")
                    .body(Map.of("chat_id", chatId, "text", reply)).retrieve().toBodilessEntity();
        }
    }

    private String answer(long chatId, String text) {
        if (text.startsWith("/link ")) return call("linkTelegram", Map.of("chatId", chatId, "code", text.substring(6).trim()));
        if (text.equals("/status")) return call("myCreditRequests", Map.of("chatId", chatId));
        if (text.equals("/credit")) { drafts.put(chatId, new Draft()); return "Amount?"; }
        if (text.equals("/cancel")) { drafts.remove(chatId); return "Cancelled. Nothing was saved."; }
        if (text.equals("/id")) return "Your chat ID: " + chatId;
        Draft draft = drafts.get(chatId);
        if (draft == null && !text.startsWith("/") && aiAllowed.contains(String.valueOf(chatId)))
            return agent.ask("telegram-" + chatId, text);
        if (draft == null) return "Commands: /link CODE, /credit, /status, /cancel";
        if (draft.amount == null) {
            var amount = new BigDecimal(text);
            if (amount.signum() <= 0) throw new NumberFormatException();
            draft.amount = amount;
            return "Duration in months?";
        }
        if (draft.months == null) {
            int months = Integer.parseInt(text);
            if (months <= 0) throw new NumberFormatException();
            draft.months = months;
            return "Amount: " + draft.amount + ", duration: " + months + " months. Reply YES to confirm or /cancel.";
        }
        if (!text.equalsIgnoreCase("YES")) return "Reply YES to confirm or /cancel.";
        drafts.remove(chatId);
        return call("submitCredit", Map.of("chatId", chatId, "amount", draft.amount, "months", draft.months));
    }

    private String call(String tool, Map<String, Object> args) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", "ebank-bot");
        form.add("client_secret", secret);
        String access = http.post().uri("http://localhost:8180/realms/ebank/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(JsonNode.class).path("access_token").asString();
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:8068").endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + access))
                .build();
        try (var client = McpClient.sync(transport).build()) {
            client.initialize();
            var result = client.callTool(new McpSchema.CallToolRequest(tool, args));
            if (Boolean.TRUE.equals(result.isError())) throw new IllegalStateException(result.toString());
            return ((McpSchema.TextContent) result.content().get(0)).text();
        }
    }
}
