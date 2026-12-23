package com.example.customerservice;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInit implements CommandLineRunner {
    private final CustomerRepository repository;

    public DataInit(CustomerRepository repository) { this.repository = repository; }

    @Override
    public void run(String... args) {
Customer c1 = new Customer();
c1.setName("Mohamed");
c1.setEmail("mohamed@example.com");
repository.save(c1);

Customer c2 = new Customer();
c2.setName("Imane");
c2.setEmail("imane@example.com");
repository.save(c2);    }
}
