package com.keyloop.scheduler.modules.scheduling.service;

import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SlotService {

    private static final int SLOT_MINUTES = 30;

    public List<LocalTime> generateSlots(LocalTime startTime, int durationMinutes) {
        if (durationMinutes % SLOT_MINUTES != 0) {
            durationMinutes = (int) Math.ceil((double) durationMinutes / SLOT_MINUTES) * SLOT_MINUTES;
        }
        List<LocalTime> slots = new ArrayList<>();
        LocalTime current = startTime;
        int slotsNeeded = durationMinutes / SLOT_MINUTES;
        for (int i = 0; i < slotsNeeded; i++) {
            slots.add(current);
            current = current.plusMinutes(SLOT_MINUTES);
        }
        return slots;
    }
}
