package com.keyloop.scheduler.unit.booking;

import com.keyloop.scheduler.modules.appointment.entity.Appointment;
import com.keyloop.scheduler.modules.appointment.repository.AppointmentRepository;
import com.keyloop.scheduler.modules.booking.dto.BookingRequestDto;
import com.keyloop.scheduler.modules.booking.dto.BookingResponseDto;
import com.keyloop.scheduler.modules.booking.service.BookingService;
import com.keyloop.scheduler.modules.customer.entity.Customer;
import com.keyloop.scheduler.modules.customer.entity.Vehicle;
import com.keyloop.scheduler.modules.customer.repository.CustomerRepository;
import com.keyloop.scheduler.modules.customer.repository.VehicleRepository;
import com.keyloop.scheduler.modules.dealership.entity.Dealership;
import com.keyloop.scheduler.modules.dealership.entity.ServiceBay;
import com.keyloop.scheduler.modules.dealership.entity.ServiceType;
import com.keyloop.scheduler.modules.dealership.entity.Technician;
import com.keyloop.scheduler.modules.dealership.repository.DealershipRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceBayRepository;
import com.keyloop.scheduler.modules.dealership.repository.ServiceTypeRepository;
import com.keyloop.scheduler.modules.dealership.repository.TechnicianRepository;
import com.keyloop.scheduler.modules.scheduling.repository.BaySlotRepository;
import com.keyloop.scheduler.modules.scheduling.repository.TechnicianSlotRepository;
import com.keyloop.scheduler.modules.scheduling.service.AvailabilityService;
import com.keyloop.scheduler.modules.scheduling.service.SlotService;
import com.keyloop.scheduler.shared.exception.BookingConflictException;
import com.keyloop.scheduler.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock private CustomerRepository customerRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private DealershipRepository dealershipRepository;
    @Mock private ServiceTypeRepository serviceTypeRepository;
    @Mock private ServiceBayRepository serviceBayRepository;
    @Mock private TechnicianRepository technicianRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private BaySlotRepository baySlotRepository;
    @Mock private TechnicianSlotRepository technicianSlotRepository;
    @Mock private SlotService slotService;
    @Mock private AvailabilityService availabilityService;

    @InjectMocks
    private BookingService bookingService;

    private BookingRequestDto createRequest() {
        return new BookingRequestDto(1L, 1L, 1L, 1L, 2L, 3L,
                LocalDateTime.of(2025, 6, 15, 14, 0));
    }

    private Dealership dealership;
    private ServiceBay bay;
    private Technician tech;

    private void setupCommonMocks() {
        Customer customer = new Customer();
        customer.setId(1L);
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        ServiceType serviceType = new ServiceType();
        serviceType.setId(1L);
        serviceType.setDurationMinutes(60);

        dealership = new Dealership();
        dealership.setId(1L);
        bay = new ServiceBay();
        bay.setId(2L);
        bay.setDealership(dealership);
        tech = new Technician();
        tech.setId(3L);
        tech.setDealership(dealership);

        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(serviceTypeRepository.findById(1L)).thenReturn(Optional.of(serviceType));
        when(serviceBayRepository.findById(2L)).thenReturn(Optional.of(bay));
        when(technicianRepository.findById(3L)).thenReturn(Optional.of(tech));
        when(slotService.generateSlots(any(LocalTime.class), eq(60)))
                .thenReturn(List.of(LocalTime.of(14, 0), LocalTime.of(14, 30)));
    }

    @Test
    void book_invalidBay_throwsResourceNotFoundException() {
        Customer customer = new Customer();
        customer.setId(1L);
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        ServiceType serviceType = new ServiceType();
        serviceType.setId(1L);
        serviceType.setDurationMinutes(60);

        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(serviceTypeRepository.findById(1L)).thenReturn(Optional.of(serviceType));
        when(serviceBayRepository.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.book(createRequest()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("bay");
    }

    @Test
    void book_success_returnsBookingResponse() {
        setupCommonMocks();

        when(dealershipRepository.getReferenceById(1L)).thenReturn(dealership);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> {
            Appointment apt = invocation.getArgument(0);
            apt.setId(42L);
            return apt;
        });
        when(baySlotRepository.saveAll(anyList())).thenReturn(List.of());
        when(technicianSlotRepository.saveAll(anyList())).thenReturn(List.of());

        BookingResponseDto response = bookingService.book(createRequest());

        assertThat(response.getAppointmentId()).isEqualTo(42L);
        assertThat(response.getBayId()).isEqualTo(2L);
        assertThat(response.getTechnicianId()).isEqualTo(3L);
        assertThat(response.getStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    void book_dataIntegrityViolation_throwsBookingConflictException() {
        setupCommonMocks();

        when(dealershipRepository.getReferenceById(1L)).thenReturn(dealership);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> {
            Appointment apt = invocation.getArgument(0);
            apt.setId(42L);
            return apt;
        });
        when(baySlotRepository.saveAll(anyList())).thenThrow(new DataIntegrityViolationException("Duplicate"));

        assertThatThrownBy(() -> bookingService.book(createRequest()))
                .isInstanceOf(BookingConflictException.class);
    }
}
