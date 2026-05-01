package com.keyloop.scheduler.modules.dealership.service;

import com.keyloop.scheduler.modules.dealership.entity.Dealership;
import com.keyloop.scheduler.modules.dealership.repository.DealershipRepository;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DealershipService {

    private final DealershipRepository dealershipRepository;

    @Transactional(readOnly = true)
    public List<Dealership> findAll() {
        return dealershipRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Dealership findById(Long id) {
        return dealershipRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dealership not found"));
    }

    @Transactional
    public Dealership create(Dealership dealership) {
        return dealershipRepository.save(dealership);
    }
}
