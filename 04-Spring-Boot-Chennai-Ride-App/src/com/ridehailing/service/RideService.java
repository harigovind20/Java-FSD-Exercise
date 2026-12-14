package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Orchestrates a ride from booking to payment. */
public class RideService {
    private final SimulatedClock clock;
    private final CaptainService captains;
    private final FareService fares;
    private final MatchingService matching;
    private final PaymentService payments;
    private final List<Notifier> notifiers;
    private final Random random;
    private final List<Ride> rides = new ArrayList<>();

    public RideService(SimulatedClock clock, CaptainService captains, FareService fares, MatchingService matching,
                       PaymentService payments, List<Notifier> notifiers, Random random) {
        this.clock = clock;
        this.captains = captains;
        this.fares = fares;
        this.matching = matching;
        this.payments = payments;
        this.notifiers = List.copyOf(notifiers);
        this.random = random;
    }

    public List<Ride> allRides() {
        return Collections.unmodifiableList(rides);
    }

    private BigDecimal surgeFor(VehicleType type, Location pickup) {
        LocalDateTime now = clock.now();
        int open = (int) rides.stream()
                .filter(r -> r.getStatus() == RideStatus.REQUESTED)
                .filter(r -> r.getRequest().pickup().isWithinKm(pickup, PlatformRules.MATCH_RADIUS_KM))
                .count();
        int free = captains.freeCaptainsNear(type, pickup, now).size();
        return FareService.computeSurge(ServiceArea.isPeakHour(now), ServiceArea.isHotspot(pickup), open, free);
    }

    private FareEstimate estimate(VehicleType type, Location pickup, Location drop) {
        LocalDateTime now = clock.now();
        long eta = captains.freeCaptainsNear(type, pickup, now).stream()
                .mapToLong(c -> fares.travelMinutes(type, c.getLocation(), pickup, now))
                .min().orElse(-1);
        return fares.estimate(type, pickup, drop, now, surgeFor(type, pickup), eta);
    }

    public List<FareEstimate> estimates(Location pickup, Location drop) {
        return Arrays.stream(VehicleType.values()).map(t -> estimate(t, pickup, drop)).toList();
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType type, int passengers)
            throws RideHailingException {
        return bookRide(customer, pickup, drop, type, passengers, PaymentMethod.CASH);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType type, int passengers,
                         PaymentMethod method) throws RideHailingException {
        return bookRide(customer, pickup, drop, type, passengers, method, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop, VehicleType type, int passengers,
                         PaymentMethod method, String coupon) throws RideHailingException {
        validate(customer, pickup, drop, type, passengers, coupon);
        RideRequest request = new RideRequest(customer, pickup, drop, type, passengers, method, coupon, clock.now());
        BigDecimal surge = surgeFor(type, pickup);
        String otp = String.format("%04d", random.nextInt(10_000));
        Ride ride = new Ride(request, otp, surge, estimate(type, pickup, drop));
        rides.add(ride);
        customer.addRide(ride);
        publish(customer, RideEvent.RIDE_REQUESTED, ride.getId() + " requested");
        search(ride);
        return ride;
    }

    private void validate(Customer customer, Location pickup, Location drop, VehicleType type, int passengers,
                          String coupon) throws RideHailingException {
        if (!ServiceArea.contains(pickup) || !ServiceArea.contains(drop)) {
            throw new OutOfServiceAreaException("We only serve Chennai Metro");
        }
        checkTripLength(pickup, drop);
        if (customer.getRideHistory().stream().anyMatch(r -> r.getStatus().isActive())) {
            throw new ActiveRideExistsException(customer.getName() + " already has an active ride");
        }
        if (customer.getRideHistory().stream().anyMatch(r -> r.getStatus() == RideStatus.PAYMENT_PENDING)) {
            throw new PaymentPendingException(customer.getName() + " must clear a pending payment first");
        }
        if (!type.canCarry(passengers)) {
            throw new InvalidBookingException(type.displayName() + " cannot carry " + passengers + " passenger(s)");
        }
        if (!customer.getLocation().isWithinKm(pickup, PlatformRules.MAX_PICKUP_FROM_CUSTOMER_KM)) {
            throw new InvalidBookingException("Pickup is more than 1 km from where you are");
        }
        if (coupon != null && (!PlatformRules.COUPON_CODE.equals(coupon) || customer.hasUsedCoupon(coupon))) {
            throw new InvalidBookingException("Coupon " + coupon + " is unknown or already used");
        }
    }

    private void checkTripLength(Location from, Location to) throws InvalidBookingException {
        double km = from.distanceTo(to);
        if (km < PlatformRules.MIN_TRIP_KM || km > PlatformRules.MAX_TRIP_KM) {
            throw new InvalidBookingException("Trip must be between 0.5 km and 60 km");
        }
    }

    private void search(Ride ride) throws RideHailingException {
        Customer customer = ride.getRequest().customer();
        try {
            matching.dispatch(ride);
        } catch (RideHailingException e) {
            publish(customer, RideEvent.RIDE_CANCELLED, e.getMessage());
            throw e;
        }
        Captain captain = ride.getCaptain();
        publish(customer, RideEvent.CAPTAIN_ASSIGNED, captain.getName() + " is coming in a " + captain.getVehicle());
        publish(captain, RideEvent.CAPTAIN_ASSIGNED, "Pick up " + customer.getName() + " at "
                + ride.getRequest().pickup());
    }

    public void captainArrives(Ride ride) throws RideHailingException {
        if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED && !clock.now().isBefore(ride.getEta())) {
            ride.getCaptain().reachPickup(ride.getRequest().pickup());
        }
        ride.markArrived(clock.now());
        publish(ride.getRequest().customer(), RideEvent.CAPTAIN_ARRIVED, "Your captain is at the pickup");
    }

    public void startTrip(Ride ride, String otp) throws RideHailingException {
        RideRequest q = ride.getRequest();
        long minutes = fares.travelMinutes(q.vehicleType(), q.pickup(), q.drop(), clock.now());
        Captain captain = ride.getCaptain();
        try {
            ride.start(otp, clock.now(), minutes);
        } catch (RideHailingException e) {
            if (captain != null && ride.getStatus() == RideStatus.CANCELLED && captain.getCurrentRideId() != null
                    && captain.getCurrentRideId().equals(ride.getId())) {
                captain.finishRide(captain.getLocation(), clock.now());
                publish(q.customer(), RideEvent.RIDE_CANCELLED, e.getMessage());
            }
            throw e;
        }
        publish(q.customer(), RideEvent.RIDE_STARTED, ride.getId() + " started");
    }

    public void changeDestination(Ride ride, Location newDrop) throws RideHailingException {
        if (!ServiceArea.contains(newDrop)) {
            throw new OutOfServiceAreaException("New destination is outside Chennai Metro");
        }
        Location here = ride.currentPosition(clock.now());
        long minutes = fares.travelMinutes(ride.getRequest().vehicleType(), here, newDrop, clock.now());
        ride.changeDestination(newDrop, clock.now(), minutes);
        publish(ride.getCaptain(), RideEvent.DESTINATION_CHANGED, "New drop: " + newDrop);
    }

    public void endEarly(Ride ride) throws InvalidRideStatusException {
        ride.endEarly(clock.now());
    }

    /** Ends the trip at the drop and issues the receipt. Payment is a separate step. */
    public FareReceipt endTrip(Ride ride) throws RideHailingException {
        ride.reachDestination(clock.now());
        RideRequest q = ride.getRequest();
        ride.getCaptain().finishRide(ride.getCurrentDrop(), clock.now());
        q.customer().travelTo(ride.getCurrentDrop());
        FareReceipt receipt = fares.buildReceipt(ride.getCaptain().getVehicle(), ride.actualDistanceKm(),
                ride.actualMinutes(), ride.waitingMinutes(), ride.getSurge(), ride.getStartedAt(),
                q.coupon() != null, q.customer().getOutstandingFees());
        ride.attachReceipt(receipt);
        return receipt;
    }

    public Payable pay(Ride ride) throws RideHailingException {
        return pay(ride, ride.getRequest().paymentMethod());
    }

    public Payable pay(Ride ride, PaymentMethod method) throws RideHailingException {
        Customer customer = ride.getRequest().customer();
        Payable result;
        try {
            result = payments.pay(ride, method);
        } catch (RideHailingException e) {
            publish(customer, RideEvent.PAYMENT_FAILED, e.getMessage());
            throw e;
        }
        if (result.status() == PaymentStatus.SUCCESS) {
            publish(customer, RideEvent.PAYMENT_SUCCESS, result.resultMessage());
            publish(customer, RideEvent.RIDE_COMPLETED, ride.getId() + " completed");
        } else {
            publish(customer, RideEvent.PAYMENT_FAILED, result.resultMessage());
        }
        return result;
    }

    public Money cancelByCustomer(Ride ride) throws RideHailingException {
        boolean late = ride.getStatus() == RideStatus.CAPTAIN_ARRIVED
                || (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED
                && Duration.between(ride.getAssignedAt(), clock.now()).toMinutes()
                > PlatformRules.FREE_CANCEL_MINUTES);
        Money fee = late ? ride.getRequest().vehicleType().lateCancelFee() : Money.ZERO;
        cancel(ride, CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee);
        return fee;
    }

    public Money reportNoShow(Ride ride) throws RideHailingException {
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED || Duration.between(ride.getArrivedAt(), clock.now())
                .toMinutes() < PlatformRules.NO_SHOW_WAIT_MINUTES) {
            throw new InvalidRideStatusException("A no-show needs the captain to wait 5 minutes at pickup");
        }
        Money fee = ride.getRequest().vehicleType().noShowFee();
        cancel(ride, CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee);
        return fee;
    }

    private void cancel(Ride ride, CancellationReason reason, CancellationReason.Party party, Money fee)
            throws InvalidRideStatusException {
        Captain captain = ride.getCaptain();
        ride.cancel(reason, party, fee, clock.now());
        Customer customer = ride.getRequest().customer();
        if (captain != null) {
            captain.finishRide(captain.getLocation(), clock.now());
            publish(captain, RideEvent.RIDE_CANCELLED, ride.getId() + ": " + reason.label());
            if (!fee.isZero()) {
                customer.addOutstandingFee(new OutstandingFee(fee, captain, ride.getId(), reason.label()));
                publish(customer, RideEvent.FEE_ADDED, fee + " will be added to your next ride");
            }
        }
        publish(customer, RideEvent.RIDE_CANCELLED, ride.getId() + ": " + reason.label());
    }

    public void cancelByCaptain(Ride ride) throws RideHailingException {
        Captain captain = ride.getCaptain();
        ride.releaseCaptain(clock.now());
        captain.finishRide(captain.getLocation(), clock.now());
        publish(ride.getRequest().customer(), RideEvent.RIDE_CANCELLED,
                captain.getName() + " cancelled, finding another captain");
        search(ride);
    }

    private void publish(User to, RideEvent event, String message) {
        notifiers.stream().filter(n -> n.handles(event)).forEach(n -> n.notify(to, event, message));
    }
}
