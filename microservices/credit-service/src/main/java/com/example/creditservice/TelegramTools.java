package com.example.creditservice;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@RestController
public class TelegramTools {
    private record Code(String clientId, Instant expires) {}
    private final Map<String, Code> codes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final TelegramLinkRepository links;
    private final CreditRepository credits;
    private final CreditController service;

    public TelegramTools(TelegramLinkRepository links, CreditRepository credits, CreditController service) {
        this.links = links;
        this.credits = credits;
        this.service = service;
    }

    // Called by the logged-in client: the identity comes from the token
    @PostMapping("/credits/telegram-code")
    @PreAuthorize("hasRole('CLIENT')")
    public Map<String, String> code(@AuthenticationPrincipal Jwt jwt) {
        // One valid code per client, and no expired code kept in memory
        codes.values().removeIf(c -> c.expires().isBefore(Instant.now()) || c.clientId().equals(jwt.getSubject()));
        String code = String.format("%08d", random.nextInt(100_000_000));
        codes.put(code, new Code(jwt.getSubject(), Instant.now().plusSeconds(300)));
        return Map.of("code", code);
    }

    @McpTool(name = "linkTelegram", description = "Link a Telegram chat with a one-time code")
    public String linkTelegram(long chatId, String code) {
        Code found = codes.remove(code);
        if (found == null || found.expires().isBefore(Instant.now())) return "Invalid or expired code.";
        links.save(new TelegramLink(chatId, found.clientId()));
        return "Account linked.";
    }

    @McpTool(name = "submitCredit", description = "Submit a confirmed credit request")
    public String submitCredit(long chatId, BigDecimal amount, int months) {
        var link = links.findById(chatId).orElse(null);
        if (link == null) return "Link your account first: /link CODE";
        var credit = service.submit(link.getClientId(), new CreditController.NewCredit(amount, months));
        return "Request saved. Reference: " + credit.getReference();
    }

    @McpTool(name = "myCreditRequests", description = "Status of the linked client's requests")
    public String myCreditRequests(long chatId) {
        var link = links.findById(chatId).orElse(null);
        if (link == null) return "Link your account first: /link CODE";
        String list = credits.findByClientIdOrderByCreatedAtDesc(link.getClientId()).stream()
                .map(c -> c.getReference() + ": " + c.getStatus()).collect(Collectors.joining("\n"));
        return list.isEmpty() ? "No requests yet." : list;
    }
}
