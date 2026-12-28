package com.example.telegrambot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import java.util.Map;

/** Reads Telegram messages by long polling and sends the answers. */
@Component
public class Bot {
    private final RestClient http = RestClient.create();
    private final TelegramConversation conversation;
    private final String token;
    private long offset;

    public Bot(TelegramConversation conversation, @Value("${TELEGRAM_BOT_TOKEN}") String token) {
        this.conversation = conversation;
        this.token = token;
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
                reply = conversation.answer(chatId, message.path("text").asString(""));
            } catch (Exception e) {
                e.printStackTrace();
                reply = "Service unavailable. Check /status before trying again.";
            }
            http.post().uri("https://api.telegram.org/bot" + token + "/sendMessage")
                    .body(Map.of("chat_id", chatId, "text", reply)).retrieve().toBodilessEntity();
        }
    }
}
