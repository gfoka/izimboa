package com.izimboa.common;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Visibilité d'un service dans l'application Izimboa, réglée par l'administration (décision 88). */
@Component
public class ServiceStates {

    /** Manger. */
    public static final String EAT = "EAT";

    /** OPEN : utilisable ; SOON : annoncé « Bientôt » ; HIDDEN : n'apparaît pas. */
    public enum State { OPEN, SOON, HIDDEN }

    private final JdbcClient db;

    ServiceStates(JdbcClient db) { this.db = db; }

    public State of(String service) {
        return db.sql("SELECT state FROM common.service_state WHERE service = :s").param("s", service)
                .query(String.class).optional().map(State::valueOf).orElse(State.HIDDEN);
    }

    public void set(String service, State state, UUID by) {
        db.sql("UPDATE common.service_state SET state = :state, updated_at = now(), updated_by = :by WHERE service = :s")
                .param("state", state.name()).param("by", by).param("s", service).update();
    }
}
