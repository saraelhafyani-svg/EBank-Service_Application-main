package com.example.creditservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TelegramToolsTest {
    @Mock
    private TelegramLinkRepository links;
    @Mock
    private CreditRepository credits;
    @Mock
    private CreditController service;
    @InjectMocks
    private TelegramTools tools;

    private final Jwt client = Jwt.withTokenValue("t").header("alg", "none").subject("client-1").build();

    @Test
    void codeLinksTheChatOnlyOnce() {
        String code = tools.code(client).get("code");

        assertTrue(code.matches("\\d{8}"));
        assertEquals("Account linked.", tools.linkTelegram(42L, code));
        verify(links).save(new TelegramLink(42L, "client-1"));
        assertEquals("Invalid or expired code.", tools.linkTelegram(43L, code));
    }

    @Test
    void newCodeReplacesThePreviousOne() {
        String first = tools.code(client).get("code");
        String second = tools.code(client).get("code");

        assertEquals("Invalid or expired code.", tools.linkTelegram(42L, first));
        assertEquals("Account linked.", tools.linkTelegram(42L, second));
    }

    @Test
    void unlinkedChatCannotUseCredits() {
        when(links.findById(42L)).thenReturn(Optional.empty());

        assertTrue(tools.submitCredit(42L, BigDecimal.TEN, 12).startsWith("Link your account"));
        assertTrue(tools.myCreditRequests(42L).startsWith("Link your account"));
        verifyNoInteractions(service, credits);
    }

    @Test
    void linkedChatSubmitsForItsOwnClient() {
        var credit = new CreditRequest();
        credit.setReference("CR-1");
        credit.setStatus("PENDING");
        when(links.findById(42L)).thenReturn(Optional.of(new TelegramLink(42L, "client-1")));
        when(service.submit(any(), any())).thenReturn(credit);
        when(credits.findByClientIdOrderByCreatedAtDesc("client-1")).thenReturn(List.of(credit));

        assertTrue(tools.submitCredit(42L, BigDecimal.TEN, 12).contains("CR-1"));
        verify(service).submit("client-1", new CreditController.NewCredit(BigDecimal.TEN, 12));
        assertEquals("CR-1: PENDING", tools.myCreditRequests(42L));
    }
}
