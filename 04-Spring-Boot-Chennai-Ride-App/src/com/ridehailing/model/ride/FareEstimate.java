package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;

/** pickupEtaMinutes is -1 when no captain is free nearby. */
public record FareEstimate(VehicleType vehicleType, double distanceKm, long tripMinutes,
                           BigDecimal surge, Money total, long pickupEtaMinutes) {
    @Override
    public String toString() {
        String eta = pickupEtaMinutes < 0 ? "no captain nearby" : "captain in " + pickupEtaMinutes + " min";
        return String.format("%-12s %5.2f km %3d min  surge %sx  %10s  (%s)",
                vehicleType.displayName(), distanceKm, tripMinutes, surge, total, eta);
    }
}
