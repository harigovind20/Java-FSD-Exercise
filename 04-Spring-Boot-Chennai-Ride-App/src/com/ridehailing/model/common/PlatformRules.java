package com.ridehailing.model.common;

/** Platform-wide constants, kept in one place. */
public final class PlatformRules {
    public static final int GST_PERCENT = 5;
    public static final int COMMISSION_PERCENT = 20;
    public static final int NIGHT_CHARGE_PERCENT = 20;
    public static final int FREE_WAITING_MINUTES = 3;
    public static final Money WAITING_PER_MINUTE = Money.of(1);
    public static final int FREE_CANCEL_MINUTES = 2;
    public static final int NO_SHOW_WAIT_MINUTES = 5;
    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;
    public static final double MIN_TRIP_KM = 0.5;
    public static final double MAX_TRIP_KM = 60.0;
    public static final double MAX_PICKUP_FROM_CUSTOMER_KM = 1.0;
    public static final double ARRIVAL_RADIUS_METERS = 100;
    public static final int MAX_OTP_ATTEMPTS = 3;
    public static final Money CASH_DUES_LIMIT = Money.of(500);
    public static final Money MAX_WALLET_TOP_UP = Money.of(10_000);
    public static final String COUPON_CODE = "FIRSTRIDE";
    public static final Money COUPON_VALUE = Money.of(50);
    public static final Money COUPON_MIN_TRIP_FARE = Money.of(100);

    private PlatformRules() {
    }
}
