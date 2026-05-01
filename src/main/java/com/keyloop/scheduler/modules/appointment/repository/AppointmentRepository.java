package com.keyloop.scheduler.modules.appointment.repository;

import com.keyloop.scheduler.modules.appointment.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
}
