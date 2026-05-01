package com.keyloop.scheduler.modules.booking.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BookingRequestDto {

    @NotNull
    private Long customerId;

    @NotNull
    private Long vehicleId;

    @NotNull
    private Long dealershipId;

    @NotNull
    private Long serviceTypeId;

    @NotNull
    private Long bayId;

    @NotNull
    private Long technicianId;

    @NotNull
    private LocalDateTime desiredStartTime;
}
