# Identité visuelle

> Statut : **direction retenue**, à affiner par un graphiste avant impression ou dépôt de marque.

## Logo
- **Symbole** : un « i » minuscule dont le point est remplacé par une **flèche orange** qui part vers le haut et la droite. La tige évoque une personne debout ; la flèche, le mouvement et le départ.
- **Logotype** : « izimboa » en minuscules, police **Outfit** (600), bleu nuit, approche serrée.
- **Architecture de marque monolithique** : un seul logo Izimboa ; chaque produit garde la tige du « i » et seul le point change, dans la couleur du produit :
  - **Delivery** : un colis en mouvement (orange)
  - **Go** : la flèche du départ (vert)
  - **Fly** : un avion en papier qui décolle (bleu ciel)
  - **Buy** : une étiquette de prix (violet)
- **Icônes d'application** : le symbole en blanc sur la couleur du produit (bleu nuit pour Izimboa, avec la flèche orange).
- Piste « aigle » étudiée puis **écartée**.

## Couleurs
| Rôle | Nom | Code |
|---|---|---|
| Principale | Bleu nuit | `#0B2545` |
| Accent | Orange soleil | `#F28C28` |
| Fond | Gris nuage | `#F4F6F9` |
| Texte secondaire | Gris ardoise | `#4A5A70` |
| Delivery | Orange | `#E0640E` |
| Go | Vert | `#1E9E6A` |
| Fly | Bleu ciel | `#2B8FD6` |
| Buy | Violet | `#7A4CC2` |

## Typographie
- **Outfit** : titres et logo
- **Inter** : textes et interfaces

## Photos du site vitrine

- Photos lumineuses et nettes : personnes souriantes ou au travail, paysages et lieux reconnaissables du Cameroun et d'Afrique centrale. Pas de scènes de rue encombrées.
- Une seule liste : `web/vitrine/src/config/photos.ts` (texte alternatif, auteur, point focal). Licence Unsplash, auteur crédité.
- Le texte ne couvre jamais un visage.

## Applications mobiles (Android et iPhone)
Les mêmes règles partout : Izimboa Pro, Izimboa Android, Izimboa iPhone (`ui/Theme.kt`, `ui/Components.kt`, `UI/Theme.swift`).
- **Polices embarquées** (licence OFL, `mobile/licences/`) : Outfit pour les titres, montants et boutons ; Inter pour les textes.
- **Jamais de texte orange `#F28C28` sur fond clair** (illisible au soleil) : utiliser `#9A4A00`. L'orange sert aux boutons, avec un texte bleu nuit.
- **Bouton principal** : orange, pleine largeur, 60 points de haut au moins, en bas de l'écran. Désactivé : gris. Vert pour accepter, rouge pour annuler.
- **Cartes** : fond blanc, coins de 24, bord fin `#E1E7EF`, sans ombre (une ombre disparaît en plein soleil).
- **Icône dans un carré teinté** devant chaque ligne importante ; Course en bleu `#2F6FED`, Colis en orange `#E0640E`, Manger en rouge `#D9344E`.
- **Phrases normales**, pas de texte tout en majuscules.
- **Code à 4 chiffres** : une case par chiffre, sur fond bleu nuit.
- Chaque écran doit tenir sur un téléphone de 5 pouces avec un texte agrandi.
