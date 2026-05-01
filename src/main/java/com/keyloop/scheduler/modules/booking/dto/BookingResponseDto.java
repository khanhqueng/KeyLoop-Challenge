package com.keyloop.scheduler.modules.booking.dto;

import com.keyloop.scheduler.modules.appointment.entity.Appointment;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponseDto {

    private Long appointmentId;
    private Long customerId;
    private Long vehicleId;
    private Long dealershipId;
    private Long serviceTypeId;
    private Long bayId;
    private Long technicianId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;

    public static BookingResponseDto from(Appointment appointment) {
        return new BookingResponseDto(
                appointment.getId(),
                appointment.getCustomer().getId(),
                appointment.getVehicle().getId(),
                appointment.getDealership().getId(),
                appointment.getServiceType().getId(),
                appointment.getBay().getId(),
                appointment.getTechnician().getId(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getStatus()
        );
    }
}
