package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.util.Comparator;
import java.util.List;

public class RatingService {
    private final CaptainService captains;

    public RatingService(CaptainService captains) {
        this.captains = captains;
    }

    private static void checkStars(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating must be 1 to 5 stars");
        }
    }

    /** The customer rates the captain. */
    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        checkStars(stars);
        ride.markCaptainRated();
        ride.getCaptain().receiveRating(stars);
    }

    /** The captain rates the customer. */
    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        checkStars(stars);
        ride.markCustomerRated();
        ride.getRequest().customer().receiveRating(stars);
    }

    public List<Captain> leaderboard() {
        Comparator<Captain> order = Comparator.comparingDouble(Captain::getAverageRating).reversed()
                .thenComparing(Captain::getRatingCount, Comparator.reverseOrder())
                .thenComparing(Captain::getId);
        return captains.all().stream().sorted(order).toList();
    }

    public List<Captain> flaggedCaptains() {
        return captains.all().stream().filter(Captain::isFlagged).toList();
    }
}
