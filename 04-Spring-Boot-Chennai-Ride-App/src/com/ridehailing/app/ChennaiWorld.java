package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.BankNetwork;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

import static com.ridehailing.model.common.ChennaiPlaces.*;

/** Wires the services together and seeds the city. */
public class ChennaiWorld {
    public final SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 14, 8, 30));
    public final Random random = new Random(42);
    public final BankNetwork banks = new BankNetwork();
    public final NotificationLog notifications = new NotificationLog();
    public final CustomerService customers = new CustomerService();
    public final CaptainService captains = new CaptainService();
    public final FareService fares = new FareService();
    public final EarningsService earnings = new EarningsService();
    public final MatchingService matching = new MatchingService(captains, fares, clock);
    public final PaymentService payments = new PaymentService(banks, earnings, clock, random);
    public final RatingService ratings = new RatingService(captains);
    public final RideService rides = new RideService(clock, captains, fares, matching, payments,
            List.of(new PushNotifier(notifications), new SmsNotifier(notifications),
                    new WhatsAppNotifier(notifications)), random);

    public final Customer arun = customers.register(
            new Customer("Arun", "+91 98401 23456", EGMORE, "arun@okhdfcbank"));
    public final Customer divya = customers.register(
            new Customer("Divya", "+91 98402 34567", T_NAGAR, "divya@oksbi"));
    public final Customer imran = customers.register(
            new Customer("Imran", "+91 98403 45678", ADYAR, "imran@okaxis"));
    public final Customer meena = customers.register(
            new Customer("Meena", "+91 98404 56789", VELACHERY, "meena@okicici"));

    public final Captain murugan = captains.register(new Captain("Murugan", "+91 90000 00001", T_NAGAR,
            new Bike("TN-09-AB-1234", "Splendor", "Black")));
    public final Captain prakash = captains.register(new Captain("Prakash", "+91 90000 00002", ADYAR,
            new Bike("TN-07-CD-2345", "Pulsar")));
    public final Captain selvam = captains.register(new Captain("Selvam", "+91 90000 00003", ANNA_NAGAR,
            new Auto("TN-01-E-3456", "Bajaj RE", "Yellow"), 60, 8, 36, Money.of(470)));
    public final Captain anand = captains.register(new Captain("Anand", "+91 90000 00004", GUINDY,
            new Auto("TN-10-F-4567", "Piaggio Ape", "Yellow"), 60, 5, 18, Money.ZERO));
    public final Captain karthik = captains.register(new Captain("Karthik", "+91 90000 00005", CHENNAI_CENTRAL,
            new CabEconomy("TN-02-GH-5678", "Swift Dzire"), 15));
    public final Captain senthil = captains.register(new Captain("Senthil", "+91 90000 00006", EGMORE,
            new CabEconomy("TN-11-J-6789", "Aura", "Silver")));
    public final Captain joseph = captains.register(new Captain("Joseph", "+91 90000 00007", MYLAPORE,
            new CabPremium("TN-14-KL-7890", "Innova", "Grey")));
    public final Captain farook = captains.register(new Captain("Farook", "+91 90000 00008", ANNA_NAGAR,
            new CabPremium("TN-22-M-8901", "Ertiga")));

    public ChennaiWorld() {
        arun.topUpWallet(Money.of(2000));
        divya.topUpWallet(Money.of(500));
        // Farook's KYC is left pending on purpose
        for (Captain c : captains.all()) {
            if (c != farook) {
                c.verifyKyc();
                try {
                    c.goOnline(c.getLocation(), clock.now());
                } catch (CaptainNotEligibleException e) {
                    throw new IllegalStateException("Seed data is wrong", e);
                }
            }
        }
    }
}
