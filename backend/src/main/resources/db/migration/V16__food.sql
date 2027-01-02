-- Eat (décision 89) : restaurants, carte, commandes suivies en direct. La livraison vit dans le schéma « delivery » :
-- mêmes livreurs et mêmes étapes qu'un colis. Aucun prix ni commission n'est fixé ici.
CREATE SCHEMA IF NOT EXISTS food;

CREATE TABLE food.restaurant (
    id                  UUID         PRIMARY KEY,
    owner_id            UUID         NOT NULL UNIQUE,
    name                VARCHAR(80)  NOT NULL,
    cuisine             VARCHAR(80),
    description         VARCHAR(300),
    phone               VARCHAR(20)  NOT NULL,
    country             VARCHAR(2)   NOT NULL REFERENCES common.country (code),
    lat                 DOUBLE PRECISION NOT NULL,
    lng                 DOUBLE PRECISION NOT NULL,
    address             VARCHAR(200) NOT NULL,
    landmark            VARCHAR(200),
    prep_minutes        SMALLINT     NOT NULL CHECK (prep_minutes BETWEEN 5 AND 90),
    status              VARCHAR(10)  NOT NULL CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REFUSED')),
    reason              VARCHAR(300),
    -- Part d'Izimboa sur les plats, fixée par l'administration en acceptant le restaurant.
    commission_percent  SMALLINT     CHECK (commission_percent BETWEEN 0 AND 100),
    -- Ouvert par le restaurant, ET son écran de commandes connecté (last_seen_at récent) : il voit la commande arriver.
    accepting           BOOLEAN      NOT NULL,
    last_seen_at        TIMESTAMPTZ,
    photo_at            TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ  NOT NULL,
    version             BIGINT       NOT NULL,
    CHECK (status <> 'APPROVED' OR commission_percent IS NOT NULL)
);
CREATE INDEX restaurant_status_idx ON food.restaurant (status);

CREATE TABLE food.dish (
    id             UUID         PRIMARY KEY,
    restaurant_id  UUID         NOT NULL REFERENCES food.restaurant (id),
    section        VARCHAR(60)  NOT NULL,
    name           VARCHAR(80)  NOT NULL,
    description    VARCHAR(300),
    price_xaf      BIGINT       NOT NULL CHECK (price_xaf > 0),
    available      BOOLEAN      NOT NULL,
    photo_at       TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL
);
CREATE INDEX dish_restaurant_idx ON food.dish (restaurant_id, created_at);

-- Photo d'un restaurant ou d'un plat (même identifiant), montrée à tous.
CREATE TABLE food.photo (
    id            UUID         PRIMARY KEY,
    content_type  VARCHAR(30)  NOT NULL,
    data          BYTEA        NOT NULL
);

CREATE TABLE food.food_order (
    id                 UUID         PRIMARY KEY,
    reference          VARCHAR(12)  NOT NULL UNIQUE,
    restaurant_id      UUID         NOT NULL REFERENCES food.restaurant (id),
    client_id          UUID         NOT NULL,
    client_name        VARCHAR(120) NOT NULL,
    client_phone       VARCHAR(20)  NOT NULL,
    idempotency_key    VARCHAR(80),
    status             VARCHAR(15)  NOT NULL CHECK (status IN
        ('SENT', 'ACCEPTED', 'READY', 'ON_THE_WAY', 'DELIVERED', 'REFUSED', 'MISSED', 'CANCELLED', 'NOT_DELIVERED')),
    dropoff_lat        DOUBLE PRECISION NOT NULL,
    dropoff_lng        DOUBLE PRECISION NOT NULL,
    dropoff_address    VARCHAR(300) NOT NULL,
    dropoff_landmark   VARCHAR(300),
    note               VARCHAR(300),
    meals_xaf          BIGINT       NOT NULL CHECK (meals_xaf > 0),
    delivery_fee_xaf   BIGINT       NOT NULL CHECK (delivery_fee_xaf >= 0),
    commission_xaf     BIGINT       NOT NULL CHECK (commission_xaf >= 0),
    answer_by          TIMESTAMPTZ  NOT NULL,
    accepted_at        TIMESTAMPTZ,
    ready_at           TIMESTAMPTZ,             -- heure annoncée, puis heure réelle
    courier_from       TIMESTAMPTZ,             -- à partir de quand chercher un livreur
    delivery_id        UUID         UNIQUE,
    delivery_status    VARCHAR(20),
    courier_id         UUID,
    searching_since    TIMESTAMPTZ,
    team_warned        BOOLEAN      NOT NULL,
    ended_at           TIMESTAMPTZ,
    ended_by           VARCHAR(10)  CHECK (ended_by IN ('CLIENT', 'RESTAURANT', 'STAFF')),
    reason             VARCHAR(300),
    stars              SMALLINT     CHECK (stars BETWEEN 1 AND 5),
    rating_comment     VARCHAR(500),
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL,
    UNIQUE (client_id, idempotency_key)
);
CREATE INDEX food_order_restaurant_idx ON food.food_order (restaurant_id, created_at);
CREATE INDEX food_order_active_idx ON food.food_order (status) WHERE status IN ('SENT', 'ACCEPTED', 'READY', 'ON_THE_WAY');

-- Nom et prix copiés : la carte peut changer ensuite, pas la commande.
CREATE TABLE food.food_order_line (
    order_id   UUID         NOT NULL REFERENCES food.food_order (id),
    position   INTEGER      NOT NULL,
    dish_id    UUID         NOT NULL,
    name       VARCHAR(80)  NOT NULL,
    price_xaf  BIGINT       NOT NULL CHECK (price_xaf > 0),
    quantity   SMALLINT     NOT NULL CHECK (quantity BETWEEN 1 AND 20),
    note       VARCHAR(150),
    PRIMARY KEY (order_id, position)
);
