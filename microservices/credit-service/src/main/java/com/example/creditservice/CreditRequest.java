package com.example.creditservice;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
public class CreditRequest {
    @Id private String reference;
    private String clientId;
    private BigDecimal amount;
    private int months;
    private String status;
    private String reason;
    private Instant createdAt;
    private Instant decidedAt;
    @Version private Long version;
}
