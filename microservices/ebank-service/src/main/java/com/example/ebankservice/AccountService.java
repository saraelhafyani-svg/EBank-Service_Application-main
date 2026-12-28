package com.example.ebankservice;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class AccountService {
    private final BankAccountRepository accounts;
    private final CustomerClient customers;

    public AccountService(BankAccountRepository accounts, CustomerClient customers) {
        this.accounts = accounts;
        this.customers = customers;
    }

    @Transactional
    public BankAccount open(String type, BigDecimal initialBalance, Long customerId) {
        Customer customer = customers.findById(customerId);
        if (customer == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        if (CustomerClientFallback.isUnavailable(customer))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "customer-service is unavailable");
        BigDecimal balance = initialBalance == null ? BigDecimal.ZERO : initialBalance;
        return accounts.save(new BankAccount(UUID.randomUUID().toString(), Instant.now(),
                balance, type, customerId, customer));
    }
}
