package com.ridehailing.model.vehicle;

import com.ridehailing.model.common.Money;

import java.util.regex.Pattern;

public abstract class Vehicle {
    private static final Pattern PLATE = Pattern.compile("TN-\\d{2}-[A-Z]{1,2}-\\d{4}");

    private final String registrationNumber;
    private final String model;
    private final String colour;

    protected Vehicle(String registrationNumber, String model) {
        this(registrationNumber, model, "White");
    }

    protected Vehicle(String registrationNumber, String model, String colour) {
        if (registrationNumber == null || !PLATE.matcher(registrationNumber).matches()) {
            throw new IllegalArgumentException("Not a Tamil Nadu number plate: " + registrationNumber);
        }
        if (model == null || model.isBlank() || colour == null || colour.isBlank()) {
            throw new IllegalArgumentException("Model and colour are required");
        }
        this.registrationNumber = registrationNumber;
        this.model = model;
        this.colour = colour;
    }

    public abstract VehicleType getType();

    public abstract Money baseFare();

    public abstract Money perKmRate();

    public abstract Money perMinuteRate();

    public abstract Money minimumFare();

    public abstract int seatCapacity();

    public abstract int averageSpeedKmph();

    public abstract int peakSpeedKmph();

    /** Written once; the overridden rate methods make it behave differently per vehicle. */
    public final Money calculateBaseFare(double distanceKm, long minutes) {
        return baseFare()
                .plus(perKmRate().times(distanceKm))
                .plus(perMinuteRate().times(minutes))
                .max(minimumFare());
    }

    public final long travelMinutes(double km, boolean peakHour, boolean congestedZone) {
        double speed = peakHour ? peakSpeedKmph() : averageSpeedKmph();
        if (peakHour && congestedZone) {
            speed *= 0.6;
        }
        return Math.max(1, (long) Math.ceil(km / speed * 60 - 1e-9));
    }

    public final String getRegistrationNumber() {
        return registrationNumber;
    }

    public final String getModel() {
        return model;
    }

    public final String getColour() {
        return colour;
    }

    @Override
    public final boolean equals(Object o) {
        return this == o || (o instanceof Vehicle v && registrationNumber.equals(v.registrationNumber));
    }

    @Override
    public final int hashCode() {
        return registrationNumber.hashCode();
    }

    @Override
    public String toString() {
        return getType().displayName() + " " + colour + " " + model + " (" + registrationNumber + ")";
    }
}
