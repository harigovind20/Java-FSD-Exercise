package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Customer extends User {
    private static int counter = 1000;

    private final String upiId;
    private Money walletBalance = Money.ZERO;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location location, String upiId) {
        super("CUS-" + (++counter), name, phone, location);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("UPI id must contain @: " + upiId);
        }
        this.upiId = upiId;
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    /** The customer moved on their own (or was dropped off). */
    public void travelTo(Location location) {
        moveTo(location);
    }

    public void topUpWallet(Money amount) {
        if (amount.isZero() || amount.isGreaterThan(PlatformRules.MAX_WALLET_TOP_UP)) {
            throw new IllegalArgumentException("Top-up must be above zero and at most "
                    + PlatformRules.MAX_WALLET_TOP_UP);
        }
        walletBalance = walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        if (walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(walletBalance, amount);
        }
        walletBalance = walletBalance.minus(amount);
    }

    public void addRide(Ride ride) {
        rideHistory.add(ride);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        outstandingFees.add(fee);
    }

    public void clearFees(List<OutstandingFee> paid) {
        paid.forEach(outstandingFees::remove);
    }

    public void markCouponUsed(String code) {
        usedCoupons.add(code);
    }

    public boolean hasUsedCoupon(String code) {
        return usedCoupons.contains(code);
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }
}
