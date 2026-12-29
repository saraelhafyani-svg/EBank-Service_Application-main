package com.example.ebankservice;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;
import java.util.List;

/** Read-only on purpose: a language model must not be able to create accounts or move money. */
@Component
public class AccountTools {
    private final AccountRestController accounts;
    private final AccountService service;

    public AccountTools(AccountRestController accounts, AccountService service) {
        this.accounts = accounts;
        this.service = service;
    }

    @McpTool(name = "listAccounts", description = "List all bank accounts with their customers")
    public List<BankAccount> listAccounts() { return accounts.all(); }

    @McpTool(name = "getAccount", description = "Get a bank account by ID")
    public BankAccount getAccount(String id) { return accounts.byId(id); }

    @McpTool(name = "listAccountsByCustomer", description = "List the bank accounts of a customer, by customer ID")
    public List<BankAccount> listAccountsByCustomer(long customerId) { return service.byCustomer(customerId); }

    @McpTool(name = "listOperations", description = "List the deposits, withdrawals and transfers of an account, newest first")
    public List<AccountOperation> listOperations(String accountId) { return service.history(accountId); }
}
