package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;

public final class CashPayment extends AbstractPayment {
    private final String captainName;

    public CashPayment(String captainName) {
        this.captainName = captainName;
    }

    @Override
    public PaymentStatus pay(Money amount) {
        markUsed();
        return finish(PaymentStatus.SUCCESS, "Cash " + amount + " collected by " + captainName);
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
    }
}
