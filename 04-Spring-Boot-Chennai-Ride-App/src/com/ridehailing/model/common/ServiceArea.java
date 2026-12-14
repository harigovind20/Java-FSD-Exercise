package com.ridehailing.model.common;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Chennai Metro boundaries, hotspots, congested zones and time-of-day windows. */
public final class ServiceArea {
    private static final List<Location> HOTSPOTS = List.of(
            ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.CHENNAI_AIRPORT);
    private static final List<Location> CONGESTED = List.of(
            ChennaiPlaces.T_NAGAR, ChennaiPlaces.KOYAMBEDU, ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR);

    private ServiceArea() {
    }

    public static boolean contains(Location l) {
        return l.getLatitude() >= 12.80 && l.getLatitude() <= 13.20
                && l.getLongitude() >= 80.00 && l.getLongitude() <= 80.32;
    }

    public static boolean isHotspot(Location l) {
        return HOTSPOTS.stream().anyMatch(h -> h.isWithinKm(l, 1.5));
    }

    public static boolean isCongested(Location l) {
        return CONGESTED.stream().anyMatch(c -> c.isWithinKm(l, 3.0));
    }

    public static boolean isPeakHour(LocalDateTime at) {
        LocalTime t = at.toLocalTime();
        return between(t, 8, 11) || between(t, 17, 21);
    }

    public static boolean isNight(LocalDateTime at) {
        return at.getHour() >= 23 || at.getHour() < 5;
    }

    private static boolean between(LocalTime t, int from, int to) {
        return !t.isBefore(LocalTime.of(from, 0)) && t.isBefore(LocalTime.of(to, 0));
    }
}
