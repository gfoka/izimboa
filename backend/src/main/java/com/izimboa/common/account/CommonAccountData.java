package com.izimboa.common.account;

import com.izimboa.common.AccountData;
import com.izimboa.common.CurrentUser;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Profil et clés d'API ; demandes envoyées depuis le site avec le numéro vérifié du compte. */
@Component
class CommonAccountData implements AccountData {

    private final JdbcClient db;

    CommonAccountData(JdbcClient db) { this.db = db; }

    @Override
    public Optional<String> blocker(CurrentUser user) { return Optional.empty(); }

    @Override
    public void erase(CurrentUser user) {
        db.sql("DELETE FROM common.api_key WHERE owner_id = :id").param("id", user.id()).update();
        db.sql("DELETE FROM common.user_profile WHERE id = :id").param("id", user.id()).update();
        if (user.phone() != null) {
            db.sql("DELETE FROM common.contact_request WHERE phone = :phone").param("phone", user.phone()).update();
        }
    }
}
