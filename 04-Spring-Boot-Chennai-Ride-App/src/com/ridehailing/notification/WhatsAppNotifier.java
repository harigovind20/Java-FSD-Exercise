package com.ridehailing.notification;

import com.ridehailing.model.user.User;

public final class WhatsAppNotifier implements Notifier {
    private final NotificationLog log;

    public WhatsAppNotifier(NotificationLog log) {
        this.log = log;
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        log.add(recipient, "WHATSAPP", event, message);
    }
}
