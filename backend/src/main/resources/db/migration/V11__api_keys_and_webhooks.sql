-- API publique (décision 78) : clés d'accès des vendeurs et notifications automatiques vers leur site.

-- Clés d'API : seule l'empreinte SHA-256 est gardée ; la clé n'est montrée qu'une fois, à sa création.
CREATE TABLE common.api_key (
    id              UUID          PRIMARY KEY,
    owner_id        UUID          NOT NULL,              -- utilisateur Keycloak propriétaire
    owner_name      VARCHAR(200),
    owner_email     VARCHAR(200),
    owner_phone     VARCHAR(25),
    roles           VARCHAR(100)  NOT NULL,              -- rôles accordés à la clé (vendeur, client)
    name            VARCHAR(80)   NOT NULL,              -- « Site Shopify », « Application caisse »…
    prefix          VARCHAR(20)   NOT NULL,              -- début de la clé, pour la reconnaître
    secret_hash     VARCHAR(64)   NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ   NOT NULL,
    last_used_at    TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    revoked_by      UUID,
    revoked_reason  VARCHAR(300)
);
CREATE INDEX api_key_owner_idx ON common.api_key (owner_id, created_at DESC);

-- Adresse où le site du vendeur reçoit les changements d'étape de ses livraisons (une par vendeur).
CREATE TABLE delivery.webhook_endpoint (
    owner_id    UUID          PRIMARY KEY,
    url         VARCHAR(500)  NOT NULL,
    secret      VARCHAR(80)   NOT NULL,                  -- sert à signer chaque envoi (HMAC-SHA256)
    enabled     BOOLEAN       NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

-- Chaque notification à envoyer, avec ses tentatives (journal visible par le vendeur).
CREATE TABLE delivery.webhook_call (
    id                BIGSERIAL     PRIMARY KEY,
    owner_id          UUID          NOT NULL,
    event_id          BIGINT,                            -- delivery_event à l'origine ; NULL pour un test
    delivery_id       UUID,
    event_type        VARCHAR(40)   NOT NULL,            -- delivery.created, delivery.delivered, ping…
    data              TEXT          NOT NULL,            -- contenu JSON de « data »
    status            VARCHAR(12)   NOT NULL,            -- PENDING | SENT | FAILED
    attempts          INT           NOT NULL DEFAULT 0,
    next_attempt_at   TIMESTAMPTZ   NOT NULL,
    last_status_code  INT,
    last_error        VARCHAR(300),
    created_at        TIMESTAMPTZ   NOT NULL,
    sent_at           TIMESTAMPTZ,
    UNIQUE (owner_id, event_id)
);
CREATE INDEX webhook_call_due_idx ON delivery.webhook_call (status, next_attempt_at);
CREATE INDEX webhook_call_owner_idx ON delivery.webhook_call (owner_id, id DESC);

-- Dernier événement de livraison déjà examiné : seuls les changements d'étape postérieurs à la mise en service sont envoyés.
CREATE TABLE delivery.webhook_cursor (
    id             INT     PRIMARY KEY,
    last_event_id  BIGINT  NOT NULL
);
INSERT INTO delivery.webhook_cursor (id, last_event_id)
SELECT 1, COALESCE(MAX(id), 0) FROM delivery.delivery_event;
