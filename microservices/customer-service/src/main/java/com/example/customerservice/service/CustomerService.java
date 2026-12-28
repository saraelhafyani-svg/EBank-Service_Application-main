package com.example.customerservice.service;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.repository.CustomerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    public Customer findCustomerById(Long id) {
        return customerRepository.findById(id).orElseThrow(CustomerService::notFound);
    }

    public Customer findCustomerByEmail(String email) {
        return customerRepository.findByEmailIgnoreCase(email == null ? "" : email)
                .orElseThrow(CustomerService::notFound);
    }

    public Customer saveCustomer(Customer customer) {
        // The id is generated here: a caller must not overwrite an existing customer
        customer.setId(null);
        checkEmailIsFree(customer.getEmail(), null);
        return customerRepository.save(customer);
    }

    public Customer updateCustomer(Long id, Customer changes) {
        Customer customer = findCustomerById(id);
        checkEmailIsFree(changes.getEmail(), id);
        customer.setName(changes.getName());
        customer.setEmail(changes.getEmail());
        return customerRepository.save(customer);
    }

    public void deleteCustomer(Long id) {
        if (!customerRepository.existsById(id)) throw notFound();
        customerRepository.deleteById(id);
    }

    private void checkEmailIsFree(String email, Long ownerId) {
        customerRepository.findByEmailIgnoreCase(email)
                .filter(other -> !other.getId().equals(ownerId))
                .ifPresent(other -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already used");
                });
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
    }
}
