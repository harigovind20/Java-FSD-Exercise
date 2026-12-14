package com.ridehailing.model.payment;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Simulated UPI bank outages, keyed by the handle after '@'. */
public final class BankNetwork {
    private record Outage(String handle, LocalDateTime from, LocalDateTime to) {
    }

    private final List<Outage> outages = new ArrayList<>();

    public void addOutage(String handle, LocalDateTime from, LocalDateTime to) {
        outages.add(new Outage(handle, from, to));
    }

    public boolean isDown(String upiId, LocalDateTime at) {
        String handle = upiId.substring(upiId.indexOf('@') + 1);
        return outages.stream().anyMatch(o -> o.handle().equals(handle)
                && !at.isBefore(o.from()) && at.isBefore(o.to()));
    }
}
