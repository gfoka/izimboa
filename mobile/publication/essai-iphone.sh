#!/usr/bin/env bash
# Pull request : construit la version de publication comme Xcode Cloud le fera (même préparation), sans signature ni envoi.
#   bash mobile/publication/essai-iphone.sh izimboa-ios
set -euo pipefail
APPLICATION=$1
RACINE=$(cd "$(dirname "$0")/../.." && pwd)
T=$(mktemp -d)

# Apple refuse les versions construites avec un Xcode antérieur au 26.
XCODE=$(xcodebuild -version | awk 'NR==1 { print int($2) }')
[ "$XCODE" -ge 26 ] || { echo "::error::Xcode $XCODE : Apple demande Xcode 26 ou plus récent."; exit 1; }

cd "$RACINE/mobile/$APPLICATION"
NOM=$(awk '$1 == "name:" { print $2; exit }' project.yml)
[ -x ci_scripts/ci_post_clone.sh ] || { echo "::error::$APPLICATION : ci_scripts/ci_post_clone.sh absent ou non exécutable."; exit 1; }
(cd ci_scripts && CI_PRIMARY_REPOSITORY_PATH="$RACINE" CI_BUILD_NUMBER=987 CI_TEAM_ID="" ./ci_post_clone.sh)

# Apple demande que le projet Xcode soit dans le dépôt. Il y est, même s'il est refait à chaque compilation.
if ! git ls-files --error-unmatch "$NOM.xcodeproj/project.pbxproj" >/dev/null 2>&1; then
  # Sans Mac sous la main, il se récupère dans les annotations de cette tâche : base64 -d | tar xJ
  COPYFILE_DISABLE=1 tar cJf "$T/projet.txz" "$NOM.xcodeproj/project.pbxproj" "$NOM.xcodeproj/xcshareddata"
  base64 -i "$T/projet.txz" | tr -d '\n' | fold -w 3800 | awk -v nom="$NOM" '{ print "::notice title=" nom ".xcodeproj " NR "::" $0 } END { print "" }'
  echo "::error::$NOM.xcodeproj n'est pas dans le dépôt : Xcode Cloud ne trouvera pas le projet."
  exit 1
fi

xcodebuild archive -project "$NOM.xcodeproj" -scheme "$NOM" -configuration Release -destination "generic/platform=iOS" \
  -archivePath "$T/$NOM.xcarchive" CODE_SIGNING_ALLOWED=NO > "$T/xcodebuild.log" 2>&1 || {
    grep -E "error:" "$T/xcodebuild.log" | sort -u | head -40 || true; tail -n 60 "$T/xcodebuild.log"; exit 1; }
VERSION=$(/usr/libexec/PlistBuddy -c "Print :ApplicationProperties:CFBundleShortVersionString" "$T/$NOM.xcarchive/Info.plist")
case "$VERSION" in *.987) echo "$APPLICATION : la version de publication se construit ($VERSION)." ;;
  *) echo "::error::$APPLICATION : version $VERSION, le numéro de Xcode Cloud n'est pas repris."; exit 1 ;; esac
# Sans ce fichier, Apple peut refuser la version : il déclare les données collectées et l'usage de certaines fonctions d'iOS.
plutil -lint "$T/$NOM.xcarchive/Products/Applications/$NOM.app/PrivacyInfo.xcprivacy" || {
  echo "::error::$APPLICATION : PrivacyInfo.xcprivacy absent ou illisible (modèle : mobile/izimboa-ios/Izimboa/PrivacyInfo.xcprivacy)."; exit 1; }
