package com.example.creditservice;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface CreditRepository extends JpaRepository<CreditRequest, String> {
    List<CreditRequest> findByClientId(String clientId);
    List<CreditRequest> findByCreatedAtBetween(Instant from, Instant to);
}
