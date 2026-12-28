package com.example.telegrambot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What the bot answers to a text message. Knows nothing about the Telegram HTTP API. */
@Component
public class TelegramConversation {
    private static class Draft { BigDecimal amount; Integer months; }
    private static final String HELP = "Commands: /link CODE, /credit, /status, /cancel, /id";

    private final Map<Long, Draft> drafts = new ConcurrentHashMap<>();
    private final Agent agent;
    private final CreditClient credits;
    private final List<String> aiAllowed;

    public TelegramConversation(Agent agent, CreditClient credits,
                                @Value("${AI_ALLOWED_CHAT_IDS:}") List<String> aiAllowed) {
        this.agent = agent;
        this.credits = credits;
        this.aiAllowed = aiAllowed;
    }

    boolean mayUseAi(long chatId) { return aiAllowed.contains(String.valueOf(chatId)); }

    public String answer(long chatId, String text) {
        try {
            return reply(chatId, text.trim());
        } catch (NumberFormatException e) {
            return "Please send a valid number.";
        }
    }

    public String answerPhoto(long chatId, String caption, byte[] jpeg) {
        return agent.askAboutPhoto("telegram-" + chatId,
                caption.isBlank() ? "What do you see in this image?" : caption, jpeg);
    }

    private String reply(long chatId, String text) {
        if (text.startsWith("/link "))
            return credits.call("linkTelegram", Map.of("chatId", chatId, "code", text.substring(6).trim()));
        if (text.equals("/status")) return credits.call("myCreditRequests", Map.of("chatId", chatId));
        if (text.equals("/credit")) { drafts.put(chatId, new Draft()); return "Amount?"; }
        if (text.equals("/cancel")) { drafts.remove(chatId); return "Cancelled. Nothing was saved."; }
        if (text.equals("/id")) return "Your chat ID: " + chatId;

        Draft draft = drafts.get(chatId);
        if (draft == null)
            return text.isEmpty() || text.startsWith("/") || !mayUseAi(chatId)
                    ? HELP : agent.ask("telegram-" + chatId, text);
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
