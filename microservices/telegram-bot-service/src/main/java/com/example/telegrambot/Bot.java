package com.example.telegrambot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Map;

/** Reads Telegram messages by long polling and sends the answers. Disabled when no token is set. */
@Component
public class Bot {
    private static final Logger log = LoggerFactory.getLogger(Bot.class);
    private static final int MAX_LENGTH = 4096;

    private final RestClient http = RestClient.create();
    private final TelegramConversation conversation;
    private final String token;
    private final String api;
    private final String files;
    private long offset;
    private Instant retryAt = Instant.MIN;

    public Bot(TelegramConversation conversation, @Value("${TELEGRAM_BOT_TOKEN:}") String token,
               @Value("${ebank.telegram.url}") String url) {
        this.conversation = conversation;
        this.token = token;
        this.api = url + "/bot" + token;
        this.files = url + "/file/bot" + token;
        if (token.isBlank()) log.info("TELEGRAM_BOT_TOKEN is not set: the Telegram bot is disabled");
    }

    @Scheduled(fixedDelay = 1000)
    void poll() {
        if (token.isBlank() || Instant.now().isBefore(retryAt)) return;
        JsonNode updates;
        try {
            updates = http.get().uri(api + "/getUpdates?timeout=20&offset=" + offset)
                    .retrieve().body(JsonNode.class);
        } catch (Exception e) {
            logFailure("getUpdates", e);
            retryAt = Instant.now().plusSeconds(10);
            return;
        }
        for (JsonNode update : updates.path("result")) {
            offset = update.path("update_id").asLong() + 1;
            JsonNode message = update.path("message");
            if (!message.path("chat").path("type").asString("").equals("private")) continue;
            handle(message.path("chat").path("id").asLong(), message);
        }
    }

    private void handle(long chatId, JsonNode message) {
        String reply;
        try {
            if (conversation.mayUseAi(chatId)) send("sendChatAction", Map.of("chat_id", chatId, "action", "typing"));
            JsonNode photo = message.path("photo");
            if (photo.isEmpty()) reply = conversation.answer(chatId, message.path("text").asString(""));
            else if (!conversation.mayUseAi(chatId)) reply = "Not authorized. Send /id to get your chat ID.";
            // The same photo comes in several sizes: the last one is the largest
            else reply = conversation.answerPhoto(chatId, message.path("caption").asString(""),
                    download(photo.get(photo.size() - 1).path("file_id").asString()));
        } catch (Exception e) {
            logFailure("message handling", e);
            reply = "Service unavailable. Check /status before trying again.";
        }
        // One failed answer must not stop the other messages
        try {
            send("sendMessage", Map.of("chat_id", chatId, "text",
                    reply.substring(0, Math.min(reply.length(), MAX_LENGTH))));
        } catch (Exception e) {
            logFailure("sendMessage", e);
        }
    }

    private byte[] download(String fileId) {
        String path = http.get().uri(api + "/getFile?file_id={id}", fileId)
                .retrieve().body(JsonNode.class).path("result").path("file_path").asString();
        return http.get().uri(files + "/" + path).retrieve().body(byte[].class);
    }

    private void send(String method, Map<String, Object> body) {
        http.post().uri(api + "/" + method).body(body).retrieve().toBodilessEntity();
    }

    /** The request URL contains the bot token and appears in exception messages: never log it. */
    private void logFailure(String method, Exception e) {
        log.warn("Telegram {} failed: {}", method, String.valueOf(e.getMessage()).replace(token, "***"));
    }
}
