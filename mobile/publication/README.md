# Publication automatique des applications

Une mise à jour fusionnée dans `main` est compilée et testée. Si tout passe, elle part vers Google Play et l'App Store avec sa fiche.
Si un test échoue, rien ne part. Le site et l'espace vendeur sont mis en ligne de la même façon, par leurs propres tâches.

| Application | Nom ici | Fiche |
|---|---|---|
| Izimboa, Android | `izimboa-android` | `mobile/izimboa-android/store/fiche` |
| Izimboa Pro, Android | `izimboa-pro-android` | `mobile/livreur-android/store/fiche` |
| Izimboa, iPhone | `izimboa-ios` | `mobile/izimboa-ios/store/fiche` |
| Izimboa Pro, iPhone | `izimboa-pro-ios` | `mobile/izimboa-pro-ios/store/fiche` |

## Test ou public

La variable GitHub `PUBLICATION_PUBLIQUE` (Settings › Secrets and variables › Actions › Variables) liste les applications publiées
directement au public, par exemple `izimboa-pro-android,izimboa-android`, ou `toutes`. Les autres s'arrêtent au **test interne**
de Google Play ou à **TestFlight**. Google et Apple examinent chaque version avant de la mettre en ligne : de quelques heures à
quelques jours.

Si une version attend encore l'examen d'Apple quand la suivante arrive, la nouvelle la remplace.

## Changer une fiche

Modifier les fichiers du dossier `fiche`. Il fait foi : un texte changé à la main dans la console est remplacé au prochain envoi.
Notes de version : `changelogs/default.txt` (Android), `release_notes.txt` (iPhone), à réécrire à chaque mise à jour visible.
Longueurs et tailles vérifiées à chaque pull request (`ruby mobile/publication/fiches.rb`).
Captures : iPhone, refaites à chaque version (choix et ordre dans `store/captures.txt`) ; Android, `images-android.sh` après un
changement de design.

## À la main

GitHub › Actions › « Publication des applications » › Run workflow : **essayer les clés** (ne change rien), **mettre à jour la
fiche**, ou **publier au public la version testée**.

## Mise en place, une seule fois

Aucune clé dans une conversation ni dans le dépôt. Les fichiers vont dans le dossier `.secrets/` du projet, sur le Mac.

1. **Clé de signature Android** : `upload.jks` et `password.txt` (la même clé pour les deux applications). Si elle est perdue,
   console Play › Intégrité de l'appli › Signature d'application › demander une nouvelle clé d'importation.
2. **Compte de service Google Play**
   - Google Cloud Console, projet `izimboa` : activer « Google Play Android Developer API », puis IAM et administration ›
     Comptes de service › créer `play-publication` (aucun rôle) › Clés › Ajouter une clé › JSON.
     Ranger le fichier sous le nom `play-service-account.json`.
   - Console Play › Utilisateurs et autorisations › Inviter l'adresse e-mail de ce compte, pour les deux applications, avec :
     voir les informations, publier en production, publier sur les pistes de test, gérer la présence sur le Play Store.
3. **Clé App Store Connect** : Utilisateurs et accès › Intégrations › Clés d'équipe › « + », accès **Admin** (Apple refuse de
   signer avec un accès plus faible). Ranger `AuthKey_….p8`, téléchargeable une seule fois. Noter l'**Issuer ID** (même page) et
   le **Team ID** (developer.apple.com › Account › Membership details).
4. **Envoyer les clés à GitHub** : `bash mobile/publication/cles.sh`. Le script demande aussi le contact et le compte de
   démonstration pour Apple, et signale ce qui manque.
5. **Créer les applications** dans les consoles. Ni Google ni Apple ne permettent de l'automatiser.
   - Google Play, Izimboa (`com.izimboa.app`) : créer l'application, déposer une première version en test interne (artefact
     `izimboa-play-…` de la tâche Android), remplir les déclarations (`mobile/izimboa-android/store/fiche-google-play.md`).
   - App Store Connect, Apps › « + » : Izimboa (`com.izimboa.app`, SKU `izimboa-ios`) et Izimboa Pro (`com.izimboa.pro`,
     SKU `izimboa-pro-ios`), en français. Remplir prix (gratuit), disponibilité, âge et confidentialité.
     Identifiant absent de la liste : developer.apple.com › Identifiers › « + » ; pour Izimboa Pro, cocher « Time Sensitive Notifications ».
6. **Essayer les clés**, puis lancer une première version, la tester, et enfin remplir `PUBLICATION_PUBLIQUE`.
