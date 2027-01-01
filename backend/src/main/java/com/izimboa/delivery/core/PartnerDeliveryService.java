package com.izimboa.delivery.core;

import com.izimboa.common.Phones;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.delivery.PartnerDeliveries;
import com.izimboa.delivery.account.ParcelEraser;
import com.izimboa.delivery.geo.GeoPoint;
import com.izimboa.delivery.pricing.PricingService;
import com.izimboa.delivery.pricing.Quote;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PartnerDeliveryService implements PartnerDeliveries {

    private final DeliveryRepository repository;
    private final PricingService pricing;
    private final IdentifierGenerator identifiers;
    private final ParcelEraser eraser;
    private final Clock clock;

    PartnerDeliveryService(DeliveryRepository repository, PricingService pricing, IdentifierGenerator identifiers, ParcelEraser eraser, Clock clock) {
        this.repository = repository;
        this.pricing = pricing;
        this.identifiers = identifiers;
        this.eraser = eraser;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public <K> Map<K, Fee> fees(Map<K, GeoPoint> pickups, GeoPoint dropoff) {
        var tariff = pricing.currentTariff();
        var out = new HashMap<K, Fee>();
        pickups.forEach((key, from) -> pricing.distanceWithinCity(from, dropoff).ifPresent(meters -> {
            var quote = tariff.quote(meters, false, 0);
            if (!quote.onRequest()) out.put(key, new Fee(meters, quote.courseFee()));
        }));
        return out;
    }

    /** Pas de message « livraison créée » au destinataire : il suit déjà sa commande dans l'application. */
    @Override
    @Transactional
    public UUID create(Order o) {
        var existing = repository.findBySenderIdAndIdempotencyKey(o.partnerId(), o.key());
        if (existing.isPresent()) return existing.get().getId();
        int meters = pricing.quote(o.pickup().at(), o.dropoff().at(), false, 0).distanceMeters();
        // Prix déjà annoncé au client, sans commission sur l'encaissement : le service partenaire a la sienne.
        var quote = new Quote(meters, false, o.feeXaf(), 0, 0, o.feeXaf());
        var details = new Delivery.Details(stop(o.pickup()), phone(o.pickup()), stop(o.dropoff()), o.recipientName(),
                phone(o.dropoff()), o.description(), false, o.cashXaf());
        return repository.save(Delivery.create(identifiers.next(), o.partnerId(), o.key(), details, quote, clock.instant())).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<State> state(UUID deliveryId) {
        return repository.findById(deliveryId).map(d -> new State(d.getReference(), d.getStatus().name(),
                d.getStatus().isFinal() ? null : d.getHandoverCode(), d.getCourierId()));
    }

    @Override
    @Transactional
    public void cancel(UUID deliveryId, String reason, UUID actor) {
        var d = repository.findById(deliveryId).orElseThrow(DeliveryProblem::notFound);
        d.cancel(reason, actor, clock.instant());
        repository.saveAndFlush(d);
    }

    @Override
    @Transactional
    public void forget(UUID deliveryId) { eraser.eraseOne(deliveryId); }

    @Override
    @Transactional
    public void forgetAll(UUID partnerId) { eraser.eraseSentBy(partnerId); }

    private static Delivery.Stop stop(Stop s) {
        return new Delivery.Stop(s.at().lat(), s.at().lng(), s.address(), s.landmark());
    }

    private static String phone(Stop s) {
        return Phones.normalize(s.phone()).orElseThrow(() -> DeliveryProblem.invalid("Numéro de téléphone invalide."));
    }
}
