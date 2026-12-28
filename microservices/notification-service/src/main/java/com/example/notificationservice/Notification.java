package com.example.notificationservice;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class Notification {
    @Id private String eventId;
    private String clientId;
    private String message;
    private Instant createdAt;
    /** Null until the client has read it. */
    private Instant readAt;
}
