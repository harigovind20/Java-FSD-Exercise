# Chennai Ride App

Core Java 17 ride-hailing engine. JDK only, everything in memory.

## Run
    ./build.sh          # Linux / macOS: compile, SelfCheck, simulated day
    build.bat           # Windows
    ./build.sh menu     # interactive console (build.bat menu)

`output.txt` holds the console output. The class diagram is in `class-diagram.md`.

## Where each OOPs concept is used
| Concept | Class and member |
|---|---|
| Encapsulation | `Ride` has private fields and no setters; status changes in `assignCaptain`, `start`, `complete`, `cancel` |
| Abstract classes | `User.getRole`, `Vehicle.baseFare` (and other rates), `Cab.luggageCapacity` |
| Interfaces | `Payable.pay`, `Notifier.notify` |
| Hierarchical inheritance | `Customer`, `Captain` extend `User`; `Bike`, `Auto`, `Cab` extend `Vehicle` |
| Multilevel inheritance | `Vehicle` > `Cab` > `CabEconomy`, `CabPremium` |
| Runtime polymorphism | `Vehicle.calculateBaseFare` calls the overridden rate methods |
| Dynamic dispatch | `PaymentService.pay` calls `payable.pay(amount)` |
| Overloading | `Captain` constructors chained with `this(...)`; `RideService.bookRide`; `Money.of` |
| Composition | `Captain.vehicle` (final) |
| Aggregation | `Ride.captain`, `RideRequest.customer` |
| Immutability | `Money`, `Location`, `FareReceipt` |
| Enums with fields and methods | `VehicleType.canCarry`, `RideStatus.canBeCancelled`, `CaptainStatus.canReceiveOffers`, `PaymentMethod.isDigital`, `CancellationReason.isAllowedFor` |
| static | ID counters in `Customer`, `Captain`, `Ride`; `PlatformRules.GST_PERCENT`, `COMMISSION_PERCENT` |
| Static nested class | `EarningsService.DayEarnings` |
| final | `Money`, `Bike` classes; `Vehicle.calculateBaseFare`; `User.equals`; final fields |
| equals / hashCode / toString | By id: `User`, `Ride`. By value: `Money`, `Location`. By plate: `Vehicle` |
| Custom exceptions | `RideHailingException` and 10 subclasses |
| Narrower throws on override | `WalletPayment.pay`, `UpiPayment.pay`, `CashPayment.pay` |
| Open/closed | `WhatsAppNotifier` is added in `ChennaiWorld`; `RideService` is unaware of it |

## Checked vs unchecked exceptions
`RideHailingException` is checked because a booking refusal, wrong OTP or low wallet is a normal
outcome that the caller must handle. Negative money, a malformed plate or a null location are
programming mistakes, so they throw `IllegalArgumentException` or `IllegalStateException`.

## Design decisions and interpretations
- The hotspot surge (+0.3) applies only during peak hours, following the indentation in the pseudocode.
- "Near pickup" for demand and supply means the 7.5 km match radius.
- A zone counts as congested if either the start or the end of the drive is inside it.
- Distances are straight-line (haversine), rounded to 2 decimals for billing.
- A coupon is marked used only when a discount was applied and the ride was paid.
- Rate cards live only in the vehicle classes; `FareService` keeps one reference vehicle per type for estimates.
- `AbstractPayment` (an addition) holds the use-once rule shared by the three payments.
- The 11:30 PM ride ends after midnight, so the per-day earnings report lists it under 15 December.
