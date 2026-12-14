package com.ridehailing.service;

import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CustomerService {
    private final List<Customer> customers = new ArrayList<>();

    public Customer register(Customer customer) {
        customers.add(customer);
        return customer;
    }

    public List<Customer> all() {
        return Collections.unmodifiableList(customers);
    }
}
