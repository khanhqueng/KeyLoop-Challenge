package com.keyloop.scheduler.modules.booking.service;

import com.keyloop.scheduler.modules.appointment.entity.Appointment;
import com.keyloop.scheduler.modules.appointment.repository.AppointmentRepository;
import com.keyloop.scheduler.modules.booking.dto.*;
import com.keyloop.scheduler.modules.customer.entity.Customer;
import com.keyloop.scheduler.modules.customer.entity.Vehicle;
import com.keyloop.scheduler.modules.customer.repository.CustomerRepository;
import com.keyloop.scheduler.modules.customer.repository.VehicleRepository;
import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.DealershipRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceBayRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceTypeRepository;
import com.keyloop.scheduler.modules.dealership.repository.TechnicianRepository;
import com.keyloop.scheduler.modules.scheduling.entity.BaySlot;
import com.keyloop.scheduler.modules.scheduling.entity.TechnicianSlot;
import com.keyloop.scheduler.modules.scheduling.repository.BaySlotRepository;
import com.keyloop.scheduler.modules.scheduling.repository.TechnicianSlotRepository;
import com.keyloop.scheduler.modules.scheduling.service.AvailabilityService;
import com.keyloop.scheduler.modules.scheduling.service.SlotService;
import com.keyloop.scheduler.shared.exception.BookingConflictException;
import com.keyloop.scheduler.shared.exception.NoAvailabilityException;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final CustomerRepository customerRepository;
    private final VehicleRepository vehicleRepository;
    private final DealershipRepository dealershipRepository;
    private final ServiceTypeRepository serviceTypeRepository;
    private final ServiceBayRepository serviceBayRepository;
    private final TechnicianRepository technicianRepository;
    private final AppointmentRepository appointmentRepository;
    private final BaySlotRepository baySlotRepository;
    private final TechnicianSlotRepository technicianSlotRepository;
    private final SlotService slotService;
    private final AvailabilityService availabilityService;

    @Transactional
    public BookingResponseDto book(BookingRequestDto request) {

        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Vehicle vehicle = vehicleRepository.findById(request.getVehicleId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        ServiceType serviceType = serviceTypeRepository.findById(request.getServiceTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("ServiceType not found"));
        ServiceBay bay = serviceBayRepository.findById(request.getBayId())
                .orElseThrow(() -> new ResourceNotFoundException("Service bay not found"));
        Technician technician = technicianRepository.findById(request.getTechnicianId())
                .orElseThrow(() -> new ResourceNotFoundException("Technician not found"));

        LocalDateTime startTime = request.getDesiredStartTime();
        LocalDateTime endTime = startTime.plusMinutes(serviceType.getDurationMinutes());
        LocalDate date = startTime.toLocalDate();
        List<LocalTime> slots = slotService.generateSlots(startTime.toLocalTime(),
                serviceType.getDurationMinutes());

        Appointment appointment = new Appointment();
        appointment.setCustomer(customer);
        appointment.setVehicle(vehicle);
        appointment.setDealership(dealershipRepository.getReferenceById(request.getDealershipId()));
        appointment.setServiceType(serviceType);
        appointment.setBay(bay);
        appointment.setTechnician(technician);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setStatus("CONFIRMED");
        appointment = appointmentRepository.save(appointment);

        try {
            final Long appointmentId = appointment.getId();
            baySlotRepository.saveAll(
                    slots.stream()
                            .map(slot -> new BaySlot(bay.getId(), date, slot, appointmentId))
                            .toList()
            );
            technicianSlotRepository.saveAll(
                    slots.stream()
                            .map(slot -> new TechnicianSlot(technician.getId(), date, slot, appointmentId))
                            .toList()
            );
        } catch (DataIntegrityViolationException e) {
            throw new BookingConflictException(
                    "The selected time slot is no longer available. Please try another time.");
        }

        return BookingResponseDto.from(appointment);
    }

    @Transactional
    public void cancel(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        appointment.setStatus("CANCELLED");
        appointmentRepository.save(appointment);

        baySlotRepository.deleteByAppointmentId(appointmentId);
        technicianSlotRepository.deleteByAppointmentId(appointmentId);
    }

    @Transactional(readOnly = true)
    public BookingResponseDto getAppointment(Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        return BookingResponseDto.from(appointment);
    }

    @Transactional(readOnly = true)
    public AvailabilityResponseDto checkAvailability(Long dealershipId, Long serviceTypeId, LocalDate date) {

        ServiceType serviceType = serviceTypeRepository.findById(serviceTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("ServiceType not found"));

        int durationMinutes = serviceType.getDurationMinutes();
        List<AvailableSlotDto> availableSlots = new ArrayList<>();

        LocalTime windowStart = LocalTime.of(8, 0);
        LocalTime dayEnd = LocalTime.of(17, 0);

        while (windowStart.plusMinutes(durationMinutes).compareTo(dayEnd) <= 0) {
            List<LocalTime> slots = slotService.generateSlots(windowStart, durationMinutes);

            List<ServiceBay> bays = availabilityService.findAvailableBays(dealershipId, date, slots);
            List<Technician> techs = availabilityService.findQualifiedAvailableTechnicians(
                    dealershipId, serviceTypeId, date, slots);

            if (!bays.isEmpty() && !techs.isEmpty()) {
                availableSlots.add(new AvailableSlotDto(
                        LocalDateTime.of(date, windowStart),
                        LocalDateTime.of(date, windowStart.plusMinutes(durationMinutes)),
                        bays.stream()
                                .map(b -> new AvailableSlotDto.ResourceDto(b.getId(), b.getName()))
                                .toList(),
                        techs.stream()
                                .map(t -> new AvailableSlotDto.ResourceDto(t.getId(), t.getName()))
                                .toList()
                ));
            }

            windowStart = windowStart.plusMinutes(30);
        }

        return new AvailabilityResponseDto(availableSlots);
    }
}
