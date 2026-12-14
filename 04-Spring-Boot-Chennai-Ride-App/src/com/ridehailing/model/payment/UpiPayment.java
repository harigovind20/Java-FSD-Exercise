package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;

import java.time.LocalDateTime;
import java.util.Random;

public final class UpiPayment extends AbstractPayment {
    private final String upiId;
    private final BankNetwork banks;
    private final LocalDateTime at;
    private final Random random;

    public UpiPayment(String upiId, BankNetwork banks, LocalDateTime at, Random random) {
        this.upiId = upiId;
        this.banks = banks;
        this.at = at;
        this.random = random;
    }

    /** No throws clause: an override may declare fewer checked exceptions. */
    @Override
    public PaymentStatus pay(Money amount) {
        markUsed();
        if (banks.isDown(upiId, at)) {
            return finish(PaymentStatus.FAILED, "UPI failed: bank for " + upiId + " is down");
        }
        long reference = 100_000_000_000L + (long) (random.nextDouble() * 900_000_000_000L);
        return finish(PaymentStatus.SUCCESS, "UPI paid " + amount + " from " + upiId + ", ref " + reference);
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }
}
