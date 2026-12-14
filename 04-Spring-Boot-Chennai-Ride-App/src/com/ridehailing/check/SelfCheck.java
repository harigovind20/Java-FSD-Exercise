package com.ridehailing.check;

import com.ridehailing.app.ChennaiWorld;
import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.FareService;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static com.ridehailing.model.common.ChennaiPlaces.*;

public class SelfCheck {
    private interface Action {
        void run() throws Exception;
    }

    private static int passed;
    private static int failed;

    private static void check(String name, boolean condition) {
        System.out.println((condition ? "PASS  " : "FAIL  ") + name);
        if (condition) {
            passed++;
        } else {
            failed++;
        }
    }

    private static boolean throwsA(Class<? extends Exception> expected, Action action) {
        try {
            action.run();
            return false;
        } catch (Exception e) {
            return expected.isInstance(e);
        }
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        values();
        fares();
        rideRules();
        paymentsAndBooks();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed, " + (passed + failed) + " total");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void values() {
        check("01 Money rounds 10.005 HALF_UP", Money.of("10.005").equals(Money.of("10.01")));
        check("02 negative money rejected", throwsA(IllegalArgumentException.class,
                () -> Money.of(10).minus(Money.of(20))));
        check("03 non-TN plate rejected", throwsA(IllegalArgumentException.class,
                () -> new Bike("KA-01-AB-1234", "Splendor")));
        check("04 bike minimum fare",
                new Bike("TN-09-AB-1234", "Splendor").calculateBaseFare(1, 3).equals(Money.of(25)));
        check("24 equal Money values", Money.of(20).equals(Money.of(20)));
        check("21 SMS ignores RIDE_STARTED",
                !new SmsNotifier(new NotificationLog()).handles(RideEvent.RIDE_STARTED));
        check("26 Money formatting", Money.of("1234.5").toString().equals("₹1,234.50"));
        check("27 location equality ignores name", EGMORE.equals(
                new com.ridehailing.model.common.Location("Other", 13.0732, 80.2609)));
    }

    private static void fares() {
        FareService fares = new FareService();
        LocalDateTime noon = LocalDateTime.of(2026, 12, 14, 12, 0);
        FareReceipt one = fares.buildReceipt(fares.rateCard(VehicleType.CAB_ECONOMY), 10, 25, 0,
                BigDecimal.ONE, noon, false, List.of());
        check("05 worked example 1", one.getTotal().equals(Money.of("238.88")));

        ChennaiWorld w = new ChennaiWorld();
        OutstandingFee old = new OutstandingFee(Money.of(25), w.prakash, "RIDE-OLD", "No-show");
        FareReceipt two = fares.buildReceipt(new Auto("TN-01-A-1111", "RE"), 8, 20, 6,
                new BigDecimal("1.2"), noon.withHour(23).withMinute(30), true, List.of(old));
        check("06 worked example 2", two.getTotal().equals(Money.of("178.00")));
        check("07 surge 1.8", FareService.computeSurge(true, true, 4, 2).equals(new BigDecimal("1.8")));
        check("08 surge 1.5 with no captains",
                FareService.computeSurge(false, false, 0, 0).equals(new BigDecimal("1.5")));
        check("28 surge capped at 2.0",
                FareService.computeSurge(true, true, 40, 1).equals(new BigDecimal("2.0")));
        check("29 worked example 3: commission split",
                two.getRideAmount().equals(Money.of("144.52"))
                        && two.getRideAmount().percent(20).equals(Money.of("28.90"))
                        && two.getGst().equals(Money.of("8.48")));
    }

    private static Ride startedRide(ChennaiWorld w, Customer c) throws Exception {
        Ride r = w.rides.bookRide(c, c.getLocation(), TAMBARAM, VehicleType.CAB_ECONOMY, 1);
        w.clock.advanceTo(r.getEta());
        w.rides.captainArrives(r);
        w.rides.startTrip(r, r.revealOtpTo(c));
        return r;
    }

    private static void rideRules() throws Exception {
        ChennaiWorld w = new ChennaiWorld();
        check("10 four passengers on an auto", throwsA(InvalidBookingException.class,
                () -> w.rides.bookRide(w.meena, VELACHERY, GUINDY, VehicleType.AUTO, 4)));
        Ride r = w.rides.bookRide(w.arun, EGMORE, TAMBARAM, VehicleType.CAB_ECONOMY, 1);
        check("09 second active ride refused", throwsA(ActiveRideExistsException.class,
                () -> w.rides.bookRide(w.arun, EGMORE, T_NAGAR, VehicleType.BIKE, 1)));
        check("11 start() while only assigned", throwsA(InvalidRideStatusException.class,
                () -> w.rides.startTrip(r, "0000")));
        check("19 busy captain cannot go offline", throwsA(CaptainBusyException.class,
                () -> r.getCaptain().goOffline()));
        check("22 another customer cannot see the OTP", throwsA(IllegalArgumentException.class,
                () -> r.revealOtpTo(w.divya)));
        check("23 ride history is unmodifiable", throwsA(UnsupportedOperationException.class,
                () -> w.arun.getRideHistory().add(r)));
        check("30 no teleporting", throwsA(InvalidRideStatusException.class,
                () -> w.rides.captainArrives(r)));
        check("15 cancel within 2 minutes is free", w.rides.cancelByCustomer(r).isZero());
        check("20 cancelled ride cannot be rated", throwsA(InvalidRideStatusException.class,
                () -> w.ratings.rateCaptain(r, 5)));

        Ride otpRide = w.rides.bookRide(w.divya, T_NAGAR, TAMBARAM, VehicleType.BIKE, 1);
        w.clock.advanceTo(otpRide.getEta());
        w.rides.captainArrives(otpRide);
        String right = otpRide.revealOtpTo(w.divya);
        String wrong = right.equals("0000") ? "1111" : "0000";
        for (int i = 0; i < 3; i++) {
            throwsA(InvalidOtpException.class, () -> w.rides.startTrip(otpRide, wrong));
        }
        check("13 third wrong OTP cancels free", otpRide.getStatus() == RideStatus.CANCELLED
                && otpRide.getCancellationReason() == CancellationReason.OTP_FAILED
                && otpRide.getCancellationFee().isZero());

        ChennaiWorld w2 = new ChennaiWorld();
        Ride moving = startedRide(w2, w2.arun);
        check("12 in-progress ride cannot be cancelled", throwsA(InvalidRideStatusException.class,
                () -> w2.rides.cancelByCustomer(moving)));
        w2.rides.changeDestination(moving, CHROMEPET);
        check("14 destination changes only once", throwsA(InvalidRideStatusException.class,
                () -> w2.rides.changeDestination(moving, GUINDY)));

        Captain owing = new Captain("Owing", "+91 90000 00099", VELACHERY,
                new Auto("TN-01-A-2222", "RE"), 60, 0, 0, Money.of(540));
        owing.verifyKyc();
        owing.goOnline(VELACHERY, w2.clock.now());
        Ride cash = new Ride(new RideRequest(w2.meena, VELACHERY, GUINDY, VehicleType.AUTO, 1,
                PaymentMethod.CASH, null, w2.clock.now()), "1234", BigDecimal.ONE, null);
        String reason = w2.matching.ineligibilityReason(owing, cash, w2.clock.now());
        check("18 captain owing 540 is not eligible for cash",
                reason != null && reason.startsWith("blocked for cash"));
    }

    private static void paymentsAndBooks() throws Exception {
        ChennaiWorld w = new ChennaiWorld();
        w.imran.topUpWallet(Money.of(50));
        WalletPayment wallet = new WalletPayment(w.imran);
        check("16 low wallet throws, balance untouched",
                throwsA(InsufficientWalletBalanceException.class, () -> wallet.pay(Money.of("238.88")))
                        && w.imran.getWalletBalance().equals(Money.of(50)));
        check("31 payment object is single use", throwsA(IllegalStateException.class,
                () -> wallet.pay(Money.of(1))));

        Ride r = startedRide(w, w.arun);
        w.clock.advanceTo(r.getExpectedDropAt());
        w.rides.endTrip(r);
        w.banks.addOutage("okhdfcbank", w.clock.now(), w.clock.now().plusMinutes(30));
        w.rides.pay(r, PaymentMethod.UPI);
        check("32 pending payment blocks booking", throwsA(PaymentPendingException.class,
                () -> w.rides.bookRide(w.arun, TAMBARAM, CHROMEPET, VehicleType.BIKE, 1)));
        w.rides.pay(r, PaymentMethod.CASH);
        check("17 completed ride cannot be paid again", throwsA(InvalidRideStatusException.class,
                () -> w.rides.pay(r, PaymentMethod.CASH)));
        check("25 books balance", w.earnings.isBalanced() && !w.earnings.getPaidByCustomers().isZero());
    }
}
