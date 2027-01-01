#!/bin/sh
# Lancé par Xcode Cloud après la copie du dépôt. Identique pour toutes les applications : tout est dans projet-iphone.sh.
set -e
cd "$(dirname "$0")/.."
exec bash "$CI_PRIMARY_REPOSITORY_PATH/mobile/publication/projet-iphone.sh" "$(basename "$PWD")"
