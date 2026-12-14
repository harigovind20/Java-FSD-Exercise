package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.service.EarningsService;
import com.ridehailing.time.SimulatedClock;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.Locale;

import static com.ridehailing.model.common.ChennaiPlaces.*;

public class ChennaiRideApp {
    private interface Action {
        void run() throws RideHailingException;
    }

    private final ChennaiWorld w = new ChennaiWorld();

    public static void main(String[] args) {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        if (args.length > 0 && args[0].equals("--menu")) {
            new ConsoleMenu(new ChennaiWorld()).run();
        } else {
            new ChennaiRideApp().simulateDay();
        }
    }

    private void simulateDay() {
        System.out.println("CHENNAI RIDE APP: one day, Monday 14 December 2026");
        attempt(() -> w.farook.goOnline(ANNA_NAGAR, w.clock.now()));

        estimates();
        happyPath();
        rejections();
        lateCancellation();
        noShow();
        otp();
        routeChanges();
        upiFailure();
        cashDues();
        nightRide();
        ratings();
        report();
    }

    // ---------------------------------------------------------------- scenarios

    private void estimates() {
        w.clock.advanceTo(LocalTime.of(9, 10));
        title("1. Fare estimates: Egmore to Tambaram");
        w.rides.estimates(EGMORE, TAMBARAM).forEach(e -> System.out.println("  " + e));
    }

    private void happyPath() {
        title("2. Happy path: Cab Economy, Egmore to Tambaram, Wallet");
        attempt(() -> {
            Ride ride = book(w.arun, EGMORE, TAMBARAM, VehicleType.CAB_ECONOMY, PaymentMethod.WALLET);
            drive(ride, 2);
            pay(ride, PaymentMethod.WALLET);
            printDetails(ride);
            System.out.println("  Arun's notifications:");
            w.notifications.forUser(w.arun).forEach(n -> System.out.println("    " + n));
        });
    }

    private void rejections() {
        title("3. Rejections: nearest captain only takes trips up to 15 km");
        place(w.karthik, T_NAGAR);
        place(w.senthil, GUINDY);
        attempt(() -> {
            Ride ride = book(w.divya, T_NAGAR, TAMBARAM, VehicleType.CAB_ECONOMY, PaymentMethod.UPI);
            drive(ride, 1);
            pay(ride, PaymentMethod.UPI);
        });
    }

    private void lateCancellation() {
        title("4. Late cancellation: 4 minutes after assignment");
        w.imran.travelTo(ADYAR);
        place(w.prakash, ADYAR);
        attempt(() -> {
            Ride ride = book(w.imran, ADYAR, VELACHERY, VehicleType.BIKE, PaymentMethod.CASH);
            w.clock.advanceMinutes(4);
            Money fee = w.rides.cancelByCustomer(ride);
            System.out.println("  Cancelled. Fee " + fee + " carried to Imran's next ride");

            Ride next = book(w.imran, ADYAR, T_NAGAR, VehicleType.BIKE, PaymentMethod.UPI);
            drive(next, 1);
            pay(next, PaymentMethod.UPI);
            System.out.println(next.getReceipt());
        });
    }

    private void noShow() {
        title("5. No-show: captain waits 5 minutes");
        w.meena.travelTo(VELACHERY);
        place(w.anand, VELACHERY);
        attempt(() -> {
            Ride ride = book(w.meena, VELACHERY, GUINDY, VehicleType.AUTO, PaymentMethod.CASH);
            arrive(ride);
            attempt(() -> w.rides.reportNoShow(ride));
            w.clock.advanceMinutes(5);
            System.out.println("  No-show fee " + w.rides.reportNoShow(ride) + " owed to Anand");

            offDuty(w.anand);
            place(w.selvam, VELACHERY);
            Ride next = book(w.meena, VELACHERY, GUINDY, VehicleType.AUTO, PaymentMethod.UPI);
            drive(next, 1);
            pay(next, PaymentMethod.UPI);
            System.out.println("  Selvam drives this one, but the fee is credited to Anand:");
            System.out.println(next.getReceipt());
        });
    }

    private void otp() {
        title("6. Wrong OTP twice then correct; then three wrong OTPs");
        w.arun.travelTo(MYLAPORE);
        place(w.joseph, MYLAPORE);
        attempt(() -> {
            Ride ride = book(w.arun, MYLAPORE, ADYAR, VehicleType.CAB_PREMIUM, PaymentMethod.WALLET);
            arrive(ride);
            String right = ride.revealOtpTo(w.arun);
            attempt(() -> w.rides.startTrip(ride, wrong(right)));
            attempt(() -> w.rides.startTrip(ride, wrong(right)));
            w.rides.startTrip(ride, right);
            finish(ride);
            pay(ride, PaymentMethod.WALLET);
        });

        w.divya.travelTo(T_NAGAR);
        place(w.murugan, T_NAGAR);
        attempt(() -> {
            Ride ride = book(w.divya, T_NAGAR, MYLAPORE, VehicleType.BIKE, PaymentMethod.CASH);
            arrive(ride);
            String bad = wrong(ride.revealOtpTo(w.divya));
            for (int i = 0; i < 3; i++) {
                attempt(() -> w.rides.startTrip(ride, bad));
            }
            System.out.println("  " + ride + ", fee " + ride.getCancellationFee());
        });
    }

    private void routeChanges() {
        title("7. Change destination mid-trip; end early on another ride");
        w.divya.travelTo(T_NAGAR);
        place(w.joseph, T_NAGAR);
        attempt(() -> {
            Ride ride = book(w.divya, T_NAGAR, CHENNAI_AIRPORT, VehicleType.CAB_PREMIUM, PaymentMethod.UPI);
            arrive(ride);
            w.rides.startTrip(ride, ride.revealOtpTo(w.divya));
            w.clock.advanceMinutes(10);
            w.rides.changeDestination(ride, CHROMEPET);
            System.out.println("  Destination changed to Chromepet");
            attempt(() -> w.rides.changeDestination(ride, TAMBARAM));
            attempt(() -> w.rides.endTrip(ride));
            finish(ride);
            pay(ride, PaymentMethod.UPI);
            System.out.println(ride.getReceipt());
        });

        w.imran.travelTo(GUINDY);
        place(w.prakash, GUINDY);
        attempt(() -> {
            Ride ride = book(w.imran, GUINDY, TAMBARAM, VehicleType.BIKE, PaymentMethod.CASH);
            arrive(ride);
            w.rides.startTrip(ride, ride.revealOtpTo(w.imran));
            w.clock.advanceMinutes(8);
            w.rides.endEarly(ride);
            w.rides.endTrip(ride);
            System.out.printf(Locale.US, "  Ended early after %.2f km%n", ride.actualDistanceKm());
            pay(ride, PaymentMethod.CASH);
        });
    }

    private void upiFailure() {
        title("8. UPI outage, payment pending, retry with Cash");
        w.meena.travelTo(PERUNGUDI);
        place(w.senthil, PERUNGUDI);
        attempt(() -> {
            Ride ride = book(w.meena, PERUNGUDI, ADYAR, VehicleType.CAB_ECONOMY, PaymentMethod.UPI);
            drive(ride, 1);
            w.banks.addOutage("okicici", w.clock.now(), w.clock.now().plusMinutes(90));
            pay(ride, PaymentMethod.UPI);
            System.out.println("  Status: " + ride.getStatus().label());
            attempt(() -> w.rides.bookRide(w.meena, ADYAR, VELACHERY, VehicleType.BIKE, 1));
            pay(ride, PaymentMethod.CASH);
            System.out.println("  Status: " + ride.getStatus().label());
        });
    }

    private void cashDues() {
        title("9. Cash dues: Selvam crosses Rs 500 and is skipped");
        w.imran.travelTo(ANNA_NAGAR);
        w.arun.travelTo(ANNA_NAGAR);
        place(w.selvam, ANNA_NAGAR);
        place(w.anand, KOYAMBEDU);
        System.out.println("  Selvam owes " + w.selvam.getDuesOwed());
        attempt(() -> {
            Ride ride = book(w.imran, ANNA_NAGAR, VELACHERY, VehicleType.AUTO, PaymentMethod.CASH);
            drive(ride, 1);
            pay(ride, PaymentMethod.CASH);
            System.out.println("  Selvam now owes " + w.selvam.getDuesOwed());

            place(w.selvam, ANNA_NAGAR);
            book(w.arun, ANNA_NAGAR, EGMORE, VehicleType.AUTO, PaymentMethod.CASH);
            Ride next = latest(w.arun);
            drive(next, 1);
            pay(next, PaymentMethod.CASH);
        });
        System.out.println("  Selvam settles " + w.selvam.settleDues() + " and can take cash rides again");
    }

    private void nightRide() {
        w.clock.advanceTo(LocalTime.of(23, 30));
        title("10. Night ride with FIRSTRIDE");
        w.meena.travelTo(T_NAGAR);
        place(w.anand, T_NAGAR);
        attempt(() -> {
            Ride ride = w.rides.bookRide(w.meena, T_NAGAR, CHROMEPET, VehicleType.AUTO, 2,
                    PaymentMethod.CASH, "FIRSTRIDE");
            printOffers(ride);
            drive(ride, 6);
            pay(ride, PaymentMethod.CASH);
            System.out.println(ride.getReceipt());
        });
    }

    private void ratings() {
        title("11. Ratings, leaderboard and flagged captains");
        int i = 0;
        for (Ride ride : w.rides.allRides()) {
            if (ride.getStatus() == RideStatus.COMPLETED) {
                int stars = ride.getCaptain() == w.anand ? 3 : 5 - (i % 3 == 2 ? 1 : 0);
                int customerStars = 4 + i % 2;
                attempt(() -> {
                    w.ratings.rateCaptain(ride, stars);
                    w.ratings.rateCustomer(ride, customerStars);
                    System.out.printf("  %s: %s gets %d, %s gets %d%n", ride.getId(),
                            ride.getCaptain().getName(), stars,
                            ride.getRequest().customer().getName(), customerStars);
                });
                i++;
            }
        }
        System.out.println("  Leaderboard:");
        for (Captain c : w.ratings.leaderboard()) {
            System.out.printf(Locale.US, "    %-8s %.2f (%d ratings), acceptance %d%%%n",
                    c.getName(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRate());
        }
        System.out.println("  Flagged: " + w.ratings.flaggedCaptains().stream().map(Captain::getName).toList());
    }

    private void report() {
        title("12. End-of-day report");
        EarningsService e = w.earnings;
        e.getDays().forEach((date, byCaptain) -> {
            System.out.println("  " + date);
            byCaptain.forEach((captain, d) -> System.out.printf(
                    "    %-8s rides %d, earned %10s, cash collected %10s, dues now %9s%n",
                    captain.getName(), d.getRides(), d.getEarnings(), d.getCashCollected(), captain.getDuesOwed()));
        });
        System.out.println("  Paid by customers : " + e.getPaidByCustomers());
        System.out.println("  Captain earnings  : " + e.captainEarningsTotal());
        System.out.println("  Commission        : " + e.getCommission());
        System.out.println("  GST               : " + e.getGst());
        System.out.println("  Cash collected    : " + e.getCashCollected());
        System.out.println("  Digital collected : " + e.getDigitalCollected());
        System.out.println("  Books balanced: " + (e.isBalanced() ? "YES" : "NO"));
    }

    // ---------------------------------------------------------------- helpers

    private static void title(String text) {
        System.out.println();
        System.out.println("=== " + text + " ===");
    }

    /** Every business failure ends up here as a friendly line, never a stack trace. */
    private static void attempt(Action action) {
        try {
            action.run();
        } catch (RideHailingException e) {
            System.out.println("  ✖ " + e.getMessage());
        }
    }

    private void place(Captain captain, Location at) {
        attempt(() -> {
            captain.goOffline();
            captain.goOnline(at, w.clock.now());
        });
    }

    private void offDuty(Captain captain) {
        attempt(captain::goOffline);
    }

    private static String wrong(String otp) {
        return String.format("%04d", (Integer.parseInt(otp) + 1) % 10_000);
    }

    private static Ride latest(Customer c) {
        return c.getRideHistory().get(c.getRideHistory().size() - 1);
    }

    private Ride book(Customer c, Location from, Location to, VehicleType type, PaymentMethod method)
            throws RideHailingException {
        System.out.println("  [" + SimulatedClock.format(w.clock.now()) + "] " + c.getName() + " books "
                + type.displayName() + ": " + from + " to " + to + " (" + method.label() + ")");
        Ride ride = w.rides.bookRide(c, from, to, type, 1, method);
        printOffers(ride);
        return ride;
    }

    private void printOffers(Ride ride) {
        ride.getOfferLog().forEach(line -> System.out.println("    " + line));
    }

    private void arrive(Ride ride) throws RideHailingException {
        w.clock.advanceTo(ride.getEta());
        w.rides.captainArrives(ride);
    }

    private void drive(Ride ride, int waitMinutes) throws RideHailingException {
        arrive(ride);
        w.clock.advanceMinutes(waitMinutes);
        w.rides.startTrip(ride, ride.revealOtpTo(ride.getRequest().customer()));
        finish(ride);
    }

    private void finish(Ride ride) throws RideHailingException {
        w.clock.advanceTo(ride.getExpectedDropAt());
        w.rides.endTrip(ride);
    }

    private void pay(Ride ride, PaymentMethod method) throws RideHailingException {
        Payable result = w.rides.pay(ride, method);
        System.out.println("  " + ride.getId() + ": " + result.resultMessage());
    }

    private void printDetails(Ride ride) {
        System.out.println("  Timeline:");
        System.out.println(ride.timelineAsText());
        System.out.println("  Receipt:");
        System.out.println(ride.getReceipt());
    }
}
