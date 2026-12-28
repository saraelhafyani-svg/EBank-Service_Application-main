
package com.example.ebankmsapp.controllers;

import com.example.ebankmsapp.entities.Customer;
import com.example.ebankmsapp.service.CustomerService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/customers")
public class CustomerRestController {

    private CustomerService customerService;

    public CustomerRestController(CustomerService customerService) {
        this.customerService = customerService;
    }

    public List<Customer> getAllCustomers() {
        return customerService.getAllCustomers();
    }

    public Customer findCustomerById(Long id) {
        return customerService.findCustomerById(id);
    }

    public Customer saveCustomer(Customer customer) {
        return customerService.saveCustomer(customer);
    }

}
