package com.izimboa.delivery.geo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Index local des quartiers et lieux connus de Douala et Yaoundé (décision 77) : carrefours, ronds-points,
 * marchés, stations-service, pharmacies, écoles, églises… tirés d'OpenStreetMap (service Overpass) au démarrage
 * puis chaque semaine, et gardés en mémoire. Il permet des suggestions pendant la saisie, sans interroger
 * Nominatim à chaque lettre, et il trouve les repères que Nominatim classe mal (« carrefour Kotto »).
 */
@Component
public class LocalPlaces {

    /** Une ville desservie et le rectangle où chercher ses lieux (sud, ouest, nord, est). */
    record City(String name, double south, double west, double north, double east) {
        boolean contains(double lat, double lng) {
            return lat >= south && lat <= north && lng >= west && lng <= east;
        }
    }

    static final List<City> CITIES = List.of(
            new City("Douala", 3.95, 9.62, 4.16, 9.86),
            new City("Yaoundé", 3.77, 11.43, 3.96, 11.60));

    /** Un lieu de l'index : nom affiché, mots normalisés, nature (« Quartier », « Pharmacie »…), ville. */
    record Entry(String name, String norm, List<String> words, String kind, int rank, String area, String city,
                 double lat, double lng) {}

    private static final Logger log = LoggerFactory.getLogger(LocalPlaces.class);
    private static final Duration MAX_AGE = Duration.ofDays(7);

    /** Mots qui décrivent un lieu sans le nommer : ils départagent, mais ne sont pas exigés. */
    private static final Set<String> GENERIC = Set.of("carrefour", "carref", "carr", "rond", "point", "rondpoint", "rue",
            "avenue", "av", "boulevard", "bd", "quartier", "qt", "pres", "de", "du", "des", "la", "le", "les", "l", "d", "a",
            "au", "aux", "face", "derriere", "cote", "vers", "entree", "en", "et", "station", "marche", "pharmacie",
            "ecole", "eglise", "hotel", "lycee", "college", "total", "tradex", "camtel", "orange", "mtn");

    private static final Map<String, String> KINDS = Map.ofEntries(
            Map.entry("place=suburb", "Quartier"), Map.entry("place=quarter", "Quartier"),
            Map.entry("place=neighbourhood", "Quartier"), Map.entry("place=locality", "Lieu-dit"),
            Map.entry("place=village", "Village"), Map.entry("place=hamlet", "Lieu-dit"),
            Map.entry("junction=roundabout", "Rond-point"), Map.entry("junction=yes", "Carrefour"),
            Map.entry("amenity=marketplace", "Marché"), Map.entry("amenity=fuel", "Station-service"),
            Map.entry("amenity=pharmacy", "Pharmacie"), Map.entry("amenity=hospital", "Hôpital"),
            Map.entry("amenity=clinic", "Clinique"), Map.entry("amenity=school", "École"),
            Map.entry("amenity=college", "Lycée ou collège"), Map.entry("amenity=university", "Université"),
            Map.entry("amenity=bank", "Banque"), Map.entry("amenity=place_of_worship", "Lieu de culte"),
            Map.entry("amenity=police", "Police"), Map.entry("amenity=bus_station", "Gare routière"),
            Map.entry("amenity=post_office", "Poste"), Map.entry("amenity=townhall", "Mairie"),
            Map.entry("amenity=restaurant", "Restaurant"), Map.entry("amenity=fast_food", "Restauration rapide"),
            Map.entry("amenity=cafe", "Café"), Map.entry("amenity=bar", "Bar"),
            Map.entry("shop=supermarket", "Supermarché"), Map.entry("shop=mall", "Centre commercial"),
            Map.entry("shop=department_store", "Centre commercial"), Map.entry("tourism=hotel", "Hôtel"),
            Map.entry("leisure=stadium", "Stade"));

    private final String overpassUrl;
    private final Clock clock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private volatile List<Entry> index = List.of();
    private volatile Instant loadedAt = Instant.EPOCH;

    @Autowired
    public LocalPlaces(@Value("${izimboa.places.overpass-url:https://overpass-api.de/api/interpreter}") String overpassUrl) {
        this(overpassUrl, Clock.systemUTC());
    }

    LocalPlaces(String overpassUrl, Clock clock) {
        this.overpassUrl = overpassUrl;
        this.clock = clock;
    }

    /** Lieux qui correspondent à la saisie, les meilleurs en premier (vide tant que l'index n'est pas chargé). */
    public List<PlaceSearch.Place> search(String query, GeoPoint near, int limit) {
        List<String> typed = words(query);
        if (typed.isEmpty() || index.isEmpty()) return List.of();
        String city = null;
        List<String> tokens = new ArrayList<>();
        for (String t : typed) {
            if (t.equals("douala")) city = "Douala";
            else if (t.equals("yaounde")) city = "Yaoundé";
            else tokens.add(t);
        }
        if (tokens.isEmpty()) return List.of();
        List<String> required = tokens.stream().filter(t -> !GENERIC.contains(t)).toList();
        if (required.isEmpty()) required = tokens;
        String core = String.join(" ", required);

        record Scored(Entry e, double score) {}
        List<Scored> hits = new ArrayList<>();
        for (Entry e : index) {
            if (city != null && !city.equals(e.city())) continue;
            if (!required.stream().allMatch(t -> e.words().stream().anyMatch(w -> w.startsWith(t)))) continue;
            double s = e.rank();
            String nameCore = String.join(" ", e.words().stream().filter(w -> !GENERIC.contains(w)).toList());
            if (nameCore.equals(core) || e.norm().equals(core)) s += 50;
            else if (nameCore.startsWith(core) || e.norm().startsWith(core)) s += 25;
            for (String t : tokens) {
                if (GENERIC.contains(t) && e.words().contains(t)) s += 6;
                if (e.words().contains(t)) s += 4; // mot entier plutôt que début de mot
            }
            s -= e.words().size();
            if (near != null) s -= Math.min(30, near.straightLineMetersTo(new GeoPoint(e.lat(), e.lng())) / 1000);
            hits.add(new Scored(e, s));
        }
        hits.sort(Comparator.comparingDouble(Scored::score).reversed());
        List<PlaceSearch.Place> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Scored h : hits) {
            Entry e = h.e();
            // Un même nom à moins de 300 m (nœud et contour d'un même lieu) n'apparaît qu'une fois.
            if (out.stream().anyMatch(o -> o.name().equalsIgnoreCase(e.name())
                    && new GeoPoint(o.lat(), o.lng()).straightLineMetersTo(new GeoPoint(e.lat(), e.lng())) < 300)) continue;
            if (!seen.add(e.norm() + "|" + e.kind() + "|" + Math.round(e.lat() * 500) + "," + Math.round(e.lng() * 500))) continue;
            out.add(new PlaceSearch.Place(e.name(), detail(e), e.lat(), e.lng()));
            if (out.size() >= limit) break;
        }
        return out;
    }

    int size() {
        return index.size();
    }

    /** Recharge l'index s'il est vide ou vieux d'une semaine ; un échec est réessayé à l'heure suivante. */
    @Scheduled(initialDelay = 15_000, fixedDelay = 3_600_000)
    void refreshIfStale() {
        if (overpassUrl == null || overpassUrl.isBlank()) return;
        if (!index.isEmpty() && loadedAt.plus(MAX_AGE).isAfter(clock.instant())) return;
        try {
            var response = http.send(HttpRequest.newBuilder(URI.create(overpassUrl))
                    .timeout(Duration.ofSeconds(150))
                    .header("User-Agent", "Izimboa-Delivery/1.0 (contact@izimboa.com)")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(overpassQuery(), StandardCharsets.UTF_8)))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.info("Index des lieux : Overpass a répondu HTTP {}", response.statusCode());
                return;
            }
            List<Entry> fresh = parse(json.readTree(response.body()));
            if (fresh.isEmpty()) return;
            index = fresh;
            loadedAt = clock.instant();
            log.info("Index des lieux chargé : {} lieux à Douala et Yaoundé", fresh.size());
        } catch (Exception e) {
            log.info("Index des lieux indisponible : {}", e.getMessage());
        }
    }

    /** Requête Overpass : lieux nommés utiles pour s'orienter, dans chaque ville desservie. */
    static String overpassQuery() {
        StringBuilder q = new StringBuilder("[out:json][timeout:120];(");
        for (City c : CITIES) {
            String box = "(" + c.south() + "," + c.west() + "," + c.north() + "," + c.east() + ")";
            q.append("node[\"place\"~\"^(suburb|quarter|neighbourhood|locality|village|hamlet)$\"][\"name\"]").append(box).append(';')
                    .append("nwr[\"amenity\"~\"^(marketplace|fuel|pharmacy|hospital|clinic|school|college|university|bank|place_of_worship|police|bus_station|post_office|townhall|restaurant|fast_food|cafe|bar)$\"][\"name\"]").append(box).append(';')
                    .append("nwr[\"shop\"~\"^(supermarket|mall|department_store)$\"][\"name\"]").append(box).append(';')
                    .append("nwr[\"tourism\"=\"hotel\"][\"name\"]").append(box).append(';')
                    .append("nwr[\"leisure\"=\"stadium\"][\"name\"]").append(box).append(';')
                    .append("nwr[\"junction\"][\"name\"]").append(box).append(';');
        }
        return q.append(");out center tags;").toString();
    }

    /** Lit la réponse Overpass ; les contours (rues, bâtiments) sont pris à leur centre. */
    static List<Entry> parse(JsonNode root) {
        List<Entry> out = new ArrayList<>();
        for (JsonNode el : root.path("elements")) {
            JsonNode tags = el.path("tags");
            double lat = el.has("lat") ? el.path("lat").asDouble() : el.path("center").path("lat").asDouble(Double.NaN);
            double lng = el.has("lon") ? el.path("lon").asDouble() : el.path("center").path("lon").asDouble(Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lng)) continue;
            City city = CITIES.stream().filter(c -> c.contains(lat, lng)).findFirst().orElse(null);
            if (city == null) continue;
            String kind = kind(tags);
            if (kind == null) continue;
            int rank = switch (kind) {
                case "Quartier" -> tags.path("place").asText().equals("suburb") ? 40 : 36;
                case "Rond-point", "Carrefour", "Marché" -> 34;
                case "Lieu-dit", "Village", "Stade", "Gare routière", "Hôpital", "Université" -> 30;
                case "Restaurant", "Restauration rapide", "Café", "Bar" -> 18;
                default -> 24;
            };
            String area = tags.path("addr:suburb").asText(tags.path("is_in:suburb").asText(""));
            for (String key : List.of("name", "alt_name", "short_name", "old_name")) {
                for (String name : tags.path(key).asText("").split(";")) {
                    String n = name.strip();
                    if (n.length() < 2) continue;
                    List<String> w = words(n);
                    if (w.isEmpty()) continue;
                    // Un autre nom reste affiché sous le nom principal, pour qu'on reconnaisse le lieu.
                    String shown = key.equals("name") ? n : tags.path("name").asText(n);
                    out.add(new Entry(shown, String.join(" ", w), w, kind, rank, area, city.name(), lat, lng));
                }
            }
        }
        return out;
    }

    private static String kind(JsonNode tags) {
        for (String key : List.of("place", "junction", "amenity", "shop", "tourism", "leisure")) {
            String v = tags.path(key).asText("");
            if (v.isEmpty()) continue;
            String k = KINDS.get(key + "=" + v);
            if (k == null && key.equals("junction")) k = "Carrefour";
            if (k != null) return k;
        }
        return null;
    }

    private static String detail(Entry e) {
        StringBuilder d = new StringBuilder(e.kind());
        if (!e.area().isBlank() && !e.area().equalsIgnoreCase(e.name())) d.append(", ").append(e.area());
        return d.append(", ").append(e.city()).toString();
    }

    /** « Carrefour Ndokoti » → [carrefour, ndokoti] : minuscules, sans accents ni ponctuation. */
    static List<String> words(String s) {
        if (s == null) return List.of();
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase()
                .replace("'", " ").replace("’", " ").replaceAll("[^a-z0-9]+", " ").strip();
        if (n.isEmpty()) return List.of();
        return List.of(n.split(" "));
    }

    /** Pour les tests : remplace l'index. */
    void load(List<Entry> entries) {
        index = List.copyOf(entries);
        loadedAt = clock.instant();
    }
}
