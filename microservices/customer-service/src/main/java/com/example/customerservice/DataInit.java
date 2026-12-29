package com.example.customerservice;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Demo customers. The first two match the Keycloak users client1 and client2 by email. */
@Component
public class DataInit implements CommandLineRunner {
    private final CustomerRepository repository;

    public DataInit(CustomerRepository repository) { this.repository = repository; }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        for (String name : List.of("Mohamed", "Imane", "Yassine")) {
            repository.save(new Customer(null, name, name.toLowerCase() + "@example.com"));
        }
    }
}
