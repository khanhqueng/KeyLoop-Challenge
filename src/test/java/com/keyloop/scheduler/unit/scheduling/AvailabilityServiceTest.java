package com.keyloop.scheduler.unit.scheduling;

import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import com.keyloop.scheduler.modules.dealership.entity.Skill;
import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.ServiceBayRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceTypeRepository;
import com.keyloop.scheduler.modules.dealership.repository.TechnicianRepository;
import com.keyloop.scheduler.modules.scheduling.service.AvailabilityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    @Mock
    private ServiceBayRepository serviceBayRepository;

    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private ServiceTypeRepository serviceTypeRepository;

    @InjectMocks
    private AvailabilityService availabilityService;

    private final LocalDate date = LocalDate.of(2025, 6, 15);
    private final List<LocalTime> slots = List.of(LocalTime.of(14, 0), LocalTime.of(14, 30));

    @Test
    void findAvailableBays_returnsAvailableBays() {
        ServiceBay bay = new ServiceBay();
        bay.setId(1L);
        when(serviceBayRepository.findAvailableBays(1L, date, slots)).thenReturn(List.of(bay));

        List<ServiceBay> result = availabilityService.findAvailableBays(1L, date, slots);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(1L);
    }

    @Test
    void findAvailableBays_noAvailable_returnsEmpty() {
        when(serviceBayRepository.findAvailableBays(1L, date, slots)).thenReturn(List.of());

        List<ServiceBay> result = availabilityService.findAvailableBays(1L, date, slots);
        assertThat(result).isEmpty();
    }

    @Test
    void findQualifiedAvailableTechnicians_returnsQualifiedAndFree() {
        Skill skill = new Skill();
        skill.setId(1L);
        ServiceType serviceType = new ServiceType();
        serviceType.setId(1L);
        serviceType.setRequiredSkills(Set.of(skill));

        Technician tech = new Technician();
        tech.setId(1L);

        when(serviceTypeRepository.findById(1L)).thenReturn(Optional.of(serviceType));
        when(technicianRepository.findQualifiedAvailableTechnicians(eq(1L), eq(List.of(1L)), eq(1L), eq(date), eq(slots)))
                .thenReturn(List.of(tech));

        List<Technician> result = availabilityService.findQualifiedAvailableTechnicians(1L, 1L, date, slots);
        assertThat(result).hasSize(1);
    }

    @Test
    void findQualifiedAvailableTechnicians_noneQualified_returnsEmpty() {
        Skill skill = new Skill();
        skill.setId(1L);
        ServiceType serviceType = new ServiceType();
        serviceType.setId(1L);
        serviceType.setRequiredSkills(Set.of(skill));

        when(serviceTypeRepository.findById(1L)).thenReturn(Optional.of(serviceType));
        when(technicianRepository.findQualifiedAvailableTechnicians(eq(1L), eq(List.of(1L)), eq(1L), eq(date), eq(slots)))
                .thenReturn(List.of());

        List<Technician> result = availabilityService.findQualifiedAvailableTechnicians(1L, 1L, date, slots);
        assertThat(result).isEmpty();
    }
}
