package com.example.ebankservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountRestControllerTest {

    @Mock
    private BankAccountRepository repository;

    @Mock
    private CustomerClient customerClient;

    @InjectMocks
    private AccountRestController controller;

    @Test
    void shouldReturnAllAccountsWithCustomers() {
        BankAccount account = new BankAccount(
                "ACC001", Instant.now(), new BigDecimal("1500.0"), "CURRENT", 1L, null
        );

        Customer customer = new Customer(1L, "Sara", "sara@example.com");

        when(repository.findAll()).thenReturn(List.of(account));
        when(customerClient.findById(1L)).thenReturn(customer);

        List<BankAccount> result = controller.all();

        assertEquals(1, result.size());
        assertEquals("ACC001", result.get(0).getId());
        assertEquals("Sara", result.get(0).getCustomer().name());

        verify(repository).findAll();
        verify(customerClient).findById(1L);
    }

    @Test
    void shouldReturnAccountByIdWithCustomer() {
        BankAccount account = new BankAccount(
                "ACC002", Instant.now(), new BigDecimal("2500.0"), "SAVING", 2L, null
        );

        Customer customer = new Customer(2L, "Ali", "ali@example.com");

        when(repository.findById("ACC002")).thenReturn(Optional.of(account));
        when(customerClient.findById(2L)).thenReturn(customer);

        BankAccount result = controller.byId("ACC002");

        assertNotNull(result);
        assertEquals("ACC002", result.getId());
        assertEquals("Ali", result.getCustomer().name());

        verify(repository).findById("ACC002");
        verify(customerClient).findById(2L);
    }

    @Test
    void shouldThrowNotFoundWhenAccountDoesNotExist() {
        when(repository.findById("UNKNOWN")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.byId("UNKNOWN")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(repository).findById("UNKNOWN");
        verifyNoInteractions(customerClient);
    }

    @Test
    void shouldReturnAccountWhenCustomerIsUnavailable() {
        BankAccount account = new BankAccount(
                "ACC003", Instant.now(), new BigDecimal("3000.0"), "CURRENT", 3L, null
        );

        Customer fallbackCustomer =
                new Customer(3L, "Not available", "Not available");

        when(repository.findById("ACC003")).thenReturn(Optional.of(account));
        when(customerClient.findById(3L)).thenReturn(fallbackCustomer);

        BankAccount result = controller.byId("ACC003");

        assertNotNull(result);
        assertEquals("Not available", result.getCustomer().name());
    }

    @Test
    void shouldLoadEachCustomerOnlyOnce() {
        when(repository.findAll()).thenReturn(List.of(
                new BankAccount("A1", Instant.now(), BigDecimal.ONE, "CURRENT", 1L, null),
                new BankAccount("A2", Instant.now(), BigDecimal.TEN, "SAVING", 1L, null)));
        when(customerClient.findById(1L)).thenReturn(new Customer(1L, "Sara", "sara@example.com"));

        List<BankAccount> result = controller.all();

        assertEquals("Sara", result.get(1).getCustomer().name());
        verify(customerClient, times(1)).findById(1L);
    }
}
