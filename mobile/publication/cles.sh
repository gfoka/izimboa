#!/usr/bin/env bash
# Range les clés de publication (Google Play et App Store) dans les secrets GitHub, depuis le Mac.
#   bash mobile/publication/cles.sh
# Lit le dossier .secrets/ à la racine du projet (exclu de Git) ; ce qui manque est simplement signalé :
#   upload.jks, password.txt        clé de signature Android (la même pour Izimboa et Izimboa Pro)
#   play-service-account.json       compte de service Google Play
#   AuthKey_XXXXXXXXXX.p8           clé d'API App Store Connect
# Peut être relancé sans risque. Aucune clé n'est affichée.
set -euo pipefail
cd "$(dirname "$0")/../.."
S=.secrets
REPO=gfoka/izimboa
if ! command -v gh >/dev/null 2>&1; then
  echo "L'outil GitHub (gh) n'est pas installé : brew install gh   puis   gh auth login"
  exit 1
fi
gh auth status >/dev/null 2>&1 || { echo "Connectez-vous d'abord : gh auth login"; exit 1; }

echo "1. Clé de signature Android"
if [ -f "$S/upload.jks" ] && [ -f "$S/password.txt" ]; then
  PASS=$(tr -d '\r\n' < "$S/password.txt")
  if command -v keytool >/dev/null 2>&1 && keytool -help >/dev/null 2>&1 \
    && ! printf '%s\n' "$PASS" | keytool -list -keystore "$S/upload.jks" -alias izimboa-upload >/dev/null 2>&1; then
    echo "   Le mot de passe de password.txt n'ouvre pas upload.jks : rien n'est envoyé."; exit 1
  fi
  base64 < "$S/upload.jks" | tr -d '\n' | gh secret set ANDROID_KEYSTORE_BASE64 -R "$REPO"
  printf '%s' "$PASS" | gh secret set ANDROID_KEYSTORE_PASSWORD -R "$REPO"
  printf '%s' "$PASS" | gh secret set ANDROID_KEY_PASSWORD -R "$REPO"
  printf 'izimboa-upload' | gh secret set ANDROID_KEY_ALIAS -R "$REPO"
else
  echo "   Manque $S/upload.jks ou $S/password.txt."
fi

echo "2. Compte de service Google Play"
if [ -f "$S/play-service-account.json" ]; then
  grep -q '"private_key"' "$S/play-service-account.json" || { echo "   Ce fichier n'est pas une clé de compte de service."; exit 1; }
  gh secret set PLAY_SERVICE_ACCOUNT_JSON -R "$REPO" < "$S/play-service-account.json"
else
  echo "   Manque $S/play-service-account.json (sans lui, la version signée se dépose à la main)."
fi

echo "3. App Store (iPhone)"
P8=$(ls "$S"/AuthKey_*.p8 2>/dev/null | head -1 || true)
if [ -n "$P8" ]; then
  ID=$(basename "$P8" .p8); ID=${ID#AuthKey_}
  read -r -p "   Issuer ID (App Store Connect, Intégrations) : " ISSUER
  read -r -p "   Team ID (compte développeur Apple, Membership details) : " TEAM
  if [ -z "$ISSUER" ] || [ -z "$TEAM" ]; then
    echo "   Il faut les deux : clés Apple non envoyées."
  else
    printf '%s' "$ID" | gh secret set APPSTORE_KEY_ID -R "$REPO"
    printf '%s' "$ISSUER" | gh secret set APPSTORE_ISSUER_ID -R "$REPO"
    printf '%s' "$TEAM" | gh secret set APPLE_TEAM_ID -R "$REPO"
    gh secret set APPSTORE_KEY_P8 -R "$REPO" < "$P8"
  fi
else
  echo "   Manque $S/AuthKey_….p8."
fi

echo "4. Contact et compte de démonstration pour l'examen d'Apple (Entrée pour passer)"
read -r -p "   Votre prénom : " PRENOM
if [ -n "$PRENOM" ]; then
  read -r -p "   Votre nom : " NOM
  read -r -p "   Votre téléphone, avec l'indicatif (+237…) : " TEL
  read -r -p "   Votre e-mail : " MAIL
  read -r -p "   E-mail du compte de démonstration (compte livreur activé) : " DEMO
  read -r -s -p "   Son mot de passe (rien ne s'affiche) : " DEMO_MDP; echo
  if [ -z "$NOM" ] || [ -z "$TEL" ] || [ -z "$MAIL" ] || [ -z "$DEMO" ] || [ -z "$DEMO_MDP" ]; then
    echo "   Il faut tous les champs : rien n'est envoyé."
  else
    printf '%s' "$PRENOM" | gh secret set APPSTORE_REVIEW_FIRST_NAME -R "$REPO"
    printf '%s' "$NOM" | gh secret set APPSTORE_REVIEW_LAST_NAME -R "$REPO"
    printf '%s' "$TEL" | gh secret set APPSTORE_REVIEW_PHONE -R "$REPO"
    printf '%s' "$MAIL" | gh secret set APPSTORE_REVIEW_EMAIL -R "$REPO"
    printf '%s' "$DEMO" | gh secret set APPSTORE_DEMO_USER -R "$REPO"
    printf '%s' "$DEMO_MDP" | gh secret set APPSTORE_DEMO_PASSWORD -R "$REPO"
  fi
fi

echo; echo "Secrets présents dans GitHub :"; gh secret list -R "$REPO"
echo
echo "IMPORTANT : gardez aussi une copie du dossier $S dans un endroit sûr (gestionnaire de mots de passe,"
echo "clé USB rangée). Sans la clé de signature, plus de mise à jour possible sans l'aide de Google."
