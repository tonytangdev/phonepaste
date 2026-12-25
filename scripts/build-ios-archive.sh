#!/bin/sh
# Builds ios/build/PhonePaste.xcarchive for the App Store without any key:
# .github/workflows/release.yml signs and uploads it in another job.
#
#     build-ios-archive.sh 1.2.3 45    # the version, and the number of this build
set -eu

version=$1
build=$2
archive=build/PhonePaste.xcarchive
entitlements=Config/PhonePaste.entitlements

cd ios
rm -rf "$archive"
xcodebuild -quiet archive -project PhonePaste.xcodeproj -scheme PhonePaste \
    -destination 'generic/platform=iOS' -derivedDataPath build -archivePath "$archive" \
    CODE_SIGNING_ALLOWED=NO MARKETING_VERSION="$version" CURRENT_PROJECT_VERSION="$build"

# The export copies the entitlements from the signature it replaces. With none
# to copy it still succeeds, and the app and its share extension no longer share
# the pairing. This signature belongs to nobody and needs no key.
app="$archive/Products/Applications/PhonePaste.app"
codesign --force --sign - "$app/PlugIns/Controls.appex"
for bundle in "$app/PlugIns/Share.appex" "$app"; do
    codesign --force --sign - --generate-entitlement-der --entitlements "$entitlements" "$bundle"
done
echo "Built ios/$archive"
