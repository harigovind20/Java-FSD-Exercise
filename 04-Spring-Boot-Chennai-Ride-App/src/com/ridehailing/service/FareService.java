package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class FareService {
    private static final BigDecimal MAX_SURGE = new BigDecimal("2.0");

    /** One reference vehicle per type, so rates live only in the vehicle classes. */
    private final Map<VehicleType, Vehicle> rateCards = new EnumMap<>(VehicleType.class);

    public FareService() {
        for (Vehicle v : List.of(new Bike("TN-00-AA-0001", "Rate card"), new Auto("TN-00-AA-0002", "Rate card"),
                new CabEconomy("TN-00-AA-0003", "Rate card"), new CabPremium("TN-00-AA-0004", "Rate card"))) {
            rateCards.put(v.getType(), v);
        }
    }

    public Vehicle rateCard(VehicleType type) {
        return rateCards.get(type);
    }

    public static BigDecimal computeSurge(boolean peak, boolean hotspot, int openRequests, int freeCaptains) {
        BigDecimal surge = BigDecimal.ONE;
        if (peak) {
            surge = surge.add(new BigDecimal("0.1"));
            if (hotspot) {
                surge = surge.add(new BigDecimal("0.3"));
            }
        }
        int demand = openRequests + 1;
        if (freeCaptains == 0) {
            surge = surge.add(new BigDecimal("0.5"));
        } else if (demand > freeCaptains) {
            surge = surge.add(new BigDecimal("0.25")
                    .multiply(BigDecimal.valueOf(demand - freeCaptains))
                    .divide(BigDecimal.valueOf(freeCaptains), MathContext.DECIMAL64));
        }
        return surge.setScale(1, RoundingMode.HALF_UP).min(MAX_SURGE);
    }

    public long travelMinutes(VehicleType type, Location from, Location to, LocalDateTime at) {
        boolean congested = ServiceArea.isCongested(from) || ServiceArea.isCongested(to);
        return rateCard(type).travelMinutes(from.distanceTo(to), ServiceArea.isPeakHour(at), congested);
    }

    public FareEstimate estimate(VehicleType type, Location pickup, Location drop, LocalDateTime at,
                                 BigDecimal surge, long pickupEtaMinutes) {
        double km = Math.round(pickup.distanceTo(drop) * 100) / 100.0;
        long minutes = travelMinutes(type, pickup, drop, at);
        FareReceipt preview = buildReceipt(rateCard(type), km, minutes, 0, surge, at, false, List.of());
        return new FareEstimate(type, km, minutes, surge, preview.getTotal(), pickupEtaMinutes);
    }

    public FareReceipt buildReceipt(Vehicle vehicle, double km, long minutes, long waitingMinutes,
                                    BigDecimal surge, LocalDateTime tripStart, boolean couponRequested,
                                    List<OutstandingFee> previousFees) {
        Money base = vehicle.calculateBaseFare(km, minutes);
        Money waiting = PlatformRules.WAITING_PER_MINUTE
                .times(Math.max(0, waitingMinutes - PlatformRules.FREE_WAITING_MINUTES));
        Money surgeCharge = base.times(surge.subtract(BigDecimal.ONE));
        Money night = ServiceArea.isNight(tripStart)
                ? base.plus(surgeCharge).percent(PlatformRules.NIGHT_CHARGE_PERCENT)
                : Money.ZERO;
        Money tripFare = base.plus(waiting).plus(surgeCharge).plus(night);

        Money discount = Money.ZERO;
        if (couponRequested && !tripFare.isLessThan(PlatformRules.COUPON_MIN_TRIP_FARE)) {
            // never discount below the vehicle's minimum fare
            discount = PlatformRules.COUPON_VALUE.min(tripFare.minus(vehicle.minimumFare()));
        }
        return new FareReceipt(km, minutes, surge, base, waiting, surgeCharge, night, discount, previousFees);
    }
}
