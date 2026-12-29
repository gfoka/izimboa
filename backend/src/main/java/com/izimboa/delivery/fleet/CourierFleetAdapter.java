package com.izimboa.delivery.fleet;

import com.izimboa.delivery.CourierFleet;
import com.izimboa.delivery.core.DeliveryAssignments;
import com.izimboa.delivery.courier.CourierService;
import com.izimboa.delivery.dispatch.DispatchService;
import com.izimboa.delivery.onboarding.OnboardingService;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class CourierFleetAdapter implements CourierFleet {

    private final CourierService couriers;
    private final DeliveryAssignments deliveries;
    private final DispatchService dispatch;
    private final OnboardingService onboarding;

    CourierFleetAdapter(CourierService couriers, DeliveryAssignments deliveries, DispatchService dispatch,
                        OnboardingService onboarding) {
        this.couriers = couriers;
        this.deliveries = deliveries;
        this.dispatch = dispatch;
        this.onboarding = onboarding;
    }

    @Override
    public List<Located> online() {
        return couriers.onlineWithFreshPosition().stream()
                .map(c -> new Located(c.courierId(), c.position().lat(), c.position().lng())).toList();
    }

    @Override
    public Set<UUID> occupiedByDeliveries() {
        var all = new HashSet<>(deliveries.busyCouriers());
        all.addAll(dispatch.couriersWithOffer());
        return all;
    }

    @Override
    public boolean hasActiveDelivery(UUID courierId) {
        return deliveries.activeFor(courierId).isPresent();
    }

    @Override
    public Optional<Position> livePosition(UUID courierId) {
        return couriers.livePosition(courierId).map(p -> new Position(p.lat(), p.lng(), p.accuracyMeters(), p.at()));
    }

    @Override
    public Optional<Identity> identity(UUID courierId) {
        return onboarding.identity(courierId);
    }

    @Override
    public boolean canCarryPeople(UUID courierId, boolean reviewed) {
        return onboarding.canCarryPeople(courierId, reviewed);
    }

    @Override
    public void rideDocumentsReviewed(UUID courierId) {
        onboarding.markRideDocumentsReviewed(courierId);
    }

    @Override
    public void lock(UUID courierId) {
        couriers.lock(courierId);
    }
}
