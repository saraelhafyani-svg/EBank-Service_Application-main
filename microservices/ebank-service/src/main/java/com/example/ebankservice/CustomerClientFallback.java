package com.example.ebankservice;

import org.springframework.stereotype.Component;

@Component
public class CustomerClientFallback implements CustomerClient {
    private static final String UNAVAILABLE = "Not available";

    static boolean isUnavailable(Customer customer) { 
        return customer != null && UNAVAILABLE.equals(customer.name());
    }

    @Override
    public Customer findById(Long id) {
        return new Customer(id, UNAVAILABLE, UNAVAILABLE);
    }

    @Override
    public Customer me() { return new Customer(null, UNAVAILABLE, UNAVAILABLE); }
}
