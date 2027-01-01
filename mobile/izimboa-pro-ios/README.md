# Izimboa Pro pour iPhone (SwiftUI, natif)

L'application des livreurs et chauffeurs Izimboa sur iPhone : les mêmes écrans, les mêmes textes et le même serveur que
la version Android (`mobile/livreur-android`). Passer en ligne, recevoir une course qui sonne, l'accepter en 30 secondes,
ramasser, livrer avec le code du client ; transporter des passagers ; déposer son dossier et ses documents.

| | |
|---|---|
| Langage | Swift, SwiftUI, concurrence Swift ; aucune bibliothèque externe |
| iPhone | iOS 16 et plus, identifiant `com.izimboa.pro` |
| Connexion | Keycloak, client `izimboa-mobile`, code + PKCE, retour `izimboa://livreur/callback` (déjà autorisé). `Auth.swift` et `Keychain.swift` sont **partagés** avec `mobile/izimboa-ios` |
| Hors connexion | base SQLite chiffrée par iOS (Data Protection), exclue d'iCloud : positions et actions gardées sans réseau, renvoyées dans l'ordre avec leur heure réelle |
| Position | en course, 1 point / 15 m ; en attente, 1 point / minute ; envois groupés (20 s en course, 45 s en attente) |
| Courses | attente longue (20 s) tant que le livreur est en ligne, écran éteint compris ; sonnerie de 28 s en notification, en boucle à l'écran |

## Différences avec Android, imposées par iOS

- **Rester en ligne écran éteint** : iOS laisse travailler l'application tant qu'elle suit la position. L'indicateur bleu de
  localisation reste visible. Depuis iOS 16.4, il faut une précision de 100 m ou mieux et aucun filtre de distance : le tri des
  positions se fait donc dans l'application (`FixFilter`).
- **Application fermée à la main** (balayée) : iOS arrête tout, aucune course n'arrive. L'application envoie alors une
  notification « Izimboa Pro est fermée ». À la réouverture, le livreur est toujours en ligne et le suivi reprend.
- **Pas d'écran plein écran sur téléphone verrouillé** : iOS le réserve aux appels. La course arrive en notification sonore,
  marquée urgente (elle passe le mode Concentration) ; la toucher ouvre la proposition.
- **Notifications du serveur (Firebase) : pas encore sur iPhone.** Elles demandent une clé APNs du compte Apple.

## Organisation

`Domain` (règles pures), `Data` (API, modèles, serveur simulé), `Offline` (base, envois), `Tracking` (état du livreur, GPS,
sonnerie), `Onboarding` (dossiers, photos), `Screens`, `UI/Theme.swift` (couleurs, tailles et composants).

## Compiler et tester

```
brew install xcodegen
cd mobile/izimboa-pro-ios && xcodegen generate && open IzimboaPro.xcodeproj
```

`Info.plist` et les autorisations sont générés depuis `project.yml`. Démonstration sans réseau : argument de lancement
`-demoScreen` suivi d'un parcours (`flow-delivery`, `flow-ride`, `flow-file`, `flow-driver` ; code du client 1234) ou d'un écran
(voir `App/DemoScreens.swift`).

`.github/workflows/ios-izimboa-pro.yml` compile, joue les tests et les parcours complets sur un iPhone simulé, et produit les
captures 6,9 pouces de l'App Store (artefacts, puis branche `play-uploads`, dossier `izimboa-pro-ios/screens`).

À vérifier sur un vrai iPhone avant la mise en ligne, car le simulateur ne le permet pas : réception d'une course écran éteint
pendant au moins 30 minutes, bouton silencieux, appareil photo, batterie sur une demi-journée.

## Envoi vers l'App Store

1. App Store Connect : Apps › « + » › Nouvelle app, iOS, nom « Izimboa Pro », français, identifiant `com.izimboa.pro`
   (à enregistrer d'abord dans Certificates, Identifiers & Profiles, avec la capacité « Time Sensitive Notifications »), SKU `izimboa-pro-ios`.
2. Secrets GitHub `APPSTORE_KEY_ID`, `APPSTORE_ISSUER_ID`, `APPSTORE_KEY_P8`, `APPLE_TEAM_ID` : les mêmes que pour l'application
   Izimboa (voir `mobile/izimboa-ios/README.md`). Ne jamais les mettre dans le dépôt ni dans une conversation.
3. Ensuite l'envoi est automatique : `publication-iphone.yml` part quand « Izimboa Pro (iPhone) » réussit sur `main`.

Textes de la fiche : `store/fiche-app-store.md`.
