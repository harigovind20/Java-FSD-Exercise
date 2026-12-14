package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.ArrayList;
import java.util.List;

public final class NotificationLog {
    private record Entry(User recipient, String text) {
    }

    private final List<Entry> entries = new ArrayList<>();

    public void add(User recipient, String channel, RideEvent event, String message) {
        entries.add(new Entry(recipient, String.format("[%s] %s: %s", channel, event, message)));
    }

    public List<String> forUser(User user) {
        return entries.stream().filter(e -> e.recipient().equals(user)).map(Entry::text).toList();
    }

    public int size() {
        return entries.size();
    }
}
