package com.example.ebankservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;

@RestController
@RequestMapping("/accounts")
public class AccountRestController {
    public record NewAccount(
            @NotNull @Pattern(regexp = "SAVING-ACCOUNT|CURRENT-ACCOUNT") String type,
            @PositiveOrZero @Digits(integer = 17, fraction = 2) BigDecimal initialBalance,
            @NotNull Long customerId) {}

    private final BankAccountRepository repository;
    private final CustomerClient customerClient;
    private final AccountService service;

    public AccountRestController(BankAccountRepository repository, CustomerClient customerClient,
                                 AccountService service) {
        this.service = service;
        this.repository = repository;
        this.customerClient = customerClient;
    }

    @GetMapping
    public List<BankAccount> all() {
        // One call per customer, not one per account
        var customers = new HashMap<Long, Customer>();
        var accounts = repository.findAll();
        accounts.forEach(a -> a.setCustomer(
                customers.computeIfAbsent(a.getCustomerId(), customerClient::findById)));
        return accounts;
    }

    @GetMapping("/{id}")
    public BankAccount byId(@PathVariable String id) {
        return repository.findById(id).map(this::withCustomer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    @GetMapping("/mine")
    public List<BankAccount> mine() { return service.mine(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BankAccount open(@Valid @RequestBody NewAccount body) {
        return service.open(body.type(), body.initialBalance(), body.customerId());
    }

    private BankAccount withCustomer(BankAccount account) {
        account.setCustomer(customerClient.findById(account.getCustomerId()));
        return account;
    }
}
