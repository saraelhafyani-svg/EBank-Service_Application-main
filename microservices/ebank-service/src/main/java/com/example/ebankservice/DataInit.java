package com.example.ebankservice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Component
public class DataInit implements CommandLineRunner {
    private final BankAccountRepository repository;

    public DataInit(BankAccountRepository repository) { this.repository = repository; }

    @Override
    public void run(String... args) {
        for (long customerId = 1; customerId <= 3; customerId++) {
            for (String type : new String[]{"SAVING-ACCOUNT", "CURRENT-ACCOUNT"}) {
                repository.save(new BankAccount(UUID.randomUUID().toString(), Instant.now(),
                        BigDecimal.valueOf(Math.round(Math.random() * 90000), 0).setScale(2), type, customerId, null));
            }
        }
    }
}
