package com.keyloop.scheduler.modules.customer.service;

import com.keyloop.scheduler.modules.customer.entity.Customer;
import com.keyloop.scheduler.modules.customer.entity.Vehicle;
import com.keyloop.scheduler.modules.customer.repository.CustomerRepository;
import com.keyloop.scheduler.modules.customer.repository.VehicleRepository;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public List<Vehicle> findByCustomerId(Long customerId) {
        return vehicleRepository.findByCustomerId(customerId);
    }

    @Transactional
    public Vehicle create(Long customerId, Vehicle vehicle) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        vehicle.setCustomer(customer);
        return vehicleRepository.save(vehicle);
    }
}
