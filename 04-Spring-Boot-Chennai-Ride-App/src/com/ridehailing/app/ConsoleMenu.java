package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.time.SimulatedClock;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** Interactive front end over the same services as the simulation. */
public class ConsoleMenu {
    private static final List<Location> PLACES = List.of(ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
            ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.CHENNAI_AIRPORT,
            ChennaiPlaces.TAMBARAM, ChennaiPlaces.CHROMEPET, ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR, ChennaiPlaces.GUINDY, ChennaiPlaces.ADYAR, ChennaiPlaces.ANNA_NAGAR,
            ChennaiPlaces.VELACHERY, ChennaiPlaces.MYLAPORE);

    private final ChennaiWorld w;
    private final Scanner in = new Scanner(System.in, StandardCharsets.UTF_8);

    public ConsoleMenu(ChennaiWorld world) {
        this.w = world;
        w.matching.setDecider((captain, ride) -> ask(captain.getName() + ", accept " + ride + "? (y/n)")
                .equalsIgnoreCase("y"));
    }

    public void run() {
        try {
            while (true) {
                System.out.println("\n[" + SimulatedClock.format(w.clock.now())
                        + "] 1 Customer  2 Captain  3 Operations  4 Clock  0 Exit");
                switch (ask(">")) {
                    case "1" -> safely(this::customerApp);
                    case "2" -> safely(this::captainApp);
                    case "3" -> dashboard();
                    case "4" -> safely(() -> w.clock.advanceMinutes(number("Minutes to advance")));
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Unknown choice");
                }
            }
        } catch (NoSuchElementException endOfInput) {
            System.out.println("Bye");
        }
    }

    private interface Action {
        void run() throws RideHailingException;
    }

    private void safely(Action action) {
        try {
            action.run();
        } catch (RideHailingException | IllegalArgumentException | IllegalStateException
                 | IndexOutOfBoundsException e) {
            System.out.println("✖ " + e.getMessage());
        }
    }

    private String ask(String prompt) {
        System.out.print(prompt + " ");
        return in.nextLine().trim();
    }

    private int number(String prompt) {
        return Integer.parseInt(ask(prompt));
    }

    private <T> T pick(String what, List<T> items) {
        for (int i = 0; i < items.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + items.get(i));
        }
        return items.get(number(what + " number") - 1);
    }

    private void customerApp() throws RideHailingException {
        Customer c = pick("Customer", w.customers.all());
        System.out.println("At " + c.getLocation() + ", wallet " + c.getWalletBalance());
        System.out.println("1 Estimate 2 Book 3 Show OTP 4 Cancel 5 Pay 6 Top up 7 Rate captain 8 History");
        switch (ask(">")) {
            case "1" -> w.rides.estimates(c.getLocation(), pick("Drop", PLACES)).forEach(System.out::println);
            case "2" -> {
                Location drop = pick("Drop", PLACES);
                VehicleType type = pick("Vehicle", List.of(VehicleType.values()));
                int passengers = number("Passengers");
                PaymentMethod method = pick("Payment", List.of(PaymentMethod.values()));
                String coupon = ask("Coupon (blank for none)");
                Ride r = w.rides.bookRide(c, c.getLocation(), drop, type, passengers, method,
                        coupon.isEmpty() ? null : coupon);
                System.out.println("Booked " + r + ", ETA " + SimulatedClock.format(r.getEta()));
            }
            case "3" -> System.out.println("OTP: " + pickRide(c).revealOtpTo(c));
            case "4" -> System.out.println("Fee: " + w.rides.cancelByCustomer(pickRide(c)));
            case "5" -> System.out.println(w.rides.pay(pickRide(c),
                    pick("Payment", List.of(PaymentMethod.values()))).resultMessage());
            case "6" -> c.topUpWallet(Money.of(ask("Amount")));
            case "7" -> w.ratings.rateCaptain(pickRide(c), number("Stars"));
            case "8" -> c.getRideHistory().forEach(r -> System.out.println(r + "\n" + r.timelineAsText()));
            default -> System.out.println("Unknown choice");
        }
    }

    private Ride pickRide(Customer c) {
        return pick("Ride", c.getRideHistory());
    }

    private void captainApp() throws RideHailingException {
        Captain c = pick("Captain", w.captains.all());
        System.out.println(c.getStatus().label() + " at " + c.getLocation() + ", owes " + c.getDuesOwed());
        System.out.println("1 Online 2 Offline 3 Arrive 4 Start 5 No-show 6 Cancel 7 Change drop "
                + "8 End early 9 End trip 10 Settle dues 11 Rate customer");
        switch (ask(">")) {
            case "1" -> c.goOnline(pick("Location", PLACES), w.clock.now());
            case "2" -> c.goOffline();
            case "3" -> w.rides.captainArrives(current(c));
            case "4" -> w.rides.startTrip(current(c), ask("OTP"));
            case "5" -> System.out.println("Fee: " + w.rides.reportNoShow(current(c)));
            case "6" -> w.rides.cancelByCaptain(current(c));
            case "7" -> w.rides.changeDestination(current(c), pick("New drop", PLACES));
            case "8" -> w.rides.endEarly(current(c));
            case "9" -> System.out.println(w.rides.endTrip(current(c)));
            case "10" -> System.out.println("Settled " + c.settleDues());
            case "11" -> w.ratings.rateCustomer(pick("Ride", w.rides.allRides().stream()
                    .filter(r -> c.equals(r.getCaptain())).toList()), number("Stars"));
            default -> System.out.println("Unknown choice");
        }
    }

    private Ride current(Captain c) {
        return w.rides.allRides().stream().filter(r -> r.getId().equals(c.getCurrentRideId())).findFirst()
                .orElseThrow(() -> new IllegalStateException(c.getName() + " has no current ride"));
    }

    private void dashboard() {
        w.captains.all().forEach(c -> System.out.println("  " + c.getName() + ": " + c.getStatus().label()
                + " at " + c.getLocation() + ", owes " + c.getDuesOwed()));
        w.rides.allRides().forEach(r -> System.out.println("  " + r));
        System.out.println("  Paid " + w.earnings.getPaidByCustomers() + ", commission "
                + w.earnings.getCommission() + ", balanced: " + w.earnings.isBalanced());
    }
}
