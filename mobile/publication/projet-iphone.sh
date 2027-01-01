#!/usr/bin/env bash
# Prépare le projet Xcode d'une application iPhone à partir de son project.yml (XcodeGen). Le même script partout :
#   - Xcode Cloud l'appelle avant chaque compilation (ci_scripts/ci_post_clone.sh) : il y met le numéro de version ;
#   - les contrôles GitHub l'appellent de la même façon (essai-iphone.sh) ;
#   - sur le Mac : bash mobile/publication/projet-iphone.sh izimboa-ios ouvrir
set -euo pipefail
APPLICATION=$1
ICI=$(cd "$(dirname "$0")" && pwd)
PROJET="$ICI/../$APPLICATION"
[ -f "$PROJET/project.yml" ] || { echo "Application inconnue : $APPLICATION"; exit 1; }
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT

# Version fixe et vérifiée : le même projet sur toutes les machines.
curl -sSfL --retry 3 -o "$T/xcodegen.zip" https://github.com/yonaskolb/XcodeGen/releases/download/2.44.1/xcodegen.zip
echo "a2e905fb68446e9bb4008cdfe2e13e3f176d0cbcca828b71770f8e53fca91b73  $T/xcodegen.zip" | shasum -a 256 -c
unzip -qo "$T/xcodegen.zip" -d "$T"

cd "$PROJET"
NOM=$(awk '$1 == "name:" { print $2; exit }' project.yml)
if [ -n "${CI_BUILD_NUMBER:-}" ]; then
  # Xcode Cloud numérote ses compilations : 1.0.0 dans project.yml devient 1.0.<numéro>, toujours croissant.
  sed -E -i.bak \
    -e "s/^( *MARKETING_VERSION: \"[0-9]+\.[0-9]+)\.[0-9]+\"/\1.$CI_BUILD_NUMBER\"/" \
    -e "s/^( *CURRENT_PROJECT_VERSION:) .*/\1 \"$CI_BUILD_NUMBER\"/" \
    -e "s/^( *DEVELOPMENT_TEAM:) .*/\1 \"${CI_TEAM_ID:-}\"/" project.yml
  rm project.yml.bak
  grep -Eq "^ *MARKETING_VERSION: \"[0-9]+\.[0-9]+\.$CI_BUILD_NUMBER\"" project.yml || { echo "MARKETING_VERSION introuvable dans project.yml (attendu : \"1.0.0\")"; exit 1; }
fi
"$T/xcodegen/bin/xcodegen" generate
if [ "${2:-}" = ouvrir ]; then open "$NOM.xcodeproj"; fi
