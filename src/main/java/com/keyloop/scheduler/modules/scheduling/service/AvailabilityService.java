package com.keyloop.scheduler.modules.scheduling.service;

import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.ServiceBayRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceTypeRepository;
import com.keyloop.scheduler.modules.dealership.repository.TechnicianRepository;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final ServiceBayRepository serviceBayRepository;
    private final TechnicianRepository technicianRepository;
    private final ServiceTypeRepository serviceTypeRepository;

    public List<ServiceBay> findAvailableBays(Long dealershipId, LocalDate date, List<LocalTime> slots) {
        return serviceBayRepository.findAvailableBays(dealershipId, date, slots);
    }

    public List<Technician> findQualifiedAvailableTechnicians(
            Long dealershipId, Long serviceTypeId, LocalDate date, List<LocalTime> slots) {

        ServiceType serviceType = serviceTypeRepository.findById(serviceTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceType not found"));

        List<Long> requiredSkillIds = serviceType.getRequiredSkills().stream()
                .map(skill -> skill.getId())
                .collect(Collectors.toList());

        if (requiredSkillIds.isEmpty()) {
            return technicianRepository.findByDealershipId(dealershipId);
        }

        return technicianRepository.findQualifiedAvailableTechnicians(
                dealershipId, requiredSkillIds, requiredSkillIds.size(), date, slots);
    }
}
