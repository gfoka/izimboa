#!/usr/bin/env bash
# Range les clés de publication (Google Play et App Store) dans les secrets GitHub, depuis le Mac.
#   bash mobile/publication/cles.sh                        les clés d'Izimboa, dans le dépôt Izimboa
#   bash mobile/publication/cles.sh copier                 les clés communes, dans d'autres dépôts à choisir dans la liste
#   bash mobile/publication/cles.sh copier compte/depot    pareil, sans passer par la liste (plusieurs dépôts possibles)
# Lit le dossier .secrets/ à la racine du projet (exclu de Git) ; ce qui manque est simplement signalé :
#   upload.jks, password.txt        clé de signature Android d'Izimboa et d'Izimboa Pro
#   play-service-account.json       compte de service Google Play, commun à toutes les applications
#   AuthKey_XXXXXXXXXX.p8           clé d'API App Store Connect, commune à toutes les applications
# Peut être relancé sans risque. Aucune clé n'est affichée.
set -euo pipefail
cd "$(dirname "$0")/../.."
S=.secrets
IZIMBOA=gfoka/izimboa
if ! command -v gh >/dev/null 2>&1; then
  echo "L'outil GitHub (gh) n'est pas installé : brew install gh   puis   gh auth login"
  exit 1
fi
gh auth status >/dev/null 2>&1 || { echo "Connectez-vous d'abord : gh auth login"; exit 1; }

DEPOTS=("$IZIMBOA")
COPIE=non
if [ "${1:-}" = copier ]; then
  COPIE=oui; shift
  if [ $# -eq 0 ]; then
    echo "Vos dépôts, toutes organisations comprises :"
    gh api --paginate "user/repos?per_page=100&affiliation=owner,organization_member&sort=full_name" \
      --jq '.[] | select(.permissions.admin and (.archived | not)) | "   " + .full_name + (if .private then "" else "   (public)" end)' | grep -v "^   $IZIMBOA\( \|$\)" || true
    read -r -p "Dépôts qui reçoivent les clés, séparés par un espace : " CHOIX
    # shellcheck disable=SC2086 # plusieurs dépôts
    set -- $CHOIX
  fi
  [ $# -gt 0 ] || { echo "Aucun dépôt choisi : rien n'est envoyé."; exit 0; }
  DEPOTS=("$@")
  echo; echo "Ceux qui peuvent écrire dans un de ces dépôts pourront publier sur vos comptes Google Play et Apple :"
  for depot in "${DEPOTS[@]}"; do
    QUI=$(gh api "repos/$depot/collaborators?per_page=100" --jq '[.[] | select(.permissions.push) | .login] | join(", ")') \
      || { echo "   $depot : introuvable, ou vous n'en êtes pas administrateur. Rien n'est envoyé."; exit 1; }
    echo "   $depot : $QUI"
  done
  read -r -p "Envoyer les clés dans ces dépôts ? (oui/non) " ACCORD
  [ "$ACCORD" = oui ] || { echo "Rien n'est envoyé."; exit 0; }
elif [ $# -gt 0 ]; then
  echo "Commande inconnue : $1"; sed -n '2,5p' "$0"; exit 1
fi

# La valeur vient de l'entrée, jamais de la ligne de commande.
ranger() {
  local valeur depot; valeur=$(cat)
  for depot in "${DEPOTS[@]}"; do printf '%s' "$valeur" | gh secret set "$1" -R "$depot"; done
}

echo "1. Clé de signature Android"
if [ "$COPIE" = oui ]; then
  echo "   Non copiée : chaque application garde sa propre clé de signature."
elif [ -f "$S/upload.jks" ] && [ -f "$S/password.txt" ]; then
  PASS=$(tr -d '\r\n' < "$S/password.txt")
  if command -v keytool >/dev/null 2>&1 && keytool -help >/dev/null 2>&1 \
    && ! printf '%s\n' "$PASS" | keytool -list -keystore "$S/upload.jks" -alias izimboa-upload >/dev/null 2>&1; then
    echo "   Le mot de passe de password.txt n'ouvre pas upload.jks : rien n'est envoyé."; exit 1
  fi
  base64 < "$S/upload.jks" | tr -d '\n' | ranger ANDROID_KEYSTORE_BASE64
  printf '%s' "$PASS" | ranger ANDROID_KEYSTORE_PASSWORD
  printf '%s' "$PASS" | ranger ANDROID_KEY_PASSWORD
  printf 'izimboa-upload' | ranger ANDROID_KEY_ALIAS
else
  echo "   Manque $S/upload.jks ou $S/password.txt."
fi

echo "2. Compte de service Google Play"
if [ -f "$S/play-service-account.json" ]; then
  grep -q '"private_key"' "$S/play-service-account.json" || { echo "   Ce fichier n'est pas une clé de compte de service."; exit 1; }
  ranger PLAY_SERVICE_ACCOUNT_JSON < "$S/play-service-account.json"
else
  echo "   Manque $S/play-service-account.json (sans lui, la version signée se dépose à la main)."
fi

echo "3. App Store (iPhone)"
P8=$(ls "$S"/AuthKey_*.p8 2>/dev/null | head -1 || true)
if [ -n "$P8" ]; then
  ID=$(basename "$P8" .p8); ID=${ID#AuthKey_}
  # Demandé une seule fois, puis gardé à côté de la clé.
  ISSUER=$(cat "$S/issuer-id.txt" 2>/dev/null || true)
  [ -n "$ISSUER" ] || read -r -p "   Issuer ID (App Store Connect, Intégrations) : " ISSUER
  if [ -z "$ISSUER" ]; then
    echo "   Il faut cet identifiant : clé Apple non envoyée."
  else
    printf '%s' "$ISSUER" > "$S/issuer-id.txt"
    printf '%s' "$ID" | ranger APPSTORE_KEY_ID
    printf '%s' "$ISSUER" | ranger APPSTORE_ISSUER_ID
    ranger APPSTORE_KEY_P8 < "$P8"
  fi
else
  echo "   Manque $S/AuthKey_….p8."
fi

echo "4. Contact et compte de démonstration pour l'examen d'Apple (Entrée pour passer)"
if [ "$COPIE" = oui ] && [ ${#DEPOTS[@]} -gt 1 ]; then
  echo "   À faire dépôt par dépôt : le compte de démonstration est propre à chaque application."
else
  read -r -p "   Votre prénom : " PRENOM
  if [ -n "$PRENOM" ]; then
    read -r -p "   Votre nom : " NOM
    read -r -p "   Votre téléphone, avec l'indicatif (+237…) : " TEL
    # Apple refuse un numéro sans indicatif : neuf chiffres, c'est un numéro du Cameroun.
    TEL=$(printf '%s' "$TEL" | tr -d ' .()-')
    [[ "$TEL" =~ ^[0-9]{9}$ ]] && TEL="+237$TEL"
    read -r -p "   Votre e-mail : " MAIL
    read -r -p "   E-mail du compte de démonstration (Izimboa : un compte client) : " DEMO
    read -r -s -p "   Son mot de passe (rien ne s'affiche) : " DEMO_MDP; echo
    if [ -z "$NOM" ] || [ -z "$TEL" ] || [ -z "$MAIL" ] || [ -z "$DEMO" ] || [ -z "$DEMO_MDP" ]; then
      echo "   Il faut tous les champs : rien n'est envoyé."
    elif ! [[ "$TEL" =~ ^\+[0-9]{8,15}$ ]]; then
      echo "   Téléphone à écrire avec l'indicatif, par exemple +237600000000 : rien n'est envoyé."
    else
      printf '%s' "$PRENOM" | ranger APPSTORE_REVIEW_FIRST_NAME
      printf '%s' "$NOM" | ranger APPSTORE_REVIEW_LAST_NAME
      printf '%s' "$TEL" | ranger APPSTORE_REVIEW_PHONE
      printf '%s' "$MAIL" | ranger APPSTORE_REVIEW_EMAIL
      printf '%s' "$DEMO" | ranger APPSTORE_DEMO_USER
      printf '%s' "$DEMO_MDP" | ranger APPSTORE_DEMO_PASSWORD
    fi
  fi
  if [ "$COPIE" = non ]; then
    read -r -p "   E-mail du compte livreur de démonstration, pour Izimboa Pro (Entrée pour passer) : " DEMO
    if [ -n "$DEMO" ]; then
      read -r -s -p "   Son mot de passe (rien ne s'affiche) : " DEMO_MDP; echo
      if [ -z "$DEMO_MDP" ]; then
        echo "   Mot de passe vide : rien n'est envoyé."
      else
        printf '%s' "$DEMO" | ranger APPSTORE_DEMO_PRO_USER
        printf '%s' "$DEMO_MDP" | ranger APPSTORE_DEMO_PRO_PASSWORD
      fi
    fi
  fi
fi

for depot in "${DEPOTS[@]}"; do echo; echo "Secrets présents dans $depot :"; gh secret list -R "$depot"; done
echo
echo "IMPORTANT : gardez aussi une copie du dossier $S dans un endroit sûr (gestionnaire de mots de passe,"
echo "clé USB rangée). Sans la clé de signature, plus de mise à jour possible sans l'aide de Google."
