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
@Table(name = "bay_slots")
@IdClass(BaySlot.BaySlotId.class)
@Getter
@Setter
@NoArgsConstructor
public class BaySlot implements Persistable<BaySlot.BaySlotId> {

    @Id
    @Column(name = "bay_id")
    private Long bayId;

    @Id
    @Column(name = "slot_date")
    private LocalDate slotDate;

    @Id
    @Column(name = "slot_time")
    private LocalTime slotTime;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    public BaySlot(Long bayId, LocalDate slotDate, LocalTime slotTime, Long appointmentId) {
        this.bayId = bayId;
        this.slotDate = slotDate;
        this.slotTime = slotTime;
        this.appointmentId = appointmentId;
    }

    @Override
    public BaySlotId getId() {
        BaySlotId id = new BaySlotId();
        id.setBayId(bayId);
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
    public static class BaySlotId implements Serializable {
        private Long bayId;
        private LocalDate slotDate;
        private LocalTime slotTime;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            BaySlotId that = (BaySlotId) o;
            return Objects.equals(bayId, that.bayId)
                    && Objects.equals(slotDate, that.slotDate)
                    && Objects.equals(slotTime, that.slotTime);
        }

        @Override
        public int hashCode() {
            return Objects.hash(bayId, slotDate, slotTime);
        }
    }
}
