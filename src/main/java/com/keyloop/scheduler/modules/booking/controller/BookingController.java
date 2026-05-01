package com.keyloop.scheduler.modules.booking.controller;

import com.keyloop.scheduler.modules.booking.dto.AvailabilityResponseDto;
import com.keyloop.scheduler.modules.booking.dto.BookingRequestDto;
import com.keyloop.scheduler.modules.booking.dto.BookingResponseDto;
import com.keyloop.scheduler.modules.booking.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    public ResponseEntity<BookingResponseDto> book(@Valid @RequestBody BookingRequestDto request) {
        BookingResponseDto response = bookingService.book(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookingResponseDto> getAppointment(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getAppointment(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable Long id) {
        bookingService.cancel(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/availability")
    public ResponseEntity<AvailabilityResponseDto> checkAvailability(
            @RequestParam Long dealershipId,
            @RequestParam Long serviceTypeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(bookingService.checkAvailability(dealershipId, serviceTypeId, date));
    }
}
