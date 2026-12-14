package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.time.SimulatedClock;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The ride state machine. There are no setters: status changes only through these methods. */
public class Ride {
    private static int counter = 5000;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final BigDecimal surge;
    private final FareEstimate estimate;
    private final List<TimelineEntry> timeline = new ArrayList<>();
    private final Set<String> excludedCaptainIds = new HashSet<>();
    private final List<String> offerLog = new ArrayList<>();

    private RideStatus status = RideStatus.REQUESTED;
    private Captain captain;
    private LocalDateTime assignedAt;
    private LocalDateTime eta;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime reachedAt;
    private LocalDateTime completedAt;
    private int wrongOtpCount;
    private int rejectionCount;

    // The current leg of the trip
    private Location legStart;
    private Location currentDrop;
    private LocalDateTime legStartedAt;
    private long legMinutes;
    private LocalDateTime expectedDropAt;
    private double earlierLegsKm;
    private boolean destinationChanged;

    private FareReceipt receipt;
    private PaymentMethod paidBy;
    private CancellationReason cancellationReason;
    private Money cancellationFee = Money.ZERO;
    private boolean captainRated;
    private boolean customerRated;

    public Ride(RideRequest request, String otp, BigDecimal surge, FareEstimate estimate) {
        this.id = "RIDE-" + (++counter);
        this.request = request;
        this.otp = otp;
        this.surge = surge;
        this.estimate = estimate;
        this.currentDrop = request.drop();
        log(request.requestedAt(), request.pickup() + " to " + request.drop() + " ("
                + request.vehicleType().displayName() + ", " + request.paymentMethod().label() + ")");
    }

    public void assignCaptain(Captain newCaptain, LocalDateTime at, LocalDateTime arrivalEta)
            throws InvalidRideStatusException {
        require("assign a captain", RideStatus.REQUESTED);
        if (newCaptain.getVehicle().getType() != request.vehicleType()) {
            throw new InvalidRideStatusException("Captain's vehicle type does not match " + id);
        }
        captain = newCaptain;
        assignedAt = at;
        eta = arrivalEta;
        status = RideStatus.CAPTAIN_ASSIGNED;
        log(at, newCaptain.getName() + " assigned, ETA " + SimulatedClock.format(arrivalEta));
    }

    /** The assigned captain cancelled: go back to matching and never offer them this ride again. */
    public void releaseCaptain(LocalDateTime at) throws InvalidRideStatusException {
        require("release the captain", RideStatus.CAPTAIN_ASSIGNED, RideStatus.CAPTAIN_ARRIVED);
        String name = captain.getName();
        excludedCaptainIds.add(captain.getId());
        captain = null;
        assignedAt = null;
        eta = null;
        arrivedAt = null;
        wrongOtpCount = 0;
        status = RideStatus.REQUESTED;
        log(at, name + " cancelled, searching again");
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        require("mark arrival", RideStatus.CAPTAIN_ASSIGNED);
        if (at.isBefore(eta)) {
            throw new InvalidRideStatusException("No teleporting: " + captain.getName()
                    + " cannot arrive before " + SimulatedClock.format(eta));
        }
        if (!captain.getLocation().isWithinMeters(request.pickup(), PlatformRules.ARRIVAL_RADIUS_METERS)) {
            throw new InvalidRideStatusException(captain.getName() + " is not at the pickup");
        }
        arrivedAt = at;
        status = RideStatus.CAPTAIN_ARRIVED;
        log(at, "at " + request.pickup());
    }

    public String revealOtpTo(Customer customer) {
        if (!request.customer().equals(customer)) {
            throw new IllegalArgumentException("Only " + request.customer().getName() + " may see this OTP");
        }
        return otp;
    }

    public void start(String enteredOtp, LocalDateTime at, long minutes)
            throws InvalidRideStatusException, InvalidOtpException {
        require("start the trip", RideStatus.CAPTAIN_ARRIVED);
        if (!otp.equals(enteredOtp)) {
            int left = PlatformRules.MAX_OTP_ATTEMPTS - (++wrongOtpCount);
            log(at, "wrong OTP, attempts left: " + left);
            if (left <= 0) {
                cancel(CancellationReason.OTP_FAILED, CancellationReason.Party.SYSTEM, Money.ZERO, at);
                throw new InvalidOtpException("Wrong OTP three times: " + id + " cancelled, no fee", 0);
            }
            throw new InvalidOtpException("Wrong OTP, " + left + " attempt(s) left", left);
        }
        startedAt = at;
        legStart = request.pickup();
        legStartedAt = at;
        legMinutes = minutes;
        expectedDropAt = at.plusMinutes(minutes);
        status = RideStatus.IN_PROGRESS;
        log(at, "OTP verified, expected drop " + SimulatedClock.format(expectedDropAt));
    }

    /** Where the vehicle is at the given time, assuming steady speed along the current leg. */
    public Location currentPosition(LocalDateTime at) throws InvalidRideStatusException {
        requireMoving("locate the vehicle");
        double fraction = (double) Duration.between(legStartedAt, at).toMinutes() / legMinutes;
        return legStart.pointTowards(currentDrop, fraction, "en route to " + currentDrop.getName());
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long minutes)
            throws InvalidRideStatusException {
        requireMoving("change the destination");
        if (destinationChanged) {
            throw new InvalidRideStatusException("Destination can be changed only once per ride");
        }
        Location here = currentPosition(at);
        earlierLegsKm += legStart.distanceTo(here);
        legStart = here;
        currentDrop = newDrop;
        legStartedAt = at;
        legMinutes = minutes;
        expectedDropAt = at.plusMinutes(minutes);
        destinationChanged = true;
        log(at, "destination changed to " + newDrop);
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        requireMoving("end the trip early");
        currentDrop = currentPosition(at);
        expectedDropAt = at;
        log(at, "ended early, " + currentDrop);
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        requireMoving("reach the destination");
        if (at.isBefore(expectedDropAt)) {
            throw new InvalidRideStatusException("No teleporting: drop expected at "
                    + SimulatedClock.format(expectedDropAt));
        }
        reachedAt = at;
        log(at, "reached " + currentDrop);
    }

    public void attachReceipt(FareReceipt newReceipt) throws InvalidRideStatusException {
        require("attach a receipt", RideStatus.IN_PROGRESS);
        if (reachedAt == null || receipt != null) {
            throw new InvalidRideStatusException("A receipt is issued once, after reaching the drop");
        }
        receipt = newReceipt;
    }

    public void requirePayable() throws InvalidRideStatusException {
        require("pay", RideStatus.IN_PROGRESS, RideStatus.PAYMENT_PENDING);
        if (receipt == null) {
            throw new InvalidRideStatusException(id + " has no receipt yet");
        }
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        requirePayable();
        paidBy = method;
        completedAt = at;
        status = RideStatus.COMPLETED;
        log(at, "paid by " + method.label());
    }

    public void markPaymentPending(LocalDateTime at, String why) throws InvalidRideStatusException {
        requirePayable();
        status = RideStatus.PAYMENT_PENDING;
        log(at, why);
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel " + id + " while " + status.label());
        }
        if (!reason.isAllowedFor(party)) {
            throw new IllegalArgumentException(party + " cannot use reason " + reason);
        }
        cancellationReason = reason;
        cancellationFee = fee;
        status = RideStatus.CANCELLED;
        log(at, reason.label() + ", fee " + fee);
    }

    public void markCaptainRated() throws InvalidRideStatusException {
        require("rate", RideStatus.COMPLETED);
        if (captainRated) {
            throw new InvalidRideStatusException("The captain has already been rated for " + id);
        }
        captainRated = true;
    }

    public void markCustomerRated() throws InvalidRideStatusException {
        require("rate", RideStatus.COMPLETED);
        if (customerRated) {
            throw new InvalidRideStatusException("The customer has already been rated for " + id);
        }
        customerRated = true;
    }

    public void excludeAfterRejection(Captain rejecting) {
        excludedCaptainIds.add(rejecting.getId());
        rejectionCount++;
    }

    public boolean isExcluded(Captain c) {
        return excludedCaptainIds.contains(c.getId());
    }

    public void addOfferLog(String line) {
        offerLog.add(line);
    }

    private void require(String action, RideStatus... allowed) throws InvalidRideStatusException {
        for (RideStatus s : allowed) {
            if (status == s) {
                return;
            }
        }
        throw new InvalidRideStatusException("Cannot " + action + ": " + id + " is " + status.label());
    }

    private void requireMoving(String action) throws InvalidRideStatusException {
        require(action, RideStatus.IN_PROGRESS);
        if (reachedAt != null) {
            throw new InvalidRideStatusException("Cannot " + action + ": the trip is already over");
        }
    }

    private void log(LocalDateTime at, String note) {
        timeline.add(new TimelineEntry(at, status, note));
    }

    public double actualDistanceKm() {
        double km = legStart == null ? 0 : earlierLegsKm + legStart.distanceTo(currentDrop);
        return Math.round(km * 100) / 100.0;
    }

    public long actualMinutes() {
        return startedAt == null || reachedAt == null ? 0 : Duration.between(startedAt, reachedAt).toMinutes();
    }

    public long waitingMinutes() {
        return arrivedAt == null || startedAt == null ? 0 : Duration.between(arrivedAt, startedAt).toMinutes();
    }

    public String timelineAsText() {
        StringBuilder s = new StringBuilder();
        timeline.forEach(e -> s.append("    ").append(e).append(System.lineSeparator()));
        return s.toString().stripTrailing();
    }

    public String getId() {
        return id;
    }

    public RideRequest getRequest() {
        return request;
    }

    public RideStatus getStatus() {
        return status;
    }

    public Captain getCaptain() {
        return captain;
    }

    public BigDecimal getSurge() {
        return surge;
    }

    public FareEstimate getEstimate() {
        return estimate;
    }

    public FareReceipt getReceipt() {
        return receipt;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getEta() {
        return eta;
    }

    public LocalDateTime getArrivedAt() {
        return arrivedAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getExpectedDropAt() {
        return expectedDropAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public Location getCurrentDrop() {
        return currentDrop;
    }

    public PaymentMethod getPaidBy() {
        return paidBy;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public Money getCancellationFee() {
        return cancellationFee;
    }

    public int getRejectionCount() {
        return rejectionCount;
    }

    public List<String> getOfferLog() {
        return Collections.unmodifiableList(offerLog);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Ride r && id.equals(r.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " " + request.customer().getName() + ": " + request.pickup() + " to " + currentDrop
                + " [" + status.label() + "]";
    }
}
