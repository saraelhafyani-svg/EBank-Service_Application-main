package com.example.ebankservice;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {
    private final BankAccountRepository accounts;
    private final CustomerClient customers;
    private final AccountOperationRepository operations;

    public AccountService(BankAccountRepository accounts, CustomerClient customers,
                          AccountOperationRepository operations) {
        this.operations = operations;
        this.accounts = accounts;
        this.customers = customers;
    }

    @Transactional
    public BankAccount open(String type, BigDecimal initialBalance, Long customerId) {
        Customer customer = customers.findById(customerId);
        if (CustomerClientFallback.isUnavailable(customer))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "customer-service is unavailable");
        if (isMissing(customer))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        BigDecimal balance = initialBalance == null ? BigDecimal.ZERO : initialBalance;
        return accounts.save(new BankAccount(UUID.randomUUID().toString(), Instant.now(),
                balance, type, customerId, customer));
    }

    /** A 404 gives null without a body, or an empty record when the body is a problem detail. */
    private static boolean isMissing(Customer customer) { return customer == null || customer.id() == null; }

    @Transactional
    public AccountOperation deposit(String accountId, BigDecimal amount, String description) {
        return apply(lock(accountId), AccountOperation.Type.CREDIT, amount, description);
    }

    @Transactional
    public AccountOperation withdraw(String accountId, BigDecimal amount, String description) {
        return apply(lock(accountId), AccountOperation.Type.DEBIT, amount, description);
    }

    public List<BankAccount> byCustomer(Long customerId) { return accounts.findByCustomerId(customerId); }

    /** Accounts of the logged-in client. */
    public List<BankAccount> mine() {
        Customer me = customers.me();
        if (CustomerClientFallback.isUnavailable(me))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "customer-service is unavailable");
        if (isMissing(me)) return List.of();
        var list = accounts.findByCustomerId(me.id());
        list.forEach(a -> a.setCustomer(me));
        return list;
    }

    /** History of an account, only if it belongs to the logged-in client. */
    public List<AccountOperation> myHistory(String accountId) {
        if (mine().stream().noneMatch(a -> a.getId().equals(accountId)))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        return operations.findByAccountIdOrderByIdDesc(accountId);
    }

    public List<AccountOperation> history(String accountId) {
        if (!accounts.existsById(accountId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        return operations.findByAccountIdOrderByIdDesc(accountId);
    }

    /** Both sides succeed or neither does. */
    @Transactional
    public void transfer(String fromId, String toId, BigDecimal amount, String description) {
        if (fromId.equals(toId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Accounts must be different");
        // Always lock in the same order: two opposite transfers cannot deadlock
        boolean fromFirst = fromId.compareTo(toId) < 0;
        BankAccount first = lock(fromFirst ? fromId : toId);
        BankAccount second = lock(fromFirst ? toId : fromId);
        BankAccount from = fromFirst ? first : second;
        BankAccount to = fromFirst ? second : first;
        String label = description == null || description.isBlank() ? "" : ": " + description;
        apply(from, AccountOperation.Type.DEBIT, amount, "Transfer to " + toId + label);
        apply(to, AccountOperation.Type.CREDIT, amount, "Transfer from " + fromId + label);
    }

    private BankAccount lock(String id) {
        return accounts.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private AccountOperation apply(BankAccount account, AccountOperation.Type type,
                                   BigDecimal amount, String description) {
        if (amount == null || amount.signum() <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be positive");
        BigDecimal balance = type == AccountOperation.Type.CREDIT
                ? account.getBalance().add(amount) : account.getBalance().subtract(amount);
        if (balance.signum() < 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient balance");
        account.setBalance(balance);
        return operations.save(new AccountOperation(null, account.getId(), type, amount, balance,
                description, Instant.now()));
    }
}
