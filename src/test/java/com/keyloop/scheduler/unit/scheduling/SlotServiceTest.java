package com.keyloop.scheduler.unit.scheduling;

import com.keyloop.scheduler.modules.scheduling.service.SlotService;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SlotServiceTest {

    private final SlotService slotService = new SlotService();

    @Test
    void generateSlots_60minutes_returnsTwoSlots() {
        List<LocalTime> slots = slotService.generateSlots(LocalTime.of(14, 0), 60);
        assertThat(slots).containsExactly(LocalTime.of(14, 0), LocalTime.of(14, 30));
    }

    @Test
    void generateSlots_90minutes_returnsThreeSlots() {
        List<LocalTime> slots = slotService.generateSlots(LocalTime.of(14, 0), 90);
        assertThat(slots).containsExactly(
                LocalTime.of(14, 0), LocalTime.of(14, 30), LocalTime.of(15, 0));
    }

    @Test
    void generateSlots_30minutes_returnsOneSlot() {
        List<LocalTime> slots = slotService.generateSlots(LocalTime.of(14, 0), 30);
        assertThat(slots).containsExactly(LocalTime.of(14, 0));
    }

    @Test
    void generateSlots_180minutes_returnsSixSlots() {
        List<LocalTime> slots = slotService.generateSlots(LocalTime.of(9, 0), 180);
        assertThat(slots).containsExactly(
                LocalTime.of(9, 0), LocalTime.of(9, 30),
                LocalTime.of(10, 0), LocalTime.of(10, 30),
                LocalTime.of(11, 0), LocalTime.of(11, 30));
    }
}
