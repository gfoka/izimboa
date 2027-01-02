-- Décision 90 : liste des pays autorisés, cochée au fur et à mesure dans l'administration.
-- À l'inscription, une personne ne peut choisir qu'un pays autorisé.
CREATE TABLE common.country (
    code       VARCHAR(2)  PRIMARY KEY,           -- code ISO 3166-1
    name       VARCHAR(60) NOT NULL,
    allowed    BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by UUID
);
INSERT INTO common.country (code, name) VALUES
    ('ZA', 'Afrique du Sud'), ('DZ', 'Algérie'), ('AO', 'Angola'), ('BJ', 'Bénin'), ('BW', 'Botswana'),
    ('BF', 'Burkina Faso'), ('BI', 'Burundi'), ('CM', 'Cameroun'), ('CV', 'Cap-Vert'), ('CF', 'République centrafricaine'),
    ('KM', 'Comores'), ('CG', 'Congo'), ('CD', 'République démocratique du Congo'), ('CI', 'Côte d''Ivoire'), ('DJ', 'Djibouti'),
    ('EG', 'Égypte'), ('ER', 'Érythrée'), ('SZ', 'Eswatini'), ('ET', 'Éthiopie'), ('GA', 'Gabon'),
    ('GM', 'Gambie'), ('GH', 'Ghana'), ('GN', 'Guinée'), ('GW', 'Guinée-Bissau'), ('GQ', 'Guinée équatoriale'),
    ('KE', 'Kenya'), ('LS', 'Lesotho'), ('LR', 'Liberia'), ('LY', 'Libye'), ('MG', 'Madagascar'),
    ('MW', 'Malawi'), ('ML', 'Mali'), ('MA', 'Maroc'), ('MU', 'Maurice'), ('MR', 'Mauritanie'),
    ('MZ', 'Mozambique'), ('NA', 'Namibie'), ('NE', 'Niger'), ('NG', 'Nigeria'), ('UG', 'Ouganda'),
    ('RW', 'Rwanda'), ('ST', 'Sao Tomé-et-Principe'), ('SN', 'Sénégal'), ('SC', 'Seychelles'), ('SL', 'Sierra Leone'),
    ('SO', 'Somalie'), ('SD', 'Soudan'), ('SS', 'Soudan du Sud'), ('TZ', 'Tanzanie'), ('TD', 'Tchad'),
    ('TG', 'Togo'), ('TN', 'Tunisie'), ('ZM', 'Zambie'), ('ZW', 'Zimbabwe');
UPDATE common.country SET allowed = TRUE WHERE code = 'CM';

-- Les livreurs déjà inscrits sont au Cameroun, seul pays servi jusqu'ici.
ALTER TABLE delivery.courier_profile ADD COLUMN country VARCHAR(2) REFERENCES common.country (code);
UPDATE delivery.courier_profile SET country = 'CM' WHERE first_name IS NOT NULL;
