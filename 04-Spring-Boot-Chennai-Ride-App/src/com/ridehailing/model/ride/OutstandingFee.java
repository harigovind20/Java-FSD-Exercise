package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

/** A fee carried to the next paid ride; it belongs to the captain who lost time. */
public record OutstandingFee(Money amount, Captain captain, String rideId, String reason) {
}
