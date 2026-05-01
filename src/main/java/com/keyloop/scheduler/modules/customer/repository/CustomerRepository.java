package com.keyloop.scheduler.modules.customer.repository;

import com.keyloop.scheduler.modules.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
}
