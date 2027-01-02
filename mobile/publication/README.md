# Publication automatique des applications

Une mise à jour fusionnée dans `main` est compilée et testée. Si tout passe, elle part vers Google Play et l'App Store avec sa fiche.
Si un test échoue, rien ne part. Le site et l'espace vendeur sont mis en ligne de la même façon, par leurs propres tâches.

| | Android | iPhone |
|---|---|---|
| Tests et captures | GitHub Actions | GitHub Actions |
| Compilation et signature | GitHub Actions | **Xcode Cloud** (25 heures gratuites par mois avec le compte développeur Apple) |
| Envoi, fiche, examen | Fastlane, API Google Play | Fastlane, API App Store Connect |

Xcode Cloud ne démarre qu'une fois les tests réussis : les heures gratuites ne servent qu'aux versions envoyées. S'il échoue, ses
erreurs s'affichent dans la tâche GitHub « Publication iPhone ». Numéro de version : `1.0.<numéro de compilation>` ; les deux premiers
chiffres se changent dans `project.yml`.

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

La fiche Google Play est la même pour le test et pour le public. Si une application est déjà en ligne, un envoi en test interne ne
change donc pas sa fiche : elle part avec **publier au public la version testée**.

Si une version attend encore l'examen d'Apple quand la suivante arrive, la nouvelle la remplace.

## Changer une fiche

Modifier les fichiers du dossier `fiche`. Il fait foi : un texte changé à la main dans la console est remplacé au prochain envoi.
Notes de version : `changelogs/default.txt` (Android), `release_notes.txt` (iPhone), à réécrire à chaque mise à jour visible.
Longueurs et tailles vérifiées à chaque pull request (`ruby mobile/publication/fiches.rb`).
Captures : iPhone, refaites à chaque version (choix et ordre dans `store/captures.txt`) ; Android, `images-android.sh` après un
changement de design.

## À la main

GitHub › Actions › « Publication des applications » › Run workflow : **essayer les clés** (ne change rien), **mettre à jour la
fiche** (textes, et captures des derniers tests pour l'iPhone), ou **publier au public la version testée**.

## Mise en place, une seule fois

Aucune clé dans une conversation ni dans le dépôt. Les fichiers vont dans le dossier `.secrets/` du projet, sur le Mac.

1. **Clé de signature Android** : `upload.jks` et `password.txt` (la même clé pour les deux applications). Si elle est perdue,
   console Play › Intégrité de l'appli › Signature d'application › demander une nouvelle clé d'importation.
2. **Compte de service Google Play**
   - Google Cloud Console, projet `izimboa` : activer « Google Play Android Developer API », puis IAM et administration ›
     Comptes de service › créer `play-publication` (aucun rôle) › Clés › Ajouter une clé › JSON.
     Ranger le fichier sous le nom `play-service-account.json`.
   - Console Play › Utilisateurs et autorisations › Inviter l'adresse e-mail de ce compte, pour les deux applications, avec :
     voir les informations, publier en production, publier sur les pistes de test, gérer la présence sur le Play Store,
     créer et modifier les versions provisoires d'applications (sans elle, une application jamais publiée refuse les envois).
3. **Clé App Store Connect** : Utilisateurs et accès › Intégrations › Clés d'équipe › « + », accès **Admin**. Ranger `AuthKey_….p8`,
   téléchargeable une seule fois, et noter l'**Issuer ID** (même page).
4. **Envoyer les clés à GitHub** : `bash mobile/publication/cles.sh`. Le script demande aussi le contact et le compte de
   démonstration pour Apple, et signale ce qui manque.
5. **Créer les applications** dans les consoles. Ni Google ni Apple ne permettent de l'automatiser.
   - Google Play, Izimboa (`com.izimboa.app`) : créer l'application, déposer une première version en test interne (artefact
     `izimboa-play-…` de la tâche Android), remplir les déclarations (`mobile/izimboa-android/store/fiche-google-play.md`).
   - App Store Connect, Apps › « + » : Izimboa (`com.izimboa.app`, SKU `izimboa-ios`) et Izimboa Pro (`com.izimboa.pro`,
     SKU `izimboa-pro-ios`), en français. Remplir prix (gratuit), disponibilité, âge et confidentialité.
     Identifiant absent de la liste : developer.apple.com › Identifiers › « + » ; pour Izimboa Pro, cocher « Time Sensitive Notifications ».
   - TestFlight › Tests internes › « + » : un groupe, avec les personnes qui essaient les versions.
6. **Relier Xcode Cloud** (ci-dessous), une fois par application iPhone.
7. **Essayer les clés**, puis lancer une première version, la tester, et enfin remplir `PUBLICATION_PUBLIQUE`.

## Relier Xcode Cloud

Sur le Mac, avec Xcode 26, après la fusion dans `main`. Apple n'ouvre pas cette étape à son API.

1. `git pull`, puis `bash mobile/publication/projet-iphone.sh izimboa-ios ouvrir` (ou `izimboa-pro-ios`) : Xcode s'ouvre.
2. Xcode › Settings › Accounts : y mettre le compte Apple. Puis, dans le projet, cible de l'application › Signing & Capabilities ›
   Team : choisir l'équipe.
3. Menu Integrate › Xcode Cloud › Create Workflow (ou rapport « Cloud » › Get Started) : choisir l'application, Next, garder le workflow proposé, Next.
4. Grant Access : autoriser Xcode Cloud sur GitHub, **pour ce dépôt seulement**. Revenir dans Xcode, Next, Complete.
5. Lancer la première compilation sur `main` (Start Build).

Deuxième application du même dépôt : Xcode peut reprendre la liaison de la première (« already associated with a different app »).
Quitter Xcode, déplacer `~/Library/Developer/Xcode/UserData/XcodeCloud` sur le Bureau, puis rouvrir seulement le projet de la deuxième.

Le reste est automatique : au premier envoi, `fastlane/xcode_cloud.rb` crée le workflow « Publication » et désactive celui proposé par
Xcode, qui compilerait à chaque modification.

`PrivacyInfo.xcprivacy`, dans chaque application iPhone, déclare à Apple les données collectées : à garder identique à
`store/fiche-app-store.md`. Si une version n'arrive pas dans TestFlight, « Essayer les clés » affiche la réponse d'Apple.

Le projet `.xcodeproj` est dans le dépôt parce que Xcode Cloud l'exige, mais `project.yml` fait foi : il est refait à chaque compilation.

## Une nouvelle application

Ce dossier sert de modèle. Dans le dépôt de l'application :

1. Copier `mobile/publication`, les workflows de publication et, pour l'iPhone, `ci_scripts/`. Adapter `APPLICATIONS` dans `fiches.rb`
   et les noms dans les workflows ; remplir `store/`.
2. Copier les clés communes, depuis le projet Izimboa sur le Mac : `bash mobile/publication/cles.sh copier`. Le script montre vos
   dépôts, puis qui pourra publier avec ces clés, et attend votre accord. La clé de signature Android n'est pas copiée : chaque
   application a la sienne. Une application publiée sous un autre compte Google ou Apple a besoin des clés de ce compte.
3. Dans la console Play, donner au compte de service l'accès à l'application. Puis étapes 5 à 7 ci-dessus.
