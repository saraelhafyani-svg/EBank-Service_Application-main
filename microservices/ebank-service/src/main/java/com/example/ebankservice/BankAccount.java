package com.example.ebankservice;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class BankAccount {
    @Id
    private String id;
    private Instant createdAt;
    @Column(precision = 19, scale = 2)
    private BigDecimal balance;
    private String type;
    private Long customerId;
    @Transient
    private Customer customer;
}
