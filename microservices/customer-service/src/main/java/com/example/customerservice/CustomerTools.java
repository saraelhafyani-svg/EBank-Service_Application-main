package com.example.customerservice;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.service.CustomerService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class CustomerTools {
    private final CustomerService service;

    public CustomerTools(CustomerService service) { this.service = service; }

    @McpTool(name = "listCustomers", description = "List all bank customers")
    public List<Customer> listCustomers() { return service.getAllCustomers(); }

    @McpTool(name = "getCustomer", description = "Get a customer by ID")
    public Customer getCustomer(long id) { return service.findCustomerById(id); }
}
