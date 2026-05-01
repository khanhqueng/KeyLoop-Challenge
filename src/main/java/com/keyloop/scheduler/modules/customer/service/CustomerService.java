package com.keyloop.scheduler.modules.customer.service;

import com.keyloop.scheduler.modules.customer.entity.Customer;
import com.keyloop.scheduler.modules.customer.repository.CustomerRepository;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public List<Customer> findAll() {
        return customerRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Customer findById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    @Transactional
    public Customer create(Customer customer) {
        return customerRepository.save(customer);
    }
}
