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

    private static void assertStatus(HttpStatus expected, org.junit.jupiter.api.function.Executable call) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, call).getStatusCode());
    }
}
