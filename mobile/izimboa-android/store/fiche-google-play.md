# Fiche Google Play : Izimboa (Android)

Textes à coller dans la console Play (langue par défaut : français). Limites de Google entre parenthèses.
Images dans ce dossier : `icon.png` (512 px), `feature.png` (1024×500), `capture-1.png` à `capture-5.png` (1080×1920).

**Nom de l'application** (30) : Izimboa

**Description courte** (80) :
Colis livrés à Douala et Yaoundé, voitures à louer à l'heure, au jour, au mois

**Description complète** (4000) :
Izimboa livre vos colis à Douala et à Yaoundé, et vous aide à trouver une voiture à louer.

Envoyer un colis
• Choisissez le lieu de ramassage et le lieu de livraison : cherchez un quartier ou un carrefour, utilisez votre position, ou collez la localisation reçue sur WhatsApp.
• Le prix s'affiche avant de commander. Option express si c'est pressé.
• Encaissement à la livraison : le livreur récupère l'argent auprès du destinataire.

Suivre en direct
• Voyez le livreur sur la carte, du ramassage à la remise.
• Votre destinataire reçoit le lien de suivi et son code de remise sur WhatsApp.
• Annulation gratuite tant que le colis n'est pas ramassé.

Louer une voiture
• À l'heure, au jour ou au mois, avec ou sans chauffeur : choisissez dans le catalogue, avec photo et prix.
• Vous envoyez votre demande, l'équipe Izimboa vous répond avec une offre.
• Vous avez une voiture ? Proposez-la pour la période de votre choix.

Simple et sûr
• Connexion par un code reçu sur WhatsApp : aucun mot de passe à retenir.
• Livreurs vérifiés (pièce d'identité et photo).

Une question ? contact@izimboa.com

**Notes de version** (500) :
Nouveau : Course. Louez une voiture à l'heure, au jour ou au mois, avec ou sans chauffeur, ou proposez la vôtre.

**Catégorie** : Cartes et navigation, ou Voyages et infos locales. **E-mail** : contact@izimboa.com. **Site** : https://izimboa.com/cm/fr/
**Téléphone** : laisser vide. **Pays** : Cameroun. **Prix** : gratuit.
**Règles de confidentialité** : https://izimboa.com/cm/fr/confidentialite/
**Suppression de compte** : https://izimboa.com/cm/fr/confidentialite/#suppression-compte

## Contenu de l'application

- Annonces : non. Applis gouvernementales : non. Fonctions financières : aucune. Santé : aucune.
- Public visé : 18 ans et plus.
- Identifiant publicitaire : non.
- **Accès à l'application** : la connexion passe par un code WhatsApp. Donner à Google un compte de démonstration
  (e-mail et mot de passe, option « autre méthode » de la page de connexion). Le mot de passe est saisi par Gilles
  dans la console, jamais écrit ici.

## Sécurité des données

Données chiffrées pendant le transfert ; suppression possible (lien ci-dessus) ; aucune donnée vendue, pas de publicité.
Toutes servent au **fonctionnement de l'application** et à la **gestion du compte** :

| Type | Donnée | Obligatoire |
|---|---|---|
| Position | exacte et approximative, seulement quand on touche « Ma position » | non |
| Informations personnelles | nom, numéro de téléphone, identifiant de compte | oui |
| Informations personnelles | e-mail | non |
| Informations personnelles | adresses de ramassage et de livraison, nom et téléphone du destinataire | pour un colis |
| Informations personnelles | carte d'identité du propriétaire, carte grise | seulement pour proposer une voiture |
| Photos | photo de la voiture | seulement pour proposer une voiture |

## Refaire les images

    ./gradlew :app:testDebugUnitTest -Droborazzi.test.record=true      # depuis mobile/izimboa-android
    T=$(mktemp -d) && mkdir $T/out
    cp store/src/* app/build/screens/*.png ../../infra/keycloak-theme/izimboa/login/resources/fonts/*.woff2 $T
    node store/src/render.js $T                                        # Playwright ; résultat dans $T/out
