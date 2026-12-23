package com.example.ebankservice;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Data @NoArgsConstructor @AllArgsConstructor
public class BankAccount {
    @Id
    private String id;
    private Instant createdAt;
    private double balance;
    private String type;
    private Long customerId;
    @Transient
    private Customer customer;
}
