package com.example.ebankservice;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// dismiss404: an unknown customer gives null, an unreachable service gives the fallback
@FeignClient(name = "customer-service", dismiss404 = true, fallback = CustomerClientFallback.class)
public interface CustomerClient {
    @GetMapping("/customers/{id}")
    Customer findById(@PathVariable("id") Long id);

    /** Customer record of the user whose token is relayed. */
    @GetMapping("/customers/me")
    Customer me();
}
