package com.izimboa.ride.rental;

import com.izimboa.common.CurrentUser;
import com.izimboa.common.Phones;
import com.izimboa.delivery.DeliveryProblem;
import com.izimboa.ride.Texts;
import com.izimboa.ride.setup.RideSetup;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Le catalogue : véhicules proposés par des particuliers ou des partenaires, vérifiés par l'équipe. */
@Service
class RentalCatalog {

    static final int MAX_PHOTO_BYTES = 6 * 1024 * 1024;
    private static final int MAX_PER_OWNER = 20;
    private static final Set<String> CATEGORIES = Set.of("citadine", "berline", "suv", "pickup", "van");
    private static final Set<String> TRANSMISSIONS = Set.of("manual", "automatic");

    private final RentalVehicleRepository vehicles;
    private final RentalPhotoRepository photos;
    private final RentalRepository rentals;
    private final RideSetup setup;
    private final TeamMail mail;
    private final Clock clock;

    RentalCatalog(RentalVehicleRepository vehicles, RentalPhotoRepository photos, RentalRepository rentals, RideSetup setup,
                  TeamMail mail, Clock clock) {
        this.vehicles = vehicles;
        this.photos = photos;
        this.rentals = rentals;
        this.setup = setup;
        this.mail = mail;
        this.clock = clock;
    }

    // ---- Public ----

    /** Fiche publique : ni plaque, ni propriétaire. Prix null = sur devis. */
    record CarView(UUID id, String name, String description, String city, Integer seats, String category, Integer year,
                   String transmission, Boolean airConditioning, RentalVehicle.DriverOption driverOption, Long hourPriceXaf,
                   Long dayPriceXaf, Long monthPriceXaf, Long driverHourXaf, Long driverDayXaf, Long driverMonthXaf,
                   LocalDate availableFrom, LocalDate availableTo, boolean hasPhoto) {}

    /** Avec {@code period}, seulement les véhicules libres du début à la fin. Liste vide tant que la location est fermée. */
    @Transactional(readOnly = true)
    List<CarView> browse(CurrentUser userOrNull, String city, Rental.Period period) {
        if (!setup.rentalsOpenFor(userOrNull)) return List.of();
        LocalDate today = LocalDate.now(clock.withZone(Texts.ZONE));
        var rows = vehicles.findByStatusAndActiveTrueOrderByNameAsc(RentalVehicle.Status.APPROVED).stream()
                .filter(v -> v.availableTo() == null || !v.availableTo().isBefore(today))
                .filter(v -> city == null || city.isBlank() || v.sheet().city().equalsIgnoreCase(city.strip()))
                .toList();
        if (period != null) {
            var free = free(rows, period.start(), period.end(), null);
            rows = rows.stream().filter(v -> free.contains(v.id())).toList();
        }
        var withPhoto = photosOf(rows);
        return rows.stream().map(v -> car(v, withPhoto.getOrDefault(v.id(), Set.of()).contains(RentalPhoto.Kind.VEHICLE))).toList();
    }

    static CarView car(RentalVehicle v, boolean hasPhoto) {
        var s = v.sheet();
        var p = v.prices();
        return new CarView(v.id(), s.name(), s.description(), s.city(), s.seats(), s.category(), s.year(), s.transmission(),
                s.airConditioning(), s.driverOption(), p.hour(), p.day(), p.month(), p.driverHour(), p.driverDay(), p.driverMonth(),
                v.availableFrom(), v.availableTo(), hasPhoto);
    }

    @Transactional(readOnly = true)
    RentalPhoto publicPhoto(UUID id) {
        return vehicles.findById(id).filter(RentalVehicle::visible)
                .flatMap(v -> photos.findById(new RentalPhoto.Key(id, RentalPhoto.Kind.VEHICLE)))
                .orElseThrow(() -> Texts.notFound("Photo introuvable."));
    }

    /** Parmi ces véhicules, ceux qui sont proposés et encore libres sur la période. {@code except} : location à ignorer. */
    Set<UUID> free(Collection<RentalVehicle> rows, Instant start, Instant end, UUID except) {
        if (rows.isEmpty()) return Set.of();
        Map<UUID, Long> held = rentals.holding(rows.stream().map(RentalVehicle::id).toList(), Rental.HOLDING, start, end).stream()
                .filter(r -> !r.id().equals(except))
                .collect(Collectors.groupingBy(Rental::vehicleId, Collectors.counting()));
        return rows.stream().filter(v -> v.offeredFor(start, end) && held.getOrDefault(v.id(), 0L) < v.sheet().units())
                .map(RentalVehicle::id).collect(Collectors.toSet());
    }

    // ---- Propriétaire ----

    record VehicleInput(String name, String description, String city, Integer seats, String category, Integer year,
                        String transmission, Boolean airConditioning, String plate, Integer units, String driverOption,
                        Long hourPriceXaf, Long dayPriceXaf, Long monthPriceXaf, Long driverHourXaf, Long driverDayXaf,
                        Long driverMonthXaf, LocalDate availableFrom, LocalDate availableTo, Boolean active,
                        String ownerName, String ownerPhone) {}

    /** Vue du propriétaire et de l'équipe. {@code missingPhotos} : ce qu'il reste à envoyer avant la vérification. */
    record OwnedView(UUID id, String name, String description, String city, Integer seats, String category, Integer year,
                     String transmission, Boolean airConditioning, String plate, int units, RentalVehicle.DriverOption driverOption,
                     Long hourPriceXaf, Long dayPriceXaf, Long monthPriceXaf, Long driverHourXaf, Long driverDayXaf,
                     Long driverMonthXaf, LocalDate availableFrom, LocalDate availableTo, RentalVehicle.Status status,
                     String reason, boolean active, Set<RentalPhoto.Kind> photos, Set<RentalPhoto.Kind> missingPhotos,
                     UUID ownerId, String ownerName, String ownerPhone) {}

    @Transactional(readOnly = true)
    List<OwnedView> mine(CurrentUser owner) {
        return owned(vehicles.findByOwnerIdOrderByCreatedAtDesc(owner.id()));
    }

    /** Un particulier propose sa voiture : une seule, avec sa plaque et la période où il la prête. */
    @Transactional
    OwnedView offer(CurrentUser owner, VehicleInput in) {
        if (!setup.rentalsOpenFor(owner)) throw Texts.closed();
        if (vehicles.findByOwnerIdOrderByCreatedAtDesc(owner.id()).size() >= MAX_PER_OWNER) {
            throw DeliveryProblem.invalid("Pour proposer plus de " + MAX_PER_OWNER + " véhicules, contactez Izimboa.");
        }
        String name = Texts.required(in.ownerName() != null ? in.ownerName() : owner.name(), 120, "Indiquez votre nom.");
        String phone = Phones.normalize(owner.phone() != null ? owner.phone() : in.ownerPhone())
                .orElseThrow(() -> DeliveryProblem.invalid("Indiquez votre numéro de téléphone."));
        var v = new RentalVehicle(new RentalVehicle.Owner(owner.id(), name, phone), clock.instant());
        fill(v, in);
        return one(vehicles.saveAndFlush(v));
    }

    /** Prix, période et pause changent librement ; un autre changement repasse par la vérification. */
    @Transactional
    OwnedView change(UUID id, CurrentUser owner, VehicleInput in) {
        var v = ownedBy(id, owner);
        var before = v.sheet();
        fill(v, in);
        if (v.status() == RentalVehicle.Status.APPROVED && !before.equals(v.sheet())) {
            v.status(RentalVehicle.Status.PENDING, null, clock.instant());
            mail.vehicleToReview(v);
        }
        return one(v);
    }

    @Transactional
    OwnedView photo(UUID id, CurrentUser owner, RentalPhoto.Kind kind, byte[] data) {
        var v = ownedBy(id, owner);
        store(v, kind, data);
        if (v.status() == RentalVehicle.Status.APPROVED) {
            v.status(RentalVehicle.Status.PENDING, null, clock.instant());
            mail.vehicleToReview(v);
        }
        return one(v);
    }

    @Transactional
    OwnedView submit(UUID id, CurrentUser owner) {
        var v = ownedBy(id, owner);
        if (!one(v).missingPhotos().isEmpty()) {
            throw DeliveryProblem.invalid("Ajoutez la photo du véhicule, de la carte grise et de votre carte d'identité.");
        }
        if (v.status() == RentalVehicle.Status.DRAFT || v.status() == RentalVehicle.Status.REFUSED) {
            v.status(RentalVehicle.Status.PENDING, null, clock.instant());
            mail.vehicleToReview(v);
        }
        return one(v);
    }

    // ---- Équipe ----

    @Transactional(readOnly = true)
    List<OwnedView> all() {
        return owned(vehicles.findTop300ByOrderByUpdatedAtDesc());
    }

    /** Véhicule d'un partenaire ({@code id} null : nouveau), ou correction d'une fiche. */
    @Transactional
    OwnedView save(UUID id, VehicleInput in) {
        var v = id == null ? new RentalVehicle(null, clock.instant()) : load(id);
        fill(v, in);
        return one(vehicles.saveAndFlush(v));
    }

    @Transactional
    OwnedView staffPhoto(UUID id, RentalPhoto.Kind kind, byte[] data) {
        var v = load(id);
        store(v, kind, data);
        return one(v);
    }

    @Transactional
    OwnedView decide(UUID id, boolean approve, String reason) {
        var v = load(id);
        if (approve) {
            if (v.ownerId() != null && !one(v).missingPhotos().isEmpty()) throw DeliveryProblem.invalid("Il manque des photos dans ce dossier.");
            v.status(RentalVehicle.Status.APPROVED, null, clock.instant());
        } else {
            v.status(RentalVehicle.Status.REFUSED, Texts.required(reason, 300, "Indiquez le motif : il sera montré au propriétaire."), clock.instant());
        }
        return one(v);
    }

    @Transactional(readOnly = true)
    RentalPhoto anyPhoto(UUID id, RentalPhoto.Kind kind) {
        return photos.findById(new RentalPhoto.Key(id, kind)).orElseThrow(() -> Texts.notFound("Photo introuvable."));
    }

    // ---- Interne ----

    RentalVehicle load(UUID id) {
        return vehicles.findById(id).orElseThrow(() -> Texts.notFound("Véhicule introuvable."));
    }

    private RentalVehicle ownedBy(UUID id, CurrentUser owner) {
        return vehicles.findById(id).filter(v -> owner.id().equals(v.ownerId())).orElseThrow(() -> Texts.notFound("Véhicule introuvable."));
    }

    private void fill(RentalVehicle v, VehicleInput in) {
        boolean owned = v.ownerId() != null;
        RentalVehicle.DriverOption option;
        try {
            option = RentalVehicle.DriverOption.valueOf(in.driverOption() == null ? "OPTIONAL" : in.driverOption());
        } catch (IllegalArgumentException e) {
            throw DeliveryProblem.invalid("Choix du chauffeur inconnu.");
        }
        if (in.category() != null && !CATEGORIES.contains(in.category())) throw DeliveryProblem.invalid("Type de véhicule inconnu.");
        if (in.transmission() != null && !TRANSMISSIONS.contains(in.transmission())) throw DeliveryProblem.invalid("Boîte de vitesses inconnue.");
        if (in.seats() != null && (in.seats() < 1 || in.seats() > 80)) throw DeliveryProblem.invalid("Nombre de places invalide.");
        int maxYear = LocalDate.now(clock.withZone(Texts.ZONE)).getYear() + 1;
        if (in.year() != null && (in.year() < 1980 || in.year() > maxYear)) throw DeliveryProblem.invalid("Année invalide.");
        for (Long p : new Long[] {in.hourPriceXaf(), in.dayPriceXaf(), in.monthPriceXaf()}) {
            if (p != null && p <= 0) throw DeliveryProblem.invalid("Prix invalide.");
        }
        for (Long p : new Long[] {in.driverHourXaf(), in.driverDayXaf(), in.driverMonthXaf()}) {
            if (p != null && p < 0) throw DeliveryProblem.invalid("Prix du chauffeur invalide.");
        }
        if (in.availableFrom() != null && in.availableTo() != null && in.availableTo().isBefore(in.availableFrom())) {
            throw DeliveryProblem.invalid("La fin de la période est avant le début.");
        }
        if (owned && (in.availableFrom() == null || in.availableTo() == null)) {
            throw DeliveryProblem.invalid("Indiquez du quand au quand vous prêtez votre véhicule.");
        }
        if (owned && in.hourPriceXaf() == null && in.dayPriceXaf() == null && in.monthPriceXaf() == null) {
            throw DeliveryProblem.invalid("Indiquez au moins un prix : à l'heure, au jour ou au mois.");
        }
        String plate = owned ? Texts.required(in.plate(), 20, "Indiquez la plaque d'immatriculation.") : Texts.clean(in.plate(), 20);
        int units = owned || in.units() == null ? 1 : in.units();
        if (units < 1) throw DeliveryProblem.invalid("Nombre de véhicules invalide.");
        v.describe(new RentalVehicle.Sheet(Texts.required(in.name(), 80, "Indiquez la marque et le modèle."),
                        Texts.clean(in.description(), 500), Texts.required(in.city(), 60, "Indiquez la ville."), in.seats(), in.category(),
                        in.year(), in.transmission(), in.airConditioning(), plate == null ? null : plate.toUpperCase(Locale.ROOT), units, option),
                new RentalVehicle.Prices(in.hourPriceXaf(), in.dayPriceXaf(), in.monthPriceXaf(), in.driverHourXaf(),
                        in.driverDayXaf(), in.driverMonthXaf()),
                in.availableFrom(), in.availableTo(), in.active() == null || in.active(), clock.instant());
    }

    private void store(RentalVehicle v, RentalPhoto.Kind kind, byte[] data) {
        if (data == null || data.length < 12) throw DeliveryProblem.invalid("Photo illisible : reprenez-la.");
        if (data.length > MAX_PHOTO_BYTES) throw DeliveryProblem.invalid("Photo trop lourde (6 Mo au plus).");
        String real = imageType(data);
        if (real == null) throw DeliveryProblem.invalid("Format de photo non pris en charge (JPEG, PNG ou WebP).");
        photos.saveAndFlush(new RentalPhoto(v.id(), kind, real, data, clock.instant()));
    }

    /** D'après le contenu, jamais d'après ce qu'annonce l'envoi : cette image est ensuite servie publiquement. */
    static String imageType(byte[] b) {
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "image/jpeg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        return null;
    }

    private Map<UUID, Set<RentalPhoto.Kind>> photosOf(Collection<RentalVehicle> rows) {
        var out = new HashMap<UUID, Set<RentalPhoto.Kind>>();
        if (rows.isEmpty()) return out;
        for (var p : photos.present(rows.stream().map(RentalVehicle::id).toList())) {
            out.computeIfAbsent(p.vehicleId(), k -> EnumSet.noneOf(RentalPhoto.Kind.class)).add(p.kind());
        }
        return out;
    }

    private OwnedView one(RentalVehicle v) { return owned(List.of(v)).getFirst(); }

    private List<OwnedView> owned(List<RentalVehicle> rows) {
        var all = photosOf(rows);
        return rows.stream().map(v -> {
            var s = v.sheet();
            var p = v.prices();
            Set<RentalPhoto.Kind> have = all.getOrDefault(v.id(), Set.of());
            Set<RentalPhoto.Kind> missing = v.ownerId() == null ? Set.of() : EnumSet.allOf(RentalPhoto.Kind.class).stream()
                    .filter(k -> !have.contains(k)).collect(Collectors.toCollection(java.util.TreeSet::new));
            return new OwnedView(v.id(), s.name(), s.description(), s.city(), s.seats(), s.category(), s.year(), s.transmission(),
                    s.airConditioning(), s.plate(), s.units(), s.driverOption(), p.hour(), p.day(), p.month(), p.driverHour(),
                    p.driverDay(), p.driverMonth(), v.availableFrom(), v.availableTo(), v.status(), v.reason(), v.active(), have,
                    missing, v.ownerId(), v.ownerName(), v.ownerPhone());
        }).toList();
    }
}
