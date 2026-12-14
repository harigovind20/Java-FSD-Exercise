package com.ridehailing.service;

import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MatchingService {
    /** How a captain answers an offer. The console menu swaps in a manual version. */
    public interface OfferDecider {
        boolean accepts(Captain captain, Ride ride);
    }

    public static final OfferDecider BY_PREFERENCE = (captain, ride) ->
            ride.getRequest().pickup().distanceTo(ride.getRequest().drop()) <= captain.getMaxPreferredTripKm();

    private final CaptainService captains;
    private final FareService fares;
    private final SimulatedClock clock;
    private OfferDecider decider = BY_PREFERENCE;

    public MatchingService(CaptainService captains, FareService fares, SimulatedClock clock) {
        this.captains = captains;
        this.fares = fares;
        this.clock = clock;
    }

    public void setDecider(OfferDecider decider) {
        this.decider = decider;
    }

    /** Returns null for an eligible captain, otherwise a readable reason. */
    public String ineligibilityReason(Captain c, Ride ride, LocalDateTime now) {
        if (c.getStatus() != CaptainStatus.AVAILABLE) {
            return c.getStatus().label();
        }
        if (c.getFreeSince().isAfter(now)) {
            return "not free until " + SimulatedClock.format(c.getFreeSince());
        }
        if (c.getVehicle().getType() != ride.getRequest().vehicleType()) {
            return "drives " + c.getVehicle().getType().displayName();
        }
        if (ride.isExcluded(c)) {
            return "already rejected or cancelled this ride";
        }
        double km = c.getLocation().distanceTo(ride.getRequest().pickup());
        if (km > PlatformRules.MATCH_RADIUS_KM) {
            return String.format(Locale.US, "too far (%.1f km at %s)", km, c.getLocation().getName());
        }
        if (ride.getRequest().paymentMethod() == PaymentMethod.CASH && c.isBlockedForCash()) {
            return "blocked for cash rides (owes " + c.getDuesOwed() + ")";
        }
        return null;
    }

    public void dispatch(Ride ride) throws RideHailingException {
        LocalDateTime now = clock.now();
        Location pickup = ride.getRequest().pickup();

        for (Captain c : captains.all()) {
            String reason = ineligibilityReason(c, ride, now);
            if (reason != null && c.getVehicle().getType() == ride.getRequest().vehicleType()) {
                ride.addOfferLog("skipped " + c.getName() + ": " + reason);
            }
        }
        List<Captain> eligible = captains.all().stream()
                .filter(c -> ineligibilityReason(c, ride, now) == null)
                .sorted(Comparator.<Captain>comparingDouble(c -> c.getLocation().distanceTo(pickup))
                        .thenComparing(Captain::getId))
                .toList();

        for (Captain c : eligible) {
            if (ride.getRejectionCount() >= PlatformRules.MAX_REJECTIONS) {
                break;
            }
            c.recordOffer();
            String offer = String.format(Locale.US, "offered to %s (%.1f km away): ",
                    c.getName(), c.getLocation().distanceTo(pickup));
            if (decider.accepts(c, ride)) {
                long eta = fares.travelMinutes(ride.getRequest().vehicleType(), c.getLocation(), pickup, now);
                c.acceptRide(ride.getId(), now);
                ride.assignCaptain(c, now, now.plusMinutes(eta));
                ride.addOfferLog(offer + "ACCEPTED");
                return;
            }
            ride.excludeAfterRejection(c);
            ride.addOfferLog(offer + "REJECTED");
        }
        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE, CancellationReason.Party.SYSTEM, Money.ZERO, now);
        throw new NoCaptainAvailableException("No " + ride.getRequest().vehicleType().displayName()
                + " captain available for " + ride.getId());
    }
}
