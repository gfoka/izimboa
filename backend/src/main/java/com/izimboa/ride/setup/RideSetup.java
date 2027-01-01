package com.izimboa.ride.setup;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.ServiceStates;
import com.izimboa.common.ServiceStates.State;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.ride.Category;
import com.izimboa.ride.Texts;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Réglages de Course : ouverture, part du chauffeur, prix. Rien n'est fixé d'avance dans le code. */
@Service
public class RideSetup {

    private final RideSettingsRepository settings;
    private final RideTariffRepository tariffs;
    private final ServiceStates services;
    private final Clock clock;

    RideSetup(RideSettingsRepository settings, RideTariffRepository tariffs, ServiceStates services, Clock clock) {
        this.settings = settings;
        this.tariffs = tariffs;
        this.services = services;
        this.clock = clock;
    }

    /** L'équipe peut essayer le service même fermé ({@code user} null : visiteur sans compte). */
    @Transactional(readOnly = true)
    public boolean ridesOpenFor(CurrentUser user) {
        return load().ridesOpen() || user != null && user.isStaff();
    }

    @Transactional(readOnly = true)
    public boolean rentalsOpenFor(CurrentUser user) {
        return load().rentalsOpen() || user != null && user.isStaff();
    }

    /** Les livreurs peuvent demander à devenir chauffeurs, éventuellement avant l'ouverture des courses. */
    @Transactional(readOnly = true)
    public boolean driversOpenFor(CurrentUser user) {
        return load().driversOpen() || ridesOpenFor(user);
    }

    /** Prix d'un trajet et part du chauffeur. */
    public record Price(long priceXaf, long driverEarningXaf) {}

    /** Vide si la catégorie est désactivée, sans prix, ou si la part du chauffeur n'est pas fixée. */
    @Transactional(readOnly = true)
    public Optional<Price> price(Category category, int distanceMeters) {
        Integer share = load().driverSharePercent();
        if (share == null) return Optional.empty();
        return tariffs.findById(category).filter(t -> t.active() && t.priced()).map(t -> {
            long price = t.price(distanceMeters);
            return new Price(price, Math.round(price * share / 100.0));
        });
    }

    /**
     * Ce que lisent les applications au démarrage. Sans prix fixé, les trajets restent fermés. {@code testing} : service fermé au public, mais visible par ce
     * membre de l'équipe. Un service fermé n'apparaît pas ; {@code eat} : Manger.
     */
    record ConfigView(boolean ridesOpen, boolean rentalsOpen, boolean testing, State eat, List<Category> categories) {}

    @Transactional(readOnly = true)
    ConfigView config(CurrentUser user) {
        var s = load();
        var categories = Arrays.stream(Category.values()).filter(c -> price(c, 1000).isPresent()).toList();
        boolean staff = user != null && user.isStaff();
        return new ConfigView((s.ridesOpen() || staff) && !categories.isEmpty(), s.rentalsOpen() || staff,
                staff && !(s.ridesOpen() && s.rentalsOpen()), services.of(ServiceStates.EAT), categories);
    }

    // ---- Administration ----

    record TariffView(Category category, boolean active, Long baseXaf, Long perKmXaf, Long minimumXaf) {}

    record SetupView(boolean ridesOpen, boolean rentalsOpen, boolean driversOpen, State eat, Integer driverSharePercent, List<TariffView> tariffs) {}

    @Transactional(readOnly = true)
    SetupView view() {
        var s = load();
        return new SetupView(s.ridesOpen(), s.rentalsOpen(), s.driversOpen(), services.of(ServiceStates.EAT), s.driverSharePercent(), Arrays.stream(Category.values())
                .map(c -> tariffs.findById(c).orElseThrow())
                .map(t -> new TariffView(t.category(), t.active(), t.baseXaf(), t.perKmXaf(), t.minimumXaf())).toList());
    }

    @Transactional
    SetupView update(SetupView in, CurrentUser admin) {
        if (in.driverSharePercent() != null && (in.driverSharePercent() < 1 || in.driverSharePercent() > 100)) {
            throw DeliveryProblem.invalid("La part du chauffeur est un pourcentage entre 1 et 100.");
        }
        for (var t : in.tariffs() == null ? List.<TariffView>of() : in.tariffs()) {
            if (t.category() == null) throw DeliveryProblem.invalid("Catégorie de véhicule manquante.");
            if (negative(t.baseXaf()) || negative(t.perKmXaf()) || t.minimumXaf() != null && t.minimumXaf() <= 0) {
                throw DeliveryProblem.invalid("Prix invalide.");
            }
            var row = tariffs.findById(t.category()).orElseThrow();
            row.update(t.active(), t.baseXaf(), t.perKmXaf(), t.minimumXaf());
            if (t.active() && !row.priced()) {
                throw DeliveryProblem.invalid("Fixez les trois prix avant de proposer cette catégorie.");
            }
        }
        if (in.eat() == State.OPEN) throw DeliveryProblem.invalid("Manger n'est pas encore développé : annoncez-le « Bientôt » ou masquez-le.");
        tariffs.flush();
        load().update(in.ridesOpen(), in.rentalsOpen(), in.driversOpen(), in.driverSharePercent(), admin.id(), clock.instant());
        settings.flush();
        if (in.eat() != null) services.set(ServiceStates.EAT, in.eat(), admin.id());
        return view();
    }

    private static boolean negative(Long v) { return v != null && v < 0; }

    private RideSettings load() {
        return settings.findById(RideSettings.ID).orElseThrow(() -> Texts.notFound("Réglages de Course absents."));
    }
}
