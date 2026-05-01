package com.keyloop.scheduler.modules.booking.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AvailableSlotDto {
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private List<ResourceDto> availableBays;
    private List<ResourceDto> availableTechnicians;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResourceDto {
        private Long id;
        private String name;
    }
}
