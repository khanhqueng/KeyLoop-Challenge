package com.keyloop.scheduler.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.keyloop.scheduler.modules.booking.dto.BookingRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BookingIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("scheduler")
            .withUsername("root")
            .withPassword("secret");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.data.redis.host", () -> "localhost");
        registry.add("spring.data.redis.port", () -> "6379");
        registry.add("spring.autoconfigure.exclude",
                () -> "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void bookAppointment_success_returns201() throws Exception {
        // bayId=1, technicianId=1 (Alice - has General Service skill for Oil Change)
        BookingRequestDto request = new BookingRequestDto(
                1L, 1L, 1L, 1L, 1L, 1L,
                LocalDateTime.of(2025, 6, 15, 14, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.appointmentId").exists())
                .andExpect(jsonPath("$.bayId").value(1))
                .andExpect(jsonPath("$.technicianId").value(1))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void bookSameBayAndTime_returns409() throws Exception {
        // First booking: bay 2, tech 1, 10:00
        BookingRequestDto request1 = new BookingRequestDto(
                1L, 1L, 1L, 1L, 2L, 1L,
                LocalDateTime.of(2025, 7, 15, 10, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request1)))
                .andExpect(status().isCreated());

        // Second booking: same bay 2, different tech, overlapping time
        BookingRequestDto request2 = new BookingRequestDto(
                1L, 1L, 1L, 1L, 2L, 2L,
                LocalDateTime.of(2025, 7, 15, 10, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isConflict());
    }

    @Test
    void bookSameTechAndTime_returns409() throws Exception {
        // First booking: bay 1, tech 3, 11:00
        BookingRequestDto request1 = new BookingRequestDto(
                1L, 1L, 1L, 1L, 1L, 3L,
                LocalDateTime.of(2025, 7, 16, 11, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request1)))
                .andExpect(status().isCreated());

        // Second booking: different bay 3, same tech 3, overlapping time
        BookingRequestDto request2 = new BookingRequestDto(
                1L, 1L, 1L, 1L, 3L, 3L,
                LocalDateTime.of(2025, 7, 16, 11, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request2)))
                .andExpect(status().isConflict());
    }

    @Test
    void bookWithInvalidCustomer_returns404() throws Exception {
        BookingRequestDto request = new BookingRequestDto(
                999L, 1L, 1L, 1L, 1L, 1L,
                LocalDateTime.of(2025, 6, 15, 14, 0));

        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelAppointment_thenRebookSameSlot_succeeds() throws Exception {
        // Book bay 1, tech 2, 14:00
        BookingRequestDto request = new BookingRequestDto(
                1L, 1L, 1L, 1L, 1L, 2L,
                LocalDateTime.of(2025, 9, 1, 14, 0));

        String response = mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long appointmentId = objectMapper.readTree(response).get("appointmentId").asLong();

        // Cancel
        mockMvc.perform(delete("/api/v1/appointments/" + appointmentId))
                .andExpect(status().isNoContent());

        // Rebook exact same bay + tech + time — should succeed
        mockMvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }
}
