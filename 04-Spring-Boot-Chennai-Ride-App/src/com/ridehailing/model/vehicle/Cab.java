package com.ridehailing.model.vehicle;

public abstract class Cab extends Vehicle {
    protected Cab(String registrationNumber, String model, String colour) {
        super(registrationNumber, model, colour);
    }

    public abstract int luggageCapacity();

    public boolean hasAirConditioning() {
        return true;
    }

    @Override
    public int averageSpeedKmph() {
        return 40;
    }

    @Override
    public int peakSpeedKmph() {
        return 32;
    }

    @Override
    public String toString() {
        return super.toString() + " [AC, " + luggageCapacity() + " bags]";
    }
}
