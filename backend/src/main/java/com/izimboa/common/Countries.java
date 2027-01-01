package com.izimboa.common;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Pays où l'on peut s'inscrire, cochés au fur et à mesure par l'administration (décision 90). */
@Component
public class Countries {

    /** {@code code} : ISO 3166-1, « CM ». */
    public record Country(String code, String name) {}

    public record Setting(String code, String name, boolean allowed) {}

    private final JdbcClient db;

    Countries(JdbcClient db) { this.db = db; }

    /** Les pays autorisés, par ordre alphabétique : les seuls proposés à l'inscription. */
    public List<Country> open() {
        return all().stream().filter(Setting::allowed).map(s -> new Country(s.code(), s.name())).toList();
    }

    public boolean isOpen(String code) {
        return code != null && db.sql("SELECT EXISTS (SELECT 1 FROM common.country WHERE code = :c AND allowed)")
                .param("c", code).query(Boolean.class).single();
    }

    public Optional<String> name(String code) {
        return code == null ? Optional.empty()
                : db.sql("SELECT name FROM common.country WHERE code = :c").param("c", code).query(String.class).optional();
    }

    public List<Setting> all() {
        // Tri en français : « Égypte » se range à E, quel que soit le réglage de la base.
        var french = Collator.getInstance(Locale.FRENCH);
        return db.sql("SELECT code, name, allowed FROM common.country").query(Setting.class).list().stream()
                .sorted(Comparator.comparing(Setting::name, french)).toList();
    }

    /** Renvoie false si le pays est inconnu. */
    public boolean set(String code, boolean allowed, UUID by) {
        return db.sql("UPDATE common.country SET allowed = :allowed, updated_at = now(), updated_by = :by WHERE code = :c")
                .param("allowed", allowed).param("by", by).param("c", code).update() == 1;
    }
}
