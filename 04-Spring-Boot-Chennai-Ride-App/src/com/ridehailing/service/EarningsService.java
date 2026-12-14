package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

public class EarningsService {
    /** One captain's figures for one day. */
    public static class DayEarnings {
        private int rides;
        private Money earnings = Money.ZERO;
        private Money cashCollected = Money.ZERO;

        public int getRides() {
            return rides;
        }

        public Money getEarnings() {
            return earnings;
        }

        public Money getCashCollected() {
            return cashCollected;
        }
    }

    private final Map<LocalDate, Map<Captain, DayEarnings>> days = new TreeMap<>();
    private Money paidByCustomers = Money.ZERO;
    private Money cashCollected = Money.ZERO;
    private Money digitalCollected = Money.ZERO;
    private Money commission = Money.ZERO;
    private Money gst = Money.ZERO;

    private DayEarnings day(LocalDate date, Captain captain) {
        return days.computeIfAbsent(date, d -> new LinkedHashMap<>())
                .computeIfAbsent(captain, c -> new DayEarnings());
    }

    /** Credits the captain their share of an amount and returns that share. */
    private Money split(LocalDate date, Captain captain, Money amount) {
        Money cut = amount.percent(PlatformRules.COMMISSION_PERCENT);
        Money share = amount.minus(cut);
        commission = commission.plus(cut);
        DayEarnings record = day(date, captain);
        record.earnings = record.earnings.plus(share);
        return share;
    }

    public void record(Ride ride, PaymentMethod method) {
        FareReceipt receipt = ride.getReceipt();
        LocalDate date = ride.getCompletedAt().toLocalDate();
        Captain driver = ride.getCaptain();
        Money total = receipt.getTotal();

        Money driversOwn = split(date, driver, receipt.getRideAmount());
        day(date, driver).rides++;
        for (OutstandingFee fee : receipt.getPreviousFees()) {
            Money share = split(date, fee.captain(), fee.amount());
            if (fee.captain().equals(driver)) {
                driversOwn = driversOwn.plus(share);
            }
        }
        gst = gst.plus(receipt.getGst());
        paidByCustomers = paidByCustomers.plus(total);

        if (method.isDigital()) {
            digitalCollected = digitalCollected.plus(total);
        } else {
            cashCollected = cashCollected.plus(total);
            day(date, driver).cashCollected = day(date, driver).cashCollected.plus(total);
            driver.addDues(total.minus(driversOwn));
        }
    }

    public Money captainEarningsTotal() {
        return days.values().stream().flatMap(m -> m.values().stream())
                .map(DayEarnings::getEarnings).reduce(Money.ZERO, Money::plus);
    }

    public boolean isBalanced() {
        return paidByCustomers.equals(captainEarningsTotal().plus(commission).plus(gst))
                && paidByCustomers.equals(cashCollected.plus(digitalCollected));
    }

    public Map<LocalDate, Map<Captain, DayEarnings>> getDays() {
        return Collections.unmodifiableMap(days);
    }

    public Money getPaidByCustomers() {
        return paidByCustomers;
    }

    public Money getCashCollected() {
        return cashCollected;
    }

    public Money getDigitalCollected() {
        return digitalCollected;
    }

    public Money getCommission() {
        return commission;
    }

    public Money getGst() {
        return gst;
    }
}
