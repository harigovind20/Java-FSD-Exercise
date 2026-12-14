package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.Objects;

public class Captain extends User {
    public static final double DEFAULT_MAX_TRIP_KM = 60;
    private static int counter = 2000;

    private final Vehicle vehicle;
    private final double maxPreferredTripKm;
    private CaptainStatus status = CaptainStatus.KYC_PENDING;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private String currentRideId;
    private int offersReceived;
    private int offersAccepted;

    public Captain(String name, String phone, Location location, Vehicle vehicle) {
        this(name, phone, location, vehicle, DEFAULT_MAX_TRIP_KM);
    }

    public Captain(String name, String phone, Location location, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, location, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO);
    }

    /** For an existing captain who brings past ratings and opening dues. */
    public Captain(String name, String phone, Location location, Vehicle vehicle, double maxPreferredTripKm,
                   int pastRatingCount, int pastRatingTotal, Money openingDues) {
        super("CAP-" + (++counter), name, phone, location);
        this.vehicle = Objects.requireNonNull(vehicle, "vehicle");
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "openingDues");
        restoreRatings(pastRatingCount, pastRatingTotal);
    }

    @Override
    public String getRole() {
        return "Captain";
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException(getName() + " is already verified");
        }
        status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location at, LocalDateTime time) throws CaptainNotEligibleException {
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException(getName() + " cannot go online: " + status.label());
        }
        moveTo(at);
        freeSince = time;
        status = CaptainStatus.AVAILABLE;
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException(getName() + " cannot go offline during " + currentRideId);
        }
        if (status == CaptainStatus.AVAILABLE) {
            status = CaptainStatus.OFFLINE;
        }
    }

    public void recordOffer() {
        offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime time) throws CaptainBusyException {
        if (!status.canReceiveOffers()) {
            throw new CaptainBusyException(getName() + " cannot accept: " + status.label());
        }
        status = CaptainStatus.ON_RIDE;
        currentRideId = rideId;
        offersAccepted++;
    }

    public void reachPickup(Location pickup) {
        requireOnRide();
        moveTo(pickup);
    }

    public void finishRide(Location at, LocalDateTime time) {
        requireOnRide();
        moveTo(at);
        freeSince = time;
        currentRideId = null;
        status = CaptainStatus.AVAILABLE;
    }

    private void requireOnRide() {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException(getName() + " is not on a ride");
        }
    }

    public void addDues(Money amount) {
        duesOwed = duesOwed.plus(amount);
    }

    public Money settleDues() {
        Money settled = duesOwed;
        duesOwed = Money.ZERO;
        return settled;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(PlatformRules.CASH_DUES_LIMIT);
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public int getAcceptanceRate() {
        return offersReceived == 0 ? 0 : offersAccepted * 100 / offersReceived;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public String getCurrentRideId() {
        return currentRideId;
    }
}
