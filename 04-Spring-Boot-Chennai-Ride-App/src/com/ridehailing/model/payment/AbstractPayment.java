package com.ridehailing.model.payment;

/** Shared "use once" bookkeeping for every payment type. */
public abstract class AbstractPayment implements Payable {
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Not attempted";
    private boolean used;

    protected final void markUsed() {
        if (used) {
            throw new IllegalStateException("A payment object can be used only once");
        }
        used = true;
    }

    protected final PaymentStatus finish(PaymentStatus result, String message) {
        status = result;
        resultMessage = message;
        return result;
    }

    @Override
    public final PaymentStatus status() {
        return status;
    }

    @Override
    public final String resultMessage() {
        return resultMessage;
    }
}
