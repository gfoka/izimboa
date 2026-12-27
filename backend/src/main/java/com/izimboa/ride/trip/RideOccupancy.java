package com.izimboa.ride.trip;

import com.izimboa.delivery.CourierOccupancy;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Les chauffeurs en course, ou qui ont une course proposée, ne reçoivent pas de colis. */
@Component
class RideOccupancy implements CourierOccupancy {

    private final RideRepository rides;
    private final RideOfferRepository offers;

    RideOccupancy(RideRepository rides, RideOfferRepository offers) {
        this.rides = rides;
        this.offers = offers;
    }

    @Override
    public Set<UUID> occupied() {
        var all = new HashSet<>(rides.driversIn(Ride.WITH_DRIVER));
        offers.findByStatus(RideOffer.Status.OFFERED).forEach(o -> all.add(o.driverId()));
        return all;
    }

    @Override
    public boolean isWorking(UUID courierId) {
        return rides.findFirstByDriverIdAndStatusIn(courierId, Ride.WITH_DRIVER).isPresent();
    }
}
