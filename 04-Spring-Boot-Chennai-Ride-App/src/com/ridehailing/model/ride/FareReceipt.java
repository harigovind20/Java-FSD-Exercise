package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;

import java.math.BigDecimal;
import java.util.List;

/** Immutable. Derived amounts are computed here, so the numbers can never disagree. */
public final class FareReceipt {
    private final double distanceKm;
    private final long minutes;
    private final BigDecimal surgeMultiplier;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money couponDiscount;
    private final List<OutstandingFee> previousFees;
    private final Money tripFare;
    private final Money rideAmount;
    private final Money feesTotal;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(double distanceKm, long minutes, BigDecimal surgeMultiplier, Money fareBeforeSurge,
                       Money waitingCharge, Money surgeCharge, Money nightCharge, Money couponDiscount,
                       List<OutstandingFee> previousFees) {
        this.distanceKm = distanceKm;
        this.minutes = minutes;
        this.surgeMultiplier = surgeMultiplier;
        this.fareBeforeSurge = fareBeforeSurge;
        this.waitingCharge = waitingCharge;
        this.surgeCharge = surgeCharge;
        this.nightCharge = nightCharge;
        this.couponDiscount = couponDiscount;
        this.previousFees = List.copyOf(previousFees);
        this.tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);
        this.rideAmount = tripFare.minus(couponDiscount);
        this.feesTotal = this.previousFees.stream().map(OutstandingFee::amount).reduce(Money.ZERO, Money::plus);
        this.subtotal = rideAmount.plus(feesTotal);
        this.gst = subtotal.percent(PlatformRules.GST_PERCENT);
        this.total = subtotal.plus(gst);
    }

    public Money getFareBeforeSurge() {
        return fareBeforeSurge;
    }

    public Money getTripFare() {
        return tripFare;
    }

    public Money getCouponDiscount() {
        return couponDiscount;
    }

    /** Trip fare after the coupon: the base for commission. */
    public Money getRideAmount() {
        return rideAmount;
    }

    public List<OutstandingFee> getPreviousFees() {
        return previousFees;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    @Override
    public String toString() {
        StringBuilder s = new StringBuilder();
        s.append(String.format("    Distance %.2f km, time %d min, surge %sx%n", distanceKm, minutes, surgeMultiplier));
        line(s, "Fare before surge", fareBeforeSurge);
        line(s, "Waiting charge", waitingCharge);
        line(s, "Surge charge", surgeCharge);
        line(s, "Night charge", nightCharge);
        line(s, "Trip fare", tripFare);
        if (!couponDiscount.isZero()) {
            s.append(String.format("    %-32s -%11s%n", "Coupon " + PlatformRules.COUPON_CODE, couponDiscount));
        }
        for (OutstandingFee fee : previousFees) {
            line(s, "Previous fee (" + fee.rideId() + ")", fee.amount());
        }
        line(s, "Subtotal", subtotal);
        line(s, "GST " + PlatformRules.GST_PERCENT + "%", gst);
        line(s, "TOTAL", total);
        return s.toString().stripTrailing();
    }

    private static void line(StringBuilder s, String label, Money amount) {
        s.append(String.format("    %-32s %12s%n", label, amount));
    }
}
