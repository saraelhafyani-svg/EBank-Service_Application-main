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

    private static String event(String id, String type) {
        return "{\"eventId\":\"%s\",\"type\":\"%s\",\"reference\":\"CR-1\",\"clientId\":\"client-1\"}".formatted(id, type);
    }
}
