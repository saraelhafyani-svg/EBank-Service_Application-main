package com.example.notificationservice;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class Notification {
    @Id private String eventId;
    private String clientId;
    private String message;
}
