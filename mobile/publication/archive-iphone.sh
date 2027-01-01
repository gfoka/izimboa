#!/usr/bin/env bash
# Construit une application iPhone et l'envoie à App Store Connect (TestFlight). Lancé sur un Mac par GitHub Actions.
#   bash mobile/publication/archive-iphone.sh izimboa-ios essai              compilation de publication, sans signature ni envoi
#   VERSION=1.0.120 BUILD=120.1 bash mobile/publication/archive-iphone.sh izimboa-ios envoi
# Pour « envoi » : ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8, TEAM_ID (secrets GitHub).
set -euo pipefail
APPLICATION=$1; MODE=$2
ICI=$(cd "$(dirname "$0")" && pwd)
T=${RUNNER_TEMP:-$(mktemp -d)}
case "$APPLICATION" in
  izimboa-ios) SCHEME=Izimboa ;;
  izimboa-pro-ios) SCHEME=IzimboaPro ;;
  *) echo "Application inconnue : $APPLICATION"; exit 1 ;;
esac

# Apple refuse les versions construites avec un Xcode antérieur au 26.
XCODE=$(xcodebuild -version | awk 'NR==1 { print int($2) }')
[ "$XCODE" -ge 26 ] || { echo "::error::Xcode $XCODE : Apple demande Xcode 26 ou plus récent."; exit 1; }

if ! command -v xcodegen >/dev/null 2>&1; then
  curl -sSfL -o "$T/xcodegen.zip" https://github.com/yonaskolb/XcodeGen/releases/download/2.44.1/xcodegen.zip
  echo "a2e905fb68446e9bb4008cdfe2e13e3f176d0cbcca828b71770f8e53fca91b73  $T/xcodegen.zip" | shasum -a 256 -c
  unzip -qo "$T/xcodegen.zip" -d "$T"
  export PATH="$T/xcodegen/bin:$PATH"
fi
cd "$ICI/../$APPLICATION"
xcodegen generate

lancer() { # le journal complet n'est montré qu'en cas d'échec
  "$@" > "$T/xcodebuild.log" 2>&1 || { grep -E "error:" "$T/xcodebuild.log" | sort -u | head -40 || true; tail -n 60 "$T/xcodebuild.log"; exit 1; }
}
ARCHIVE=(xcodebuild archive -project "$SCHEME.xcodeproj" -scheme "$SCHEME" -configuration Release
  -destination "generic/platform=iOS" -archivePath "$T/$SCHEME.xcarchive")

if [ "$MODE" = essai ]; then
  lancer "${ARCHIVE[@]}" CODE_SIGNING_ALLOWED=NO
  echo "$APPLICATION : la version de publication se construit."
  exit 0
fi

CLE="$T/AuthKey_$ASC_KEY_ID.p8"
trap 'rm -f "$CLE"' EXIT
case "$ASC_KEY_P8" in
  *"PRIVATE KEY"*) printf '%s\n' "$ASC_KEY_P8" > "$CLE" ;;
  *) printf '%s' "$ASC_KEY_P8" | base64 --decode > "$CLE" ;;
esac
AUTH=(-allowProvisioningUpdates -authenticationKeyPath "$CLE" -authenticationKeyID "$ASC_KEY_ID" -authenticationKeyIssuerID "$ASC_ISSUER_ID")
lancer "${ARCHIVE[@]}" "${AUTH[@]}" DEVELOPMENT_TEAM="$TEAM_ID" CODE_SIGN_STYLE=Automatic \
  MARKETING_VERSION="$VERSION" CURRENT_PROJECT_VERSION="$BUILD"
cat > "$T/export.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>method</key><string>app-store-connect</string>
  <key>destination</key><string>upload</string>
  <key>teamID</key><string>$TEAM_ID</string>
  <key>signingStyle</key><string>automatic</string>
  <key>manageAppVersionAndBuildNumber</key><false/>
</dict></plist>
PLIST
lancer xcodebuild -exportArchive -archivePath "$T/$SCHEME.xcarchive" -exportOptionsPlist "$T/export.plist" -exportPath "$T/export" "${AUTH[@]}"
echo "$APPLICATION : version $VERSION ($BUILD) envoyée à App Store Connect."
