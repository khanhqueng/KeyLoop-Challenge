package com.keyloop.scheduler.modules.dealership.service;

import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.TechnicianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TechnicianService {

    private final TechnicianRepository technicianRepository;

    @Transactional(readOnly = true)
    public List<Technician> findByDealershipId(Long dealershipId) {
        return technicianRepository.findByDealershipId(dealershipId);
    }
}
