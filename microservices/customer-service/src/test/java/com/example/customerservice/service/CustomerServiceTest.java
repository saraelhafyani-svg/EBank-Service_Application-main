package com.example.customerservice.service;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    @Test
    void shouldReturnAllCustomers() {
        List<Customer> customers = List.of(
            new Customer(1L, "Sara", "sara@example.com"),
            new Customer(2L, "Ali", "ali@example.com")
        );

        when(customerRepository.findAll()).thenReturn(customers);

        List<Customer> result = customerService.getAllCustomers();

        assertEquals(2, result.size());
        assertEquals("Sara", result.get(0).getName());
        verify(customerRepository).findAll();
    }

    @Test
    void shouldFindCustomerById() {
        Customer customer = new Customer(1L, "Sara", "sara@example.com");

        when(customerRepository.findById(1L))
            .thenReturn(Optional.of(customer));

        Customer result = customerService.findCustomerById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Sara", result.getName());
        verify(customerRepository).findById(1L);
    }

    @Test
    void shouldThrowNotFoundWhenCustomerDoesNotExist() {
        when(customerRepository.findById(99L))
            .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> customerService.findCustomerById(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldSaveCustomer() {
        Customer customer = new Customer(null, "Sara", "sara@example.com");
        Customer savedCustomer = new Customer(1L, "Sara", "sara@example.com");

        when(customerRepository.save(customer)).thenReturn(savedCustomer);

        Customer result = customerService.saveCustomer(customer);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Sara", result.getName());
        verify(customerRepository).save(customer);
    }

    @Test
    void shouldDeleteCustomer() {
        when(customerRepository.existsById(1L)).thenReturn(true);

        customerService.deleteCustomer(1L);
        verify(customerRepository).deleteById(1L);
    }

    @Test
    void shouldThrowNotFoundWhenDeletingUnknownCustomer() {
        when(customerRepository.existsById(99L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> customerService.deleteCustomer(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(customerRepository, never()).deleteById(any());
    }

    @Test
    void shouldRejectDuplicateEmail() {
        when(customerRepository.findByEmailIgnoreCase("sara@example.com"))
            .thenReturn(Optional.of(new Customer(1L, "Sara", "sara@example.com")));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> customerService.saveCustomer(new Customer(null, "Other", "sara@example.com"))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void shouldIgnoreIdSentByTheCaller() {
        when(customerRepository.save(any(Customer.class))).thenAnswer(i -> i.getArgument(0));

        Customer result = customerService.saveCustomer(new Customer(1L, "Sara", "sara@example.com"));

        assertNull(result.getId());
    }

    @Test
    void shouldUpdateCustomerAndKeepItsOwnEmail() {
        Customer existing = new Customer(1L, "Sara", "sara@example.com");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(customerRepository.findByEmailIgnoreCase("sara@example.com")).thenReturn(Optional.of(existing));
        when(customerRepository.save(existing)).thenReturn(existing);

        Customer result = customerService.updateCustomer(1L, new Customer(null, "Sara E.", "sara@example.com"));

        assertEquals(1L, result.getId());
        assertEquals("Sara E.", result.getName());
    }
}
