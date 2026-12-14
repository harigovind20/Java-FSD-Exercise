package com.ridehailing.model.common;

import java.util.Objects;

/** Immutable named point. Equality is by coordinates; the name is only a label. */
public final class Location {
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final String name;
    private final double latitude;
    private final double longitude;

    public Location(String name, double latitude, double longitude) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Location needs a name");
        }
        if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new IllegalArgumentException("Coordinates out of range");
        }
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    /** Haversine straight-line distance in km. */
    public double distanceTo(Location other) {
        Objects.requireNonNull(other, "location");
        double dLat = Math.toRadians(other.latitude - latitude);
        double dLon = Math.toRadians(other.longitude - longitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(other.latitude))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    public boolean isWithinKm(Location other, double km) {
        return distanceTo(other) <= km;
    }

    public boolean isWithinMeters(Location other, double meters) {
        return isWithinKm(other, meters / 1000.0);
    }

    /** A point the given fraction (0 to 1) of the way towards dest. */
    public Location pointTowards(Location dest, double fraction, String pointName) {
        double f = Math.max(0, Math.min(1, fraction));
        return new Location(pointName,
                latitude + (dest.latitude - latitude) * f,
                longitude + (dest.longitude - longitude) * f);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Location l
                && Double.compare(latitude, l.latitude) == 0
                && Double.compare(longitude, l.longitude) == 0);
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude);
    }

    @Override
    public String toString() {
        return name;
    }
}
