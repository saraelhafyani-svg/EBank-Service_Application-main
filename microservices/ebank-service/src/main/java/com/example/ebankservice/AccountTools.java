package com.example.ebankservice;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class AccountTools {
    private final AccountRestController accounts;

    public AccountTools(AccountRestController accounts) { this.accounts = accounts; }

    @McpTool(name = "listAccounts", description = "List all bank accounts with their customers")
    public List<BankAccount> listAccounts() { return accounts.all(); }

    @McpTool(name = "getAccount", description = "Get a bank account by ID")
    public BankAccount getAccount(String id) { return accounts.byId(id); }
}
