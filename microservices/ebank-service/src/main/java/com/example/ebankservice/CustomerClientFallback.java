package com.example.ebankservice;

import org.springframework.stereotype.Component;

@Component
public class CustomerClientFallback implements CustomerClient {
    @Override
    public Customer findById(Long id) {
        return new Customer(id, "Not available", "Not available");
    }
}
