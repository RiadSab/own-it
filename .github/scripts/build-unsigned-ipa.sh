#!/usr/bin/env bash
# Builds the Release iPhone app without signing and packs it as an .ipa: a zip with the app in a Payload folder.
# Testers sign it with their own Apple ID, for example with xtool.
#
# Usage: build-unsigned-ipa.sh <path of the .ipa to write>
set -euo pipefail

ipa="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
derived_data=build/ios-device
staging=build/ipa

xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release \
    -destination 'generic/platform=iOS' -derivedDataPath "$derived_data" CODE_SIGNING_ALLOWED=NO build

rm -rf "$staging" "$ipa"
mkdir -p "$staging/Payload"
cp -R "$derived_data/Build/Products/Release-iphoneos/again-and-again.app" "$staging/Payload/"
(cd "$staging" && zip -qry "$ipa" Payload)
echo "Wrote $ipa"
