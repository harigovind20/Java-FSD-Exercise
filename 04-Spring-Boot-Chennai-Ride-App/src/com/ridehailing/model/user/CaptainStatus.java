package com.ridehailing.model.user;

public enum CaptainStatus {
    KYC_PENDING("KYC pending"),
    OFFLINE("offline"),
    AVAILABLE("available"),
    ON_RIDE("on a ride");

    private final String label;

    CaptainStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean canReceiveOffers() {
        return this == AVAILABLE;
    }
}
