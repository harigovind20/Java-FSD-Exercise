package com.ridehailing.notification;

import com.ridehailing.model.user.User;

public final class PushNotifier implements Notifier {
    private final NotificationLog log;

    public PushNotifier(NotificationLog log) {
        this.log = log;
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        log.add(recipient, "PUSH", event, message);
    }
}
