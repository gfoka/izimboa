# Izimboa — application grand public (Android, Kotlin natif)

Application des clients d'Izimboa (décision 80) : **Colis** (livraison en ville, Douala et Yaoundé) dès la version 1,
**Course** (décision 83 : trajets, location de voiture, proposer sa voiture), ouverte ou fermée par le serveur
(`GET /v1/rides/config`), **Manger** plus tard. Les livreurs utilisent **Izimboa Pro** (`mobile/livreur-android`).

| Sujet | Choix |
|---|---|
| Identifiant Google Play | `com.izimboa.app` |
| Interface | Kotlin, Jetpack Compose, Material 3 |
| Connexion | Keycloak (auth.izimboa.com), client `izimboa-mobile`, code WhatsApp, PKCE ; retour `com.izimboa.app:/callback` (schéma propre, `izimboa://` est pris par Izimboa Pro) |
| API | api.izimboa.com, les mêmes routes que l'espace vendeur web |
| Cartes | OpenStreetMap (osmdroid), sans clé Google ; recherche de lieux par l'API (décision 77) |

Captures des écrans sans téléphone : `./gradlew :app:testDebugUnitTest -Droborazzi.test.record=true` (images dans `app/build/screens/`).

## Google Play
Même clé de signature et même marche à suivre qu'Izimboa Pro (`docs/09-configurations.md`, section 11) : la version signée part
en test interne, en brouillon tant que l'application n'a jamais été publiée. Textes, images et déclarations : `store/fiche-google-play.md`.
