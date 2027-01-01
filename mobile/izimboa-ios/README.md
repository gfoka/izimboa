# Izimboa pour iPhone (SwiftUI, natif)

Application grand public Izimboa sur iPhone : la même que la version Android (`mobile/izimboa-android`).
Service Colis complet (lieu de ramassage et de livraison, prix avant de commander, commande, suivi du livreur
en direct, code de remise, annulation). Course (décision 83 : trajets, location de voiture, proposer sa voiture) s'ouvre ou se
ferme depuis le serveur ; Manger s'affiche « Bientôt ».
Izimboa Pro (livreurs et chauffeurs) est une autre application : `mobile/izimboa-pro-ios`, qui partage le dossier `Izimboa/Auth`.

- iOS 16 et plus, iPhone, français. Identifiant `com.izimboa.app`.
- Connexion Keycloak (auth.izimboa.com, client `izimboa-mobile`) par le navigateur sécurisé d'iOS, code + PKCE,
  retour sur `com.izimboa.app:/callback`. Session gardée dans le trousseau.
- API : api.izimboa.com, mêmes appels que l'application Android.
- Cartes : Apple Plans (MapKit), aucune clé à gérer.

## Compiler

Le projet Xcode est généré par [XcodeGen](https://github.com/yonaskolb/XcodeGen) à partir de `project.yml` :

```
brew install xcodegen
cd mobile/izimboa-ios && xcodegen generate && open Izimboa.xcodeproj
```

Mode démonstration (sans réseau, pour les captures) : argument de lancement `-demoScreen home|parcel|delivery|deliveries|course|newRide|ride|catalog|car|rentCar|rental|myCars|account|login|soon`.

## Intégration continue

`.github/workflows/ios-izimboa.yml` : à chaque modification, compilation, tests et captures d'écran sur un
iPhone 6,9 pouces (taille demandée par l'App Store). Les captures sont dans les artefacts de la tâche et dans la
branche `play-uploads`, dossier `izimboa-ios/screens`.

## Envoi vers l'App Store

Automatique quand les tests réussissent sur `main` : compilation par Xcode Cloud, TestFlight, fiche, puis examen d'Apple. Marche à suivre et clés à fournir :
`mobile/publication/README.md`.
