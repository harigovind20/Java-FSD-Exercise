package com.ridehailing.service;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.payment.BankNetwork;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Customer;
import com.ridehailing.time.SimulatedClock;

import java.util.Random;

public class PaymentService {
    private final BankNetwork banks;
    private final EarningsService earnings;
    private final SimulatedClock clock;
    private final Random random;

    public PaymentService(BankNetwork banks, EarningsService earnings, SimulatedClock clock, Random random) {
        this.banks = banks;
        this.earnings = earnings;
        this.clock = clock;
        this.random = random;
    }

    private Payable create(Ride ride, PaymentMethod method) {
        Customer customer = ride.getRequest().customer();
        return switch (method) {
            case UPI -> new UpiPayment(customer.getUpiId(), banks, clock.now(), random);
            case CASH -> new CashPayment(ride.getCaptain().getName());
            case WALLET -> new WalletPayment(customer);
        };
    }

    public Payable pay(Ride ride, PaymentMethod method) throws RideHailingException {
        ride.requirePayable();
        Payable payable = create(ride, method);
        FareReceipt receipt = ride.getReceipt();
        PaymentStatus result;
        try {
            result = payable.pay(receipt.getTotal());
        } catch (RideHailingException e) {
            ride.markPaymentPending(clock.now(), e.getMessage());
            throw e;
        }
        if (result != PaymentStatus.SUCCESS) {
            ride.markPaymentPending(clock.now(), payable.resultMessage());
            return payable;
        }
        ride.complete(method, clock.now());
        Customer customer = ride.getRequest().customer();
        customer.clearFees(receipt.getPreviousFees());
        if (!receipt.getCouponDiscount().isZero()) {
            customer.markCouponUsed(ride.getRequest().coupon());
        }
        earnings.record(ride, method);
        return payable;
    }
}
