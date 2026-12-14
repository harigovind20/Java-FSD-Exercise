package com.ridehailing.model.ride;

public enum CancellationReason {
    CUSTOMER_CHANGED_PLANS("Customer changed plans", Party.CUSTOMER),
    CUSTOMER_NO_SHOW("Customer did not show up", Party.CAPTAIN),
    OTP_FAILED("Wrong OTP three times", Party.SYSTEM),
    NO_CAPTAIN_AVAILABLE("No captain available", Party.SYSTEM);

    public enum Party {
        CUSTOMER, CAPTAIN, SYSTEM
    }

    private final String label;
    private final Party allowedParty;

    CancellationReason(String label, Party allowedParty) {
        this.label = label;
        this.allowedParty = allowedParty;
    }

    public String label() {
        return label;
    }

    public boolean isAllowedFor(Party party) {
        return allowedParty == party;
    }
}
