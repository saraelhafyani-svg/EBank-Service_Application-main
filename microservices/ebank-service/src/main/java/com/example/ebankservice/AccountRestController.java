package com.example.ebankservice;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/accounts")
public class AccountRestController {
    private final BankAccountRepository repository;
    private final CustomerClient customerClient;

    public AccountRestController(BankAccountRepository repository, CustomerClient customerClient) {
        this.repository = repository;
        this.customerClient = customerClient;
    }

    @GetMapping
    public List<BankAccount> all() {
        return repository.findAll().stream().map(this::withCustomer).toList();
    }

    @GetMapping("/{id}")
    public BankAccount byId(@PathVariable String id) {
        return repository.findById(id).map(this::withCustomer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private BankAccount withCustomer(BankAccount account) {
        account.setCustomer(customerClient.findById(account.getCustomerId()));
        return account;
    }
}
