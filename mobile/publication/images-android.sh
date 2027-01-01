#!/usr/bin/env bash
# Refait les images d'une fiche Google Play à partir des vrais écrans de l'application, après un changement de design.
#   bash mobile/publication/images-android.sh izimboa-android      ou livreur-android
# Demande le SDK Android et Node avec Playwright. Regardez les images avant de les valider.
set -euo pipefail
cd "$(dirname "$0")/../$1"
T=$(mktemp -d); mkdir "$T/out"
./gradlew :app:testDebugUnitTest -Droborazzi.test.record=true --rerun-tasks -q
cp store/src/* app/build/screens/*.png ../../infra/keycloak-theme/izimboa/login/resources/fonts/*.woff2 "$T"
node store/src/render.js "$T"
I=store/fiche/fr-FR/images
cp "$T/out/icon.png" "$I/icon.png"
cp "$T/out/feature.png" "$I/featureGraphic.png"
for f in "$T"/out/shot*.png; do n=${f##*/shot}; cp "$f" "$I/phoneScreenshots/$n"; done
rm -rf "$T"
