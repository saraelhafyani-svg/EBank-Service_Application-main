package com.example.notificationservice;

import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.List;

@RestController
public class NotificationController {
    record Event(String eventId, String type, String reference, String clientId) {}

    private final NotificationRepository repository;
    private final JsonMapper mapper;

    public NotificationController(NotificationRepository repository, JsonMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "credit-events", groupId = "notifications")
    public void consume(String json) {
        var e = mapper.readValue(json, Event.class);
        if (e.type().equals("CREATED") || repository.existsById(e.eventId())) return;
        repository.save(new Notification(e.eventId(), e.clientId(),
                "Credit request " + e.reference() + ": " + e.type(), Instant.now(), null));
    }

    @GetMapping("/notifications")
    @PreAuthorize("hasRole('CLIENT')")
    public List<Notification> mine(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByClientIdOrderByCreatedAtDesc(jwt.getSubject());
    }

    @PutMapping("/notifications/{eventId}/read")
    @PreAuthorize("hasRole('CLIENT')")
    public Notification markAsRead(@PathVariable String eventId, @AuthenticationPrincipal Jwt jwt) {
        // Same answer for an unknown id and for another client's notification
        var notification = repository.findById(eventId)
                .filter(n -> n.getClientId().equals(jwt.getSubject()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (notification.getReadAt() == null) notification.setReadAt(Instant.now());
        return repository.save(notification);
    }
}
