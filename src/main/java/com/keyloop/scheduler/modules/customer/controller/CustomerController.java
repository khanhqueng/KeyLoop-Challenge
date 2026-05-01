package com.keyloop.scheduler.modules.customer.controller;

import com.keyloop.scheduler.modules.customer.entity.Customer;
import com.keyloop.scheduler.modules.customer.entity.Vehicle;
import com.keyloop.scheduler.modules.customer.service.CustomerService;
import com.keyloop.scheduler.modules.customer.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final VehicleService vehicleService;

    @GetMapping
    public ResponseEntity<List<Customer>> getAll() {
        return ResponseEntity.ok(customerService.findAll());
    }

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody Customer customer) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(customer));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getById(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.findById(id));
    }

    @GetMapping("/{id}/vehicles")
    public ResponseEntity<List<Vehicle>> getVehicles(@PathVariable Long id) {
        return ResponseEntity.ok(vehicleService.findByCustomerId(id));
    }

    @PostMapping("/{id}/vehicles")
    public ResponseEntity<Vehicle> addVehicle(@PathVariable Long id, @RequestBody Vehicle vehicle) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicleService.create(id, vehicle));
    }
}
