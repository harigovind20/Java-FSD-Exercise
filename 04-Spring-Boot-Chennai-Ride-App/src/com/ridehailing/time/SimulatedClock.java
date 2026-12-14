package com.ridehailing.time;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Time only moves when the simulation says so, so every run is identical. */
public final class SimulatedClock {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private LocalDateTime now;

    public SimulatedClock(LocalDateTime start) {
        this.now = start;
    }

    public LocalDateTime now() {
        return now;
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Time cannot go backwards");
        }
        now = now.plusMinutes(minutes);
    }

    public void advanceTo(LocalDateTime target) {
        if (target.isAfter(now)) {
            now = target;
        }
    }

    /** Moves forward to this time today; does nothing if it has already passed. */
    public void advanceTo(LocalTime time) {
        advanceTo(now.toLocalDate().atTime(time));
    }

    public static String format(LocalDateTime at) {
        return at.format(FORMAT);
    }
}
