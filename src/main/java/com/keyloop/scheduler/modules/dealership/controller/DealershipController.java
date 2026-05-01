package com.keyloop.scheduler.modules.dealership.controller;

import com.keyloop.scheduler.modules.dealership.entity.Dealership;
import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.ServiceTypeRepository;
import com.keyloop.scheduler.modules.dealership.service.BayService;
import com.keyloop.scheduler.modules.dealership.service.DealershipService;
import com.keyloop.scheduler.modules.dealership.service.TechnicianService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DealershipController {

    private final DealershipService dealershipService;
    private final BayService bayService;
    private final TechnicianService technicianService;
    private final ServiceTypeRepository serviceTypeRepository;

    @GetMapping("/dealerships")
    public ResponseEntity<List<Dealership>> getAllDealerships() {
        return ResponseEntity.ok(dealershipService.findAll());
    }

    @PostMapping("/dealerships")
    public ResponseEntity<Dealership> createDealership(@RequestBody Dealership dealership) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dealershipService.create(dealership));
    }

    @GetMapping("/dealerships/{id}/bays")
    public ResponseEntity<List<ServiceBay>> getBays(@PathVariable Long id) {
        return ResponseEntity.ok(bayService.findByDealershipId(id));
    }

    @GetMapping("/dealerships/{id}/technicians")
    public ResponseEntity<List<Technician>> getTechnicians(@PathVariable Long id) {
        return ResponseEntity.ok(technicianService.findByDealershipId(id));
    }

    @GetMapping("/service-types")
    public ResponseEntity<List<ServiceType>> getServiceTypes() {
        return ResponseEntity.ok(serviceTypeRepository.findAll());
    }
}
