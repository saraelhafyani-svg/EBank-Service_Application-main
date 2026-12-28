package com.example.telegrambot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.*;

@Component
public class Bot {
    private static class Draft { BigDecimal amount; Integer months; }
    private final Map<Long, Draft> drafts = new HashMap<>();
    private final RestClient http = RestClient.create();
    private final String token;
    private final CreditClient credits;
    private long offset;

    private final Agent agent;
    @Value("${AI_ALLOWED_CHAT_IDS:}")
    private List<String> aiAllowed;

    public Bot(Agent agent, CreditClient credits, @Value("${TELEGRAM_BOT_TOKEN}") String token) {
        this.agent = agent;
        this.token = token;
        this.credits = credits;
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
        if (text.startsWith("/link ")) return credits.call("linkTelegram", Map.of("chatId", chatId, "code", text.substring(6).trim()));
        if (text.equals("/status")) return credits.call("myCreditRequests", Map.of("chatId", chatId));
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
        return credits.call("submitCredit", Map.of("chatId", chatId, "amount", draft.amount, "months", draft.months));
    }
}
