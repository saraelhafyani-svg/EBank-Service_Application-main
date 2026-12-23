package com.example.ebankservice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomerClientFallbackTest {

    private final CustomerClientFallback fallback =
            new CustomerClientFallback();

    @Test
    void shouldReturnFallbackCustomerWhenServiceIsUnavailable() {
        Long customerId = 10L;

        Customer customer = fallback.findById(customerId);

        assertNotNull(customer);
        assertEquals(customerId, customer.id());
        assertEquals("Not available", customer.name());
        assertEquals("Not available", customer.email());
    }

    @Test
    void shouldPreserveCustomerIdInFallbackResponse() {
        Customer customer = fallback.findById(25L);

        assertEquals(25L, customer.id());
    }
}
