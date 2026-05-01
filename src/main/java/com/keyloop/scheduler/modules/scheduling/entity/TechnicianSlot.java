package com.keyloop.scheduler.modules.scheduling.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

@Entity
@Table(name = "technician_slots")
@IdClass(TechnicianSlot.TechnicianSlotId.class)
@Getter
@Setter
@NoArgsConstructor
public class TechnicianSlot implements Persistable<TechnicianSlot.TechnicianSlotId> {

    @Id
    @Column(name = "technician_id")
    private Long technicianId;

    @Id
    @Column(name = "slot_date")
    private LocalDate slotDate;

    @Id
    @Column(name = "slot_time")
    private LocalTime slotTime;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    public TechnicianSlot(Long technicianId, LocalDate slotDate, LocalTime slotTime, Long appointmentId) {
        this.technicianId = technicianId;
        this.slotDate = slotDate;
        this.slotTime = slotTime;
        this.appointmentId = appointmentId;
    }

    @Override
    public TechnicianSlotId getId() {
        TechnicianSlotId id = new TechnicianSlotId();
        id.setTechnicianId(technicianId);
        id.setSlotDate(slotDate);
        id.setSlotTime(slotTime);
        return id;
    }

    @Override
    public boolean isNew() {
        return true; // Always INSERT, never merge — lets the PK constraint catch duplicates
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class TechnicianSlotId implements Serializable {
        private Long technicianId;
        private LocalDate slotDate;
        private LocalTime slotTime;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TechnicianSlotId that = (TechnicianSlotId) o;
            return Objects.equals(technicianId, that.technicianId)
                    && Objects.equals(slotDate, that.slotDate)
                    && Objects.equals(slotTime, that.slotTime);
        }

        @Override
        public int hashCode() {
            return Objects.hash(technicianId, slotDate, slotTime);
        }
    }
}
