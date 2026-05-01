package com.keyloop.scheduler.modules.scheduling.repository;

import com.keyloop.scheduler.modules.scheduling.entity.TechnicianSlot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianSlotRepository extends JpaRepository<TechnicianSlot, TechnicianSlot.TechnicianSlotId> {

    void deleteByAppointmentId(Long appointmentId);
}
