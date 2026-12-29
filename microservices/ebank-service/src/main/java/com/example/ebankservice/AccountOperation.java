package com.example.ebankservice;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/** One line of an account statement. Operations are never modified or deleted. */
@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class AccountOperation {
    public enum Type { CREDIT, DEBIT }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String accountId;
    @Enumerated(EnumType.STRING)
    private Type type;
    @Column(precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(precision = 19, scale = 2)
    private BigDecimal balanceAfter;
    private String description;
    private Instant createdAt;
}
