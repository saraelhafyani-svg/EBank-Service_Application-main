package com.example.ebankservice;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "customer-service", fallback = CustomerClientFallback.class)
public interface CustomerClient {
    @GetMapping("/customers/{id}")
    Customer findById(@PathVariable("id") Long id);
}
