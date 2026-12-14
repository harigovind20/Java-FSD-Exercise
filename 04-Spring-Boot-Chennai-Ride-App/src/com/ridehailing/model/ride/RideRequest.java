package com.ridehailing.model.ride;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;

/** What the customer asked for. The coupon is null when none was given. */
public record RideRequest(Customer customer, Location pickup, Location drop, VehicleType vehicleType,
                          int passengers, PaymentMethod paymentMethod, String coupon,
                          LocalDateTime requestedAt) {
}
