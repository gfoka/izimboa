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

Une fois pour toutes, dans App Store Connect :

1. Créer l'app : Apps › « + » › Nouvelle app, iOS, nom « Izimboa », langue française, identifiant `com.izimboa.app`
   (l'enregistrer d'abord dans Certificates, Identifiers & Profiles si la liste ne le propose pas), SKU `izimboa-ios`.
2. Créer une clé d'API : Utilisateurs et accès › Intégrations › Clés App Store Connect, accès « Gestionnaire d'apps ».
   Télécharger le fichier `.p8` (une seule fois).
3. Dans GitHub, Settings › Secrets and variables › Actions, ajouter vous-même :
   `APPSTORE_KEY_ID`, `APPSTORE_ISSUER_ID`, `APPSTORE_KEY_P8` (contenu du fichier .p8), `APPLE_TEAM_ID`
   (Membership details du compte développeur). Ne jamais les mettre dans le dépôt ni dans une conversation.

Ensuite : Actions › « Application Izimboa (iPhone) » › Run workflow, cocher « upload ». La version arrive dans
TestFlight en 10 à 30 minutes ; on la teste sur un iPhone, puis on la soumet à l'examen d'Apple.
