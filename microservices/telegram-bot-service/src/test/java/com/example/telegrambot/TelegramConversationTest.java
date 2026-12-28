package com.example.telegrambot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TelegramConversationTest {
    private static final long STAFF = 1, STRANGER = 2;
    @Mock
    private Agent agent;
    @Mock
    private CreditClient credits;
    private TelegramConversation conversation;

    @BeforeEach
    void setUp() { conversation = new TelegramConversation(agent, credits, List.of("1")); }

    @Test
    void submitsACreditOnlyAfterConfirmation() {
        when(credits.call("submitCredit", Map.of("chatId", STRANGER, "amount", new BigDecimal("5000"), "months", 12)))
                .thenReturn("Request saved.");

        assertEquals("Amount?", conversation.answer(STRANGER, "/credit"));
        assertEquals("Duration in months?", conversation.answer(STRANGER, "5000"));
        assertTrue(conversation.answer(STRANGER, "12").contains("Reply YES"));
        assertEquals("Reply YES to confirm or /cancel.", conversation.answer(STRANGER, "maybe"));
        verifyNoInteractions(credits);
        assertEquals("Request saved.", conversation.answer(STRANGER, "yes"));
    }

    @Test
    void asksAgainAfterAnInvalidNumber() {
        conversation.answer(STRANGER, "/credit");
        assertEquals("Please send a valid number.", conversation.answer(STRANGER, "abc"));
        assertEquals("Please send a valid number.", conversation.answer(STRANGER, "-10"));
        assertEquals("Duration in months?", conversation.answer(STRANGER, "10"));
        assertEquals("Please send a valid number.", conversation.answer(STRANGER, "1.5"));
    }

    @Test
    void cancelForgetsTheDraft() {
        conversation.answer(STRANGER, "/credit");
        conversation.answer(STRANGER, "/cancel");
        assertTrue(conversation.answer(STRANGER, "5000").startsWith("Commands"));
        verifyNoInteractions(credits);
    }

    @Test
    void draftsAreSeparatePerChat() {
        conversation.answer(STRANGER, "/credit");
        assertTrue(conversation.answer(3, "5000").startsWith("Commands"));
    }

    @Test
    void onlyAllowedChatsReachTheAi() {
        when(agent.ask("telegram-1", "List the customers")).thenReturn("Mohamed, Imane");

        assertEquals("Mohamed, Imane", conversation.answer(STAFF, "List the customers"));
        assertTrue(conversation.answer(STRANGER, "List the customers").startsWith("Commands"));
        verify(agent, times(1)).ask(anyString(), anyString());
    }

    @Test
    void linksWithTheCode() {
        when(credits.call("linkTelegram", Map.of("chatId", STRANGER, "code", "12345678"))).thenReturn("Account linked.");
        assertEquals("Account linked.", conversation.answer(STRANGER, "/link 12345678 "));
    }
}
