package com.example.telegrambot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ChatController {
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private final Agent agent;

    public ChatController(Agent agent) { this.agent = agent; }

    @GetMapping(value = "/chat", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    public String chat(@RequestParam String question, @AuthenticationPrincipal Jwt jwt) {
        if (question.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question required");
        try {
            return agent.ask("web-" + jwt.getSubject(), question);
        } catch (RuntimeException e) {
            log.error("The AI model did not answer", e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is not available");
        }
    }
}
