package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;

import java.util.Objects;
import java.util.regex.Pattern;

public abstract class User {
    private static final Pattern PHONE = Pattern.compile("\\+91 \\d{5} \\d{5}");

    private final String id;
    private final String name;
    private final String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location location) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank");
        }
        if (phone == null || !PHONE.matcher(phone).matches()) {
            throw new IllegalArgumentException("Phone must look like +91 98401 23456: " + phone);
        }
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.location = Objects.requireNonNull(location, "location");
    }

    public abstract String getRole();

    protected final void moveTo(Location newLocation) {
        this.location = Objects.requireNonNull(newLocation, "location");
    }

    protected final void restoreRatings(int count, int total) {
        if (count < 0 || total < count || total > count * 5) {
            throw new IllegalArgumentException("Inconsistent past ratings");
        }
        this.ratingCount = count;
        this.ratingTotal = total;
    }

    public final void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating must be 1 to 5 stars");
        }
        ratingCount++;
        ratingTotal += stars;
    }

    public final double getAverageRating() {
        return ratingCount == 0 ? 0 : (double) ratingTotal / ratingCount;
    }

    public final int getRatingCount() {
        return ratingCount;
    }

    public final String getId() {
        return id;
    }

    public final String getName() {
        return name;
    }

    public final String getPhone() {
        return phone;
    }

    public final Location getLocation() {
        return location;
    }

    @Override
    public final boolean equals(Object o) {
        return this == o || (o instanceof User u && id.equals(u.id));
    }

    @Override
    public final int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return getRole() + " " + name + " (" + id + ")";
    }
}
