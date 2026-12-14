package com.ridehailing.model.ride;

import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;

public record TimelineEntry(LocalDateTime time, RideStatus status, String note) {
    @Override
    public String toString() {
        return String.format("%s  %-17s %s", SimulatedClock.format(time), status.label(), note);
    }
}
