package com.example.notificationservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {
    @Mock
    private NotificationRepository repository;
    private NotificationController controller;

    @BeforeEach
    void setUp() { controller = new NotificationController(repository, JsonMapper.builder().build()); }

    @Test
    void savesANotificationForADecision() {
        controller.consume(event("e1", "ACCEPTED"));

        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertEquals("client-1", saved.getValue().getClientId());
        assertEquals("Credit request CR-1: ACCEPTED", saved.getValue().getMessage());
        assertNotNull(saved.getValue().getCreatedAt());
    }

    @Test
    void ignoresCreationEvents() {
        controller.consume(event("e2", "CREATED"));
        verify(repository, never()).save(any());
    }

    @Test
    void ignoresAnEventDeliveredTwice() {
        when(repository.existsById("e3")).thenReturn(true);
        controller.consume(event("e3", "REJECTED"));
        verify(repository, never()).save(any());
    }

    @Test
    void onlyTheOwnerMarksANotificationAsRead() {
        when(repository.findById("e1")).thenReturn(java.util.Optional.of(
                new Notification("e1", "client-1", "hello", java.time.Instant.now(), null)));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        assertNotNull(controller.markAsRead("e1", token("client-1")).getReadAt());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> controller.markAsRead("e1", token("client-2")));
        verify(repository, times(1)).save(any());
    }

    private static org.springframework.security.oauth2.jwt.Jwt token(String subject) {
        return org.springframework.security.oauth2.jwt.Jwt.withTokenValue("t").header("alg", "none").subject(subject).build();
    }

    private static String event(String id, String type) {
        return "{\"eventId\":\"%s\",\"type\":\"%s\",\"reference\":\"CR-1\",\"clientId\":\"client-1\"}".formatted(id, type);
    }
}
