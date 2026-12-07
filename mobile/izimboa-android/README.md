# Izimboa — application grand public (Android, Kotlin natif)

Application des clients d'Izimboa (décision 80) : **Colis** (livraison en ville, Douala et Yaoundé) dès la version 1,
**Course** (VTC) construite mais fermée tant que la licence du ministère des Transports n'est pas obtenue
(`RIDES_ENABLED`), **Manger** plus tard. Les livreurs utilisent **Izimboa Pro** (`mobile/livreur-android`).

| Sujet | Choix |
|---|---|
| Identifiant Google Play | `com.izimboa.app` |
| Interface | Kotlin, Jetpack Compose, Material 3 |
| Connexion | Keycloak (auth.izimboa.com), client `izimboa-mobile`, code WhatsApp, PKCE ; retour `com.izimboa.app:/callback` (schéma propre, `izimboa://` est pris par Izimboa Pro) |
| API | api.izimboa.com, les mêmes routes que l'espace vendeur web |
| Cartes | OpenStreetMap (osmdroid), sans clé Google ; recherche de lieux par l'API (décision 77) |

Captures des écrans sans téléphone : `./gradlew :app:testDebugUnitTest -Droborazzi.test.record=true` (images dans `app/build/screens/`).
