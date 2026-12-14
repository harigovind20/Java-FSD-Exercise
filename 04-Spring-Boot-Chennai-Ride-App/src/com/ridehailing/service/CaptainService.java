package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.PlatformRules;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CaptainService {
    private final List<Captain> captains = new ArrayList<>();

    public Captain register(Captain captain) {
        captains.add(captain);
        return captain;
    }

    public List<Captain> all() {
        return Collections.unmodifiableList(captains);
    }

    /** Free captains of one type within the match radius: the "supply" used for surge. */
    public List<Captain> freeCaptainsNear(VehicleType type, Location point, LocalDateTime now) {
        return captains.stream()
                .filter(c -> c.getStatus().canReceiveOffers())
                .filter(c -> !c.getFreeSince().isAfter(now))
                .filter(c -> c.getVehicle().getType() == type)
                .filter(c -> c.getLocation().isWithinKm(point, PlatformRules.MATCH_RADIUS_KM))
                .toList();
    }
}
