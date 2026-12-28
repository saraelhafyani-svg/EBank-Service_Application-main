package com.example.ebankservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock
    private BankAccountRepository accounts;
    @Mock
    private CustomerClient customers;
    @Mock
    private AccountOperationRepository operations;
    @InjectMocks
    private AccountService service;

    @Test
    void opensAnAccountForAKnownCustomer() {
        when(customers.findById(1L)).thenReturn(new Customer(1L, "Sara", "sara@example.com"));
        when(accounts.save(any())).thenAnswer(i -> i.getArgument(0));

        BankAccount account = service.open("CURRENT-ACCOUNT", null, 1L);

        assertNotNull(account.getId());
        assertEquals(BigDecimal.ZERO, account.getBalance());
        assertEquals("Sara", account.getCustomer().name());
    }

    @Test
    void refusesAnUnknownCustomer() {
        when(customers.findById(9L)).thenReturn(null);
        assertStatus(HttpStatus.NOT_FOUND, () -> service.open("CURRENT-ACCOUNT", BigDecimal.TEN, 9L));
        verifyNoInteractions(accounts);
    }

    @Test
    void refusesToOpenWhenCustomerServiceIsDown() {
        when(customers.findById(1L)).thenReturn(new CustomerClientFallback().findById(1L));
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.open("CURRENT-ACCOUNT", BigDecimal.TEN, 1L));
        verifyNoInteractions(accounts);
    }

    @Test
    void depositIncreasesTheBalance() {
        BankAccount account = account("A", "100.00");
        when(operations.save(any())).thenAnswer(i -> i.getArgument(0));

        AccountOperation operation = service.deposit("A", new BigDecimal("50.25"), "Cash");

        assertEquals(new BigDecimal("150.25"), account.getBalance());
        assertEquals(AccountOperation.Type.CREDIT, operation.getType());
        assertEquals(new BigDecimal("150.25"), operation.getBalanceAfter());
    }

    @Test
    void withdrawalCanEmptyTheAccountButNotOverdrawIt() {
        BankAccount account = account("A", "100.00");
        when(operations.save(any())).thenAnswer(i -> i.getArgument(0));

        service.withdraw("A", new BigDecimal("100.00"), null);
        assertEquals(0, account.getBalance().signum());

        assertStatus(HttpStatus.CONFLICT, () -> service.withdraw("A", new BigDecimal("0.01"), null));
        verify(operations, times(1)).save(any());
    }

    @Test
    void refusesZeroNegativeOrMissingAmounts() {
        account("A", "100.00");
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.deposit("A", BigDecimal.ZERO, null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.withdraw("A", new BigDecimal("-5"), null));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.deposit("A", null, null));
        verifyNoInteractions(operations);
    }

    @Test
    void refusesOperationsOnAnUnknownAccount() {
        assertStatus(HttpStatus.NOT_FOUND, () -> service.deposit("NONE", BigDecimal.ONE, null));
    }

    @Test
    void transferMovesMoneyBetweenAccounts() {
        BankAccount from = account("B", "100.00");
        BankAccount to = account("A", "10.00");

        service.transfer("B", "A", new BigDecimal("40.00"), "Rent");

        assertEquals(new BigDecimal("60.00"), from.getBalance());
        assertEquals(new BigDecimal("50.00"), to.getBalance());
        verify(operations, times(2)).save(any());
        var order = inOrder(accounts);
        order.verify(accounts).findForUpdate("A");
        order.verify(accounts).findForUpdate("B");
    }

    @Test
    void transferRefusesTheSameAccountOrAnInsufficientBalance() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.transfer("A", "A", BigDecimal.ONE, null));

        account("A", "5.00");
        BankAccount to = account("B", "0.00");
        assertStatus(HttpStatus.CONFLICT, () -> service.transfer("A", "B", BigDecimal.TEN, null));
        assertEquals(new BigDecimal("0.00"), to.getBalance());
    }

    @Test
    void clientSeesOnlyItsOwnAccounts() {
        var own = new BankAccount("A", java.time.Instant.now(), BigDecimal.TEN, "CURRENT-ACCOUNT", 2L, null);
        when(customers.me()).thenReturn(new Customer(2L, "Imane", "imane@example.com"));
        when(accounts.findByCustomerId(2L)).thenReturn(java.util.List.of(own));

        assertEquals("Imane", service.mine().get(0).getCustomer().name());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.myHistory("SOMEONE-ELSE"));
        verifyNoInteractions(operations);
    }

    @Test
    void clientWithoutCustomerRecordHasNoAccounts() {
        assertTrue(service.mine().isEmpty());
        when(customers.me()).thenReturn(new CustomerClientFallback().me());
        assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> service.mine());
    }

    private BankAccount account(String id, String balance) {
        var account = new BankAccount(id, java.time.Instant.now(), new BigDecimal(balance), "CURRENT-ACCOUNT", 1L, null);
        when(accounts.findForUpdate(id)).thenReturn(java.util.Optional.of(account));
        return account;
    }

    private static void assertStatus(HttpStatus expected, org.junit.jupiter.api.function.Executable call) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, call).getStatusCode());
    }
}
