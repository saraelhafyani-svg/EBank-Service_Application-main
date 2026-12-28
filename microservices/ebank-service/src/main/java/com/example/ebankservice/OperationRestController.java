package com.example.ebankservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/accounts")
public class OperationRestController {
    public record Movement(
            @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @Size(max = 100) String description) {}

    public record Transfer(
            @NotBlank String from, @NotBlank String to,
            @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @Size(max = 100) String description) {}

    private final AccountService service;

    public OperationRestController(AccountService service) { this.service = service; }

    @GetMapping("/{id}/operations")
    public List<AccountOperation> history(@PathVariable String id) { return service.history(id); }

    @GetMapping("/mine/{id}/operations")
    public List<AccountOperation> myHistory(@PathVariable String id) { return service.myHistory(id); }

    @PostMapping("/{id}/deposit")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperation deposit(@PathVariable String id, @Valid @RequestBody Movement body) {
        return service.deposit(id, body.amount(), body.description());
    }

    @PostMapping("/{id}/withdraw")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperation withdraw(@PathVariable String id, @Valid @RequestBody Movement body) {
        return service.withdraw(id, body.amount(), body.description());
    }

    @PostMapping("/transfer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(@Valid @RequestBody Transfer body) {
        service.transfer(body.from(), body.to(), body.amount(), body.description());
    }
}
