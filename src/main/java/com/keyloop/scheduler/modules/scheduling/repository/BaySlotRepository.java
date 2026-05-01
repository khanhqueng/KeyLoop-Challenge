package com.keyloop.scheduler.modules.scheduling.repository;

import com.keyloop.scheduler.modules.scheduling.entity.BaySlot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BaySlotRepository extends JpaRepository<BaySlot, BaySlot.BaySlotId> {

    void deleteByAppointmentId(Long appointmentId);
}
