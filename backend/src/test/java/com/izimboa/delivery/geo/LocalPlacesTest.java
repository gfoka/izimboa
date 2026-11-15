package com.izimboa.delivery.geo;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocalPlacesTest {

    private static final String OVERPASS = """
            {"elements":[
              {"type":"node","lat":4.0950,"lon":9.7420,"tags":{"place":"suburb","name":"Bonamoussadi"}},
              {"type":"node","lat":4.0700,"lon":9.7560,"tags":{"place":"quarter","name":"Kotto"}},
              {"type":"way","center":{"lat":4.0712,"lon":9.7581},"tags":{"junction":"yes","name":"Carrefour Kotto"}},
              {"type":"node","lat":4.0601,"lon":9.7055,"tags":{"amenity":"fuel","name":"Total Bonamoussadi","addr:suburb":"Bonamoussadi"}},
              {"type":"node","lat":4.0617,"lon":9.7208,"tags":{"amenity":"marketplace","name":"Marché Mboppi"}},
              {"type":"node","lat":4.0605,"lon":9.7380,"tags":{"junction":"roundabout","name":"Rond-Point Deido","alt_name":"Rond-point de Deido"}},
              {"type":"node","lat":4.0620,"lon":9.7390,"tags":{"place":"suburb","name":"Deido"}},
              {"type":"node","lat":3.8670,"lon":11.5160,"tags":{"place":"suburb","name":"Bastos"}},
              {"type":"node","lat":3.8480,"lon":11.5020,"tags":{"amenity":"marketplace","name":"Marché Mokolo"}},
              {"type":"node","lat":5.4770,"lon":10.4170,"tags":{"place":"suburb","name":"Tamdja"}},
              {"type":"node","lat":4.0500,"lon":9.7000,"tags":{"amenity":"toilets","name":"Toilettes publiques"}}
            ]}""";

    private final LocalPlaces places = new LocalPlaces("", Clock.systemUTC());

    @BeforeEach
    void load() throws Exception {
        places.load(LocalPlaces.parse(new ObjectMapper().readTree(OVERPASS)));
    }

    @Test
    void garde_seulement_les_lieux_utiles_des_villes_desservies() {
        // Bafoussam (hors zone) et les toilettes (type non retenu) sont écartés ; le nom alternatif compte en plus.
        assertThat(places.size()).isEqualTo(10);
    }

    @Test
    void trouve_un_quartier_sans_accents_ni_majuscules() {
        assertThat(names("bonamou")).first().isEqualTo("Bonamoussadi");
        assertThat(names("BASTOS")).containsExactly("Bastos");
    }

    @Test
    void carrefour_kotto_passe_avant_le_quartier_kotto() {
        assertThat(names("carrefour Kotto")).containsSequence("Carrefour Kotto", "Kotto");
        assertThat(places.search("carrefour kotto", null, 5).getFirst().detail()).isEqualTo("Carrefour, Douala");
    }

    @Test
    void les_mots_generiques_ne_sont_pas_exiges() {
        // « marché » et « près de » décrivent le lieu ; seul « Mboppi » doit correspondre.
        assertThat(names("près du marché mboppi")).containsExactly("Marché Mboppi");
        assertThat(places.search("Total Bonamoussadi", null, 5).stream().map(PlaceSearch.Place::detail))
                .contains("Station-service, Bonamoussadi, Douala");
    }

    @Test
    void le_nom_de_la_ville_filtre_les_resultats() {
        assertThat(names("marché yaoundé")).containsExactly("Marché Mokolo");
        assertThat(names("marche douala")).containsExactly("Marché Mboppi");
    }

    @Test
    void un_meme_lieu_n_apparait_qu_une_fois_meme_avec_un_autre_nom() {
        assertThat(names("rond point deido")).containsExactly("Rond-Point Deido", "Deido");
    }

    @Test
    void le_lieu_le_plus_proche_passe_en_premier_a_score_egal() {
        var near = new GeoPoint(3.85, 11.50);
        assertThat(places.search("marche", near, 5).getFirst().name()).isEqualTo("Marché Mokolo");
    }

    @Test
    void rien_si_la_saisie_est_vide() {
        assertThat(places.search("  ", null, 5)).isEmpty();
        assertThat(places.search("zzzz", null, 5)).isEmpty();
    }

    @Test
    void fusion_sans_doublon_avec_openstreetmap() {
        var local = List.of(new PlaceSearch.Place("Kotto", "Quartier, Douala", 4.07, 9.756));
        var osm = List.of(new PlaceSearch.Place("Kotto", "Bonamoussadi, Douala V", 4.0705, 9.7562),
                new PlaceSearch.Place("Kotto Bloc", "Douala V", 4.08, 9.76));
        assertThat(GeoController.merge(local, osm, 8)).extracting(PlaceSearch.Place::name).containsExactly("Kotto", "Kotto Bloc");
    }

    @Test
    void requete_overpass_couvre_les_deux_villes() {
        assertThat(LocalPlaces.overpassQuery()).contains("(3.95,9.62,4.16,9.86)").contains("(3.77,11.43,3.96,11.6)")
                .startsWith("[out:json]").endsWith("out center tags;");
    }

    private List<String> names(String q) {
        return places.search(q, null, 5).stream().map(PlaceSearch.Place::name).toList();
    }
}
