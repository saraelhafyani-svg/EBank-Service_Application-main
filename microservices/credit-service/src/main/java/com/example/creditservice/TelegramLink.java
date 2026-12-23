package com.example.creditservice;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class TelegramLink {
    @Id private Long chatId;
    private String clientId;
}
