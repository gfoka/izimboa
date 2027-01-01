-- Décision 88 : l'administration ouvre, annonce (« Bientôt ») ou masque un service dans l'application Izimboa.
-- Course garde ses réglages (ride.settings) ; Manger, pas encore ouvert, est ici.
CREATE TABLE common.service_state (
    service    VARCHAR(20) PRIMARY KEY,
    state      VARCHAR(10) NOT NULL CHECK (state IN ('OPEN', 'SOON', 'HIDDEN')),
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by UUID
);
INSERT INTO common.service_state (service, state, updated_at) VALUES ('EAT', 'HIDDEN', now());

-- Les trajets immédiats n'avaient pas encore de prix, donc ils n'étaient pas proposés. On les ferme vraiment :
-- saisir un prix ne suffit plus, l'administrateur doit aussi cocher l'ouverture.
-- Les demandes pour devenir chauffeur attendent aussi l'ouverture des trajets.
UPDATE ride.settings SET rides_open = FALSE, drivers_open = FALSE;
