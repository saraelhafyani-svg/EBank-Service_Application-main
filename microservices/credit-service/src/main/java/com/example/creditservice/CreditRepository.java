package com.example.creditservice;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface CreditRepository extends JpaRepository<CreditRequest, String> {
    List<CreditRequest> findByClientIdOrderByCreatedAtDesc(String clientId);
    List<CreditRequest> findAllByOrderByCreatedAtDesc();
    List<CreditRequest> findByCreatedAtBetween(Instant from, Instant to);
}
