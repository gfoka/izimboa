# Izimboa

Documentation : `docs/README.md`. Décisions : `docs/decisions.md`. Textes et code commentés en français simple.

## Mise à jour d'une application mobile

Une fusion dans `main` publie l'application et sa fiche sans autre étape (`mobile/publication/README.md`). Dans la même pull request :

- réécrire les notes de version pour les utilisateurs : `store/fiche/fr-FR/changelogs/default.txt` (Android) ou
  `store/fiche/fr-FR/release_notes.txt` (iPhone) ;
- mettre à jour la description si une fonction apparaît ou disparaît ;
- si un écran montré dans une fiche Google Play change, refaire les images : `mobile/publication/images-android.sh`.

Aucune clé ni aucun mot de passe dans le dépôt, qui est public.
