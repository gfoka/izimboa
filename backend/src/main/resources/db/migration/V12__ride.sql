-- Course (décision 83) : trajet immédiat (moto, voiture) et location de véhicules sur une durée.
-- Service ouvert, sans attendre la licence VTC (choix du fondateur, décision 83). Aucun prix n'est fixé ici : les
-- trajets immédiats s'ouvrent dès que l'administration a saisi un prix et la part du chauffeur.
CREATE SCHEMA IF NOT EXISTS ride;

CREATE TABLE ride.settings (
    id                    SMALLINT     PRIMARY KEY CHECK (id = 1),
    rides_open            BOOLEAN      NOT NULL,
    rentals_open          BOOLEAN      NOT NULL,
    -- Les livreurs peuvent envoyer leur dossier de chauffeur, même avant l'ouverture des courses.
    drivers_open          BOOLEAN      NOT NULL,
    driver_share_percent  INTEGER      CHECK (driver_share_percent BETWEEN 1 AND 100),
    updated_at            TIMESTAMPTZ  NOT NULL,
    updated_by            UUID
);
INSERT INTO ride.settings (id, rides_open, rentals_open, drivers_open, updated_at) VALUES (1, TRUE, TRUE, TRUE, now());

-- Prix d'un trajet = prise en charge + prix par km, jamais moins que le minimum. NULL = pas encore fixé.
CREATE TABLE ride.tariff (
    category     VARCHAR(10)  PRIMARY KEY CHECK (category IN ('MOTO', 'CAR')),
    active       BOOLEAN      NOT NULL,
    base_xaf     BIGINT       CHECK (base_xaf >= 0),
    per_km_xaf   BIGINT       CHECK (per_km_xaf >= 0),
    minimum_xaf  BIGINT       CHECK (minimum_xaf > 0)
);
INSERT INTO ride.tariff (category, active) VALUES ('MOTO', FALSE), ('CAR', FALSE);

-- Un livreur d'Izimboa Pro qui demande à transporter des personnes, avec son véhicule. Ses documents (permis,
-- carte grise, assurance…) vivent dans son dossier (delivery.courier_document). L'équipe décide.
CREATE TABLE ride.driver (
    user_id       UUID         PRIMARY KEY,
    category      VARCHAR(10)  NOT NULL CHECK (category IN ('MOTO', 'CAR')),
    vehicle       VARCHAR(80)  NOT NULL,
    color         VARCHAR(30)  NOT NULL,
    plate         VARCHAR(20)  NOT NULL,
    status        VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REFUSED', 'SUSPENDED')),
    reason        VARCHAR(300),
    submitted_at  TIMESTAMPTZ  NOT NULL,
    reviewed_at   TIMESTAMPTZ,
    reviewed_by   UUID,
    updated_at    TIMESTAMPTZ  NOT NULL
);
CREATE INDEX driver_status_idx ON ride.driver (status, updated_at);

CREATE TABLE ride.ride (
    id                 UUID         PRIMARY KEY,
    reference          VARCHAR(12)  NOT NULL UNIQUE,
    client_id          UUID         NOT NULL,
    client_name        VARCHAR(120),
    client_phone       VARCHAR(20)  NOT NULL,
    idempotency_key    VARCHAR(80),
    category           VARCHAR(10)  NOT NULL,
    status             VARCHAR(12)  NOT NULL,   -- REQUESTED | ACCEPTED | ARRIVED | ONGOING | COMPLETED | CANCELLED | NO_DRIVER
    pickup_lat         DOUBLE PRECISION NOT NULL,
    pickup_lng         DOUBLE PRECISION NOT NULL,
    pickup_address     VARCHAR(300) NOT NULL,
    dropoff_lat        DOUBLE PRECISION NOT NULL,
    dropoff_lng        DOUBLE PRECISION NOT NULL,
    dropoff_address    VARCHAR(300) NOT NULL,
    note               VARCHAR(300),
    distance_m         INTEGER      NOT NULL,
    price_xaf          BIGINT       NOT NULL,
    driver_earning_xaf BIGINT       NOT NULL,
    driver_id          UUID,
    start_code         VARCHAR(4)   NOT NULL,
    code_failures      SMALLINT     NOT NULL,
    searching_since    TIMESTAMPTZ  NOT NULL,
    accepted_at        TIMESTAMPTZ,
    arrived_at         TIMESTAMPTZ,
    started_at         TIMESTAMPTZ,
    ended_at           TIMESTAMPTZ,
    cancelled_by       VARCHAR(10),             -- CLIENT | DRIVER | STAFF
    cancel_reason      VARCHAR(300),
    stars              SMALLINT     CHECK (stars BETWEEN 1 AND 5),
    rating_comment     VARCHAR(500),
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL,
    UNIQUE (client_id, idempotency_key)
);
CREATE INDEX ride_status_idx ON ride.ride (status, created_at);
-- Une seule course en cours par client et par chauffeur.
CREATE UNIQUE INDEX ride_one_per_client ON ride.ride (client_id) WHERE status IN ('REQUESTED', 'ACCEPTED', 'ARRIVED', 'ONGOING');
CREATE UNIQUE INDEX ride_one_per_driver ON ride.ride (driver_id) WHERE status IN ('ACCEPTED', 'ARRIVED', 'ONGOING');

CREATE TABLE ride.ride_offer (
    id           UUID         PRIMARY KEY,
    ride_id      UUID         NOT NULL REFERENCES ride.ride (id),
    driver_id    UUID         NOT NULL,
    status       VARCHAR(12)  NOT NULL,         -- OFFERED | ACCEPTED | DECLINED | EXPIRED | CANCELLED
    distance_m   INTEGER      NOT NULL,
    offered_at   TIMESTAMPTZ  NOT NULL,
    expires_at   TIMESTAMPTZ  NOT NULL,
    answered_at  TIMESTAMPTZ
);
CREATE UNIQUE INDEX ride_offer_one_per_ride   ON ride.ride_offer (ride_id)   WHERE status = 'OFFERED';
CREATE UNIQUE INDEX ride_offer_one_per_driver ON ride.ride_offer (driver_id) WHERE status = 'OFFERED';
CREATE INDEX ride_offer_ride_idx ON ride.ride_offer (ride_id);

-- Véhicules à louer : ceux d'un partenaire (saisis par l'équipe, owner_id NULL) ou d'un particulier, qui indique la
-- période pendant laquelle il prête le sien. Prix NULL = sur devis. units : exemplaires disponibles.
CREATE TABLE ride.rental_vehicle (
    id                UUID         PRIMARY KEY,
    owner_id          UUID,
    owner_name        VARCHAR(120),
    owner_phone       VARCHAR(20),
    name              VARCHAR(80)  NOT NULL,
    description       VARCHAR(500),
    city              VARCHAR(60)  NOT NULL,
    seats             SMALLINT     CHECK (seats BETWEEN 1 AND 80),
    category          VARCHAR(10)  CHECK (category IN ('citadine', 'berline', 'suv', 'pickup', 'van')),
    year              SMALLINT     CHECK (year BETWEEN 1980 AND 2100),
    transmission      VARCHAR(10)  CHECK (transmission IN ('manual', 'automatic')),
    air_conditioning  BOOLEAN,
    plate             VARCHAR(20),
    units             INTEGER      NOT NULL CHECK (units >= 1),
    driver_option     VARCHAR(10)  NOT NULL CHECK (driver_option IN ('OPTIONAL', 'REQUIRED', 'NEVER')),
    hour_price_xaf    BIGINT       CHECK (hour_price_xaf > 0),
    day_price_xaf     BIGINT       CHECK (day_price_xaf > 0),
    month_price_xaf   BIGINT       CHECK (month_price_xaf > 0),
    driver_hour_xaf   BIGINT       CHECK (driver_hour_xaf >= 0),
    driver_day_xaf    BIGINT       CHECK (driver_day_xaf >= 0),
    driver_month_xaf  BIGINT       CHECK (driver_month_xaf >= 0),
    available_from    DATE,
    available_to      DATE,
    status            VARCHAR(10)  NOT NULL CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REFUSED')),
    reason            VARCHAR(300),
    active            BOOLEAN      NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    CHECK (available_to IS NULL OR available_from IS NULL OR available_to >= available_from)
);
CREATE INDEX rental_vehicle_owner_idx ON ride.rental_vehicle (owner_id);

-- VEHICLE : montrée aux clients. REGISTRATION (carte grise) et OWNER_ID (CNI du propriétaire) : équipe seulement.
CREATE TABLE ride.rental_photo (
    vehicle_id    UUID         NOT NULL REFERENCES ride.rental_vehicle (id),
    kind          VARCHAR(12)  NOT NULL CHECK (kind IN ('VEHICLE', 'REGISTRATION', 'OWNER_ID')),
    content_type  VARCHAR(30)  NOT NULL,
    data          BYTEA        NOT NULL,
    uploaded_at   TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (vehicle_id, kind)
);

-- Une demande de location. vehicle_id NULL : le client décrit son besoin (note), l'équipe propose un véhicule.
-- driver_name / driver_permit : la personne qui conduit, toujours connue avant l'accord du client.
CREATE TABLE ride.rental (
    id               UUID         PRIMARY KEY,
    reference        VARCHAR(12)  NOT NULL UNIQUE,
    client_id        UUID         NOT NULL,
    client_name      VARCHAR(120),
    client_phone     VARCHAR(20)  NOT NULL,
    idempotency_key  VARCHAR(80),
    vehicle_id       UUID         REFERENCES ride.rental_vehicle (id),
    vehicle_name     VARCHAR(80),
    unit             VARCHAR(5)   NOT NULL CHECK (unit IN ('HOUR', 'DAY', 'MONTH')),
    quantity         INTEGER      NOT NULL CHECK (quantity >= 1),
    start_at         TIMESTAMPTZ  NOT NULL,
    end_at           TIMESTAMPTZ  NOT NULL,
    with_driver      BOOLEAN      NOT NULL,
    driver_name      VARCHAR(120),
    driver_permit    VARCHAR(60),
    driver_phone     VARCHAR(20),
    pickup_address   VARCHAR(300) NOT NULL,
    note             VARCHAR(500),
    estimate_xaf     BIGINT,
    status           VARCHAR(12)  NOT NULL CHECK (status IN ('REQUESTED', 'PROPOSED', 'ACCEPTED', 'COMPLETED', 'DECLINED', 'CANCELLED')),
    price_xaf        BIGINT,
    deposit_xaf      BIGINT,
    conditions       VARCHAR(1000),
    reason           VARCHAR(300),
    handled_by       UUID,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    version          BIGINT       NOT NULL,
    UNIQUE (client_id, idempotency_key)
);
CREATE INDEX rental_status_idx  ON ride.rental (status, start_at);
CREATE INDEX rental_vehicle_idx ON ride.rental (vehicle_id, status);

-- Documents demandés en plus des autres aux livreurs qui veulent transporter des personnes. Modifiables par
-- l'administration comme les autres (« Documents demandés »). Codes préfixés : ils ne heurtent aucun code existant.
ALTER TABLE delivery.kyc_document_type ADD COLUMN scope VARCHAR(10) NOT NULL DEFAULT 'BASE' CHECK (scope IN ('BASE', 'RIDE'));

INSERT INTO delivery.kyc_document_type
    (code, name, help, mandatory, number_requirement, expiry_required, active, position, created_at, updated_at, scope)
VALUES
    ('COURSE_PERMIS', 'Permis de conduire', 'Votre permis, bien lisible, pour la catégorie de votre véhicule.', TRUE, 'REQUIRED', TRUE, TRUE, 1, now(), now(), 'RIDE'),
    ('COURSE_CARTE_GRISE', 'Carte grise', 'La carte grise du véhicule que vous conduisez.', TRUE, 'REQUIRED', FALSE, TRUE, 2, now(), now(), 'RIDE'),
    ('COURSE_ASSURANCE', 'Assurance du véhicule', 'L''attestation en cours de validité.', TRUE, 'OPTIONAL', TRUE, TRUE, 3, now(), now(), 'RIDE'),
    ('COURSE_VEHICULE', 'Photos du véhicule', 'La plaque doit être lisible sur la première photo.', TRUE, 'NONE', FALSE, TRUE, 4, now(), now(), 'RIDE'),
    ('COURSE_S10', 'Autorisation S10', 'Si vous l''avez déjà.', FALSE, 'OPTIONAL', FALSE, TRUE, 5, now(), now(), 'RIDE');

INSERT INTO delivery.kyc_document_page (type_id, position, name, camera)
SELECT t.id, p.position, p.name, 'BACK'
FROM delivery.kyc_document_type t
JOIN (VALUES ('COURSE_PERMIS', 1, 'Recto'), ('COURSE_PERMIS', 2, 'Verso'),
             ('COURSE_CARTE_GRISE', 1, 'Recto'), ('COURSE_CARTE_GRISE', 2, 'Verso'),
             ('COURSE_ASSURANCE', 1, 'Attestation'),
             ('COURSE_VEHICULE', 1, 'Avant, avec la plaque'), ('COURSE_VEHICULE', 2, 'Côté'),
             ('COURSE_S10', 1, 'Recto')) AS p (code, position, name) ON p.code = t.code;
