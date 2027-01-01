# backend — API Izimboa (Spring Boot)

API RESTful unique (`api.izimboa.com`), **monolithe modulaire** : un module par produit, des frontières vérifiées automatiquement.

| | |
|---|---|
| Langage | Java 21 |
| Framework | Spring Boot 4.1, Spring Security 7, Spring Modulith 2.1 |
| Base | PostgreSQL 17, un schéma par module, migrations Flyway |
| Connexion | Jetons Keycloak (OAuth 2 / OpenID Connect), audience `izimboa-api` |
| Documentation | OpenAPI : `/v3/api-docs`, Swagger UI : `/swagger-ui.html` |
| Build | Gradle (wrapper inclus) |

## Modules

```
com.izimboa
├── common     sécurité, utilisateur connecté, profil (schéma « common »)
├── delivery   Izimboa Delivery (schéma « delivery »)
├── ride       Izimboa Course : trajets et location (schéma « ride »)
└── food       Manger : restaurants et commandes de repas (schéma « food »)
```

Règle : un module n'utilise que les classes **publiques du package racine** d'un autre module, jamais ses
sous-packages ni ses tables. `ModularityTests` fait échouer le build en cas d'écart.

## Lancer en local

```bash
# 1. Services (PostgreSQL, Keycloak…) — une seule fois par session
cd infra/local && docker compose up -d
# 2. L'API
cd backend && ./gradlew bootRun
```

Tester :

```bash
curl http://localhost:8080/actuator/health          # {"status":"UP"}
curl http://localhost:8080/v1/delivery/zones        # public

TOKEN=$(curl -s -X POST http://localhost:8081/realms/izimboa/protocol/openid-connect/token \
  -d grant_type=password -d client_id=izimboa-dev \
  -d username=client@izimboa.local -d password=Izimboa-dev-2026 | sed -E 's/.*"access_token":"([^"]+)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/v1/me
```

## Routes

| Méthode | Route | Accès |
|---|---|---|
| GET | `/actuator/health` | public |
| GET | `/v1/delivery/zones` | public |
| GET | `/v1/me` | connecté (tout rôle) |
| GET | `/v1/delivery/tariffs` | public : grille de prix |
| PUT | `/v1/delivery/tariffs` | `admin` : remplacer la grille |
| POST | `/v1/delivery/quotes` | public : simuler un prix (vitrine) |
| POST | `/v1/delivery/deliveries` | `vendeur`, `client` (en-tête `Idempotency-Key` conseillé) |
| GET | `/v1/delivery/deliveries?scope=&status=` | connecté : les siennes, celles attribuées (livreur), toutes (opérateur) |
| GET | `/v1/delivery/deliveries/{id}` | expéditeur, livreur attribué, opérateur |
| POST | `.../{id}/assign` | `operateur`, `admin` |
| POST | `.../{id}/pickup`, `/depart`, `/deliver`, `/fail`, `/retry`, `/return` | livreur attribué (ou opérateur) |
| POST | `.../{id}/cancel` | expéditeur ou opérateur, avant le ramassage |
| POST | `.../{id}/unlock-handover` | `operateur`, `admin` |
| GET | `/v1/delivery/track/{jeton}` | public : suivi du destinataire, sans données personnelles |
| POST | `/v1/delivery/conditions` | `livreur` : « il pleut ici », « gros bouchon » |
| GET | `/v1/delivery/courier/status` | `livreur` : en ligne ou non, dernière position |
| POST | `/v1/delivery/courier/online`, `/offline` | `livreur` : passer en ligne (avec sa position) / hors ligne |
| POST | `/v1/delivery/courier/positions` | `livreur` en ligne : points GPS (jusqu'à 200 par envoi, après coupure réseau) |
| GET | `/v1/delivery/courier/offers/current` | `livreur` : course proposée (200) ou rien (204) |
| POST | `/v1/delivery/courier/offers/{id}/accept`, `/decline` | `livreur` : accepter / refuser |
| GET | `/v1/delivery/deliveries/{id}/courier-position` | expéditeur, opérateur : livreur en direct (dès l'attribution) |
| GET | `/v1/delivery/track/{jeton}/courier-position` | public : livreur en direct, quand le colis est en route |
| GET | `/v1/rides/config` | public : services Course ouverts |
| POST | `/v1/rides/quotes` | public : prix d'un trajet, moto et voiture |
| GET, POST | `/v1/rides`, `/v1/rides/{id}`, `/cancel`, `/rating`, `/driver-position` | connecté : ses trajets |
| GET, PUT, POST | `/v1/rides/driver/...` | `livreur` : dossier de chauffeur, propositions, étapes du trajet |
| GET | `/v1/rentals/vehicles`, `/{id}/photo` | public : catalogue de location |
| GET, POST | `/v1/rentals`, `/{id}`, `/accept`, `/cancel` | connecté : ses demandes de location |
| GET, POST, PUT | `/v1/rentals/mine...` | connecté : ses voitures proposées |
| | `/v1/rides/admin/...`, `/v1/rentals/admin/...` | équipe : prix, chauffeurs, voitures, demandes |
| GET | `/v1/food/config`, `/restaurants`, `/restaurants/{id}`, `/photos/{id}` | public : Manger ouvert ?, restaurants qui livrent à une adresse, carte |
| GET, POST | `/v1/food/orders`, `/{id}`, `/cancel`, `/rating`, `/courier-position` | connecté : ses commandes ; `?known=&wait=25` attend la suite |
| GET, PUT, POST, DELETE | `/v1/food/mine...` | connecté : son restaurant (fiche, carte, photos, ouverture) et ses commandes en direct (`/mine/live`) |
| | `/v1/food/admin/...` | équipe : restaurants, commission (`admin`), commandes, montants dus (`admin`) |
| GET | `/v3/api-docs`, `/swagger-ui.html` | public |

**Attribution automatique** (`delivery.dispatch`) : toutes les 3 s, chaque livraison en attente (express d'abord)
est proposée au livreur libre le plus proche du ramassage (en ligne, position de moins de 2 min, sans colis en
charge, dans un rayon de 8 km). Il a 30 s pour accepter ; refus ou silence → livreur suivant. Réglages :
`izimboa.delivery.dispatch.*`.

Erreurs au format Problem Details (RFC 9457), avec un champ `code` stable
(`outside-service-area`, `quote-required`, `invalid-transition`, `wrong-handover-code`, `handover-locked`…).

## Tests

`./gradlew test` — unitaires, sécurité, frontières de modules, et parcours complets de livraison sur un vrai
PostgreSQL : via Docker (Testcontainers) quand il est disponible, et toujours dans GitHub Actions
(`.github/workflows/backend-ci.yml`). Sans Docker, pointer une base vide :
`TEST_DB_URL=jdbc:postgresql://localhost:5432/izimboa_test ./gradlew test`.

## Variables d'environnement

| Variable | Défaut (local) |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/izimboa` |
| `DB_USER` / `DB_PASSWORD` | `izimboa` / `izimboa` |
| `KEYCLOAK_ISSUER` | `http://localhost:8081/realms/izimboa` |
| `PORT` | `8080` |
