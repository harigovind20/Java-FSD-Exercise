package com.ridehailing.model.payment;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

public final class WalletPayment extends AbstractPayment {
    private final Customer customer;

    public WalletPayment(Customer customer) {
        this.customer = customer;
    }

    /** Narrows RideHailingException to the one failure a wallet can have. */
    @Override
    public PaymentStatus pay(Money amount) throws InsufficientWalletBalanceException {
        markUsed();
        try {
            customer.debitWallet(amount);
        } catch (InsufficientWalletBalanceException e) {
            finish(PaymentStatus.FAILED, e.getMessage());
            throw e;
        }
        return finish(PaymentStatus.SUCCESS,
                "Wallet paid " + amount + ", balance " + customer.getWalletBalance());
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.WALLET;
    }
}
