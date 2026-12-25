#!/bin/sh
# Signs the Mac app, and puts it in a signed PhonePaste.dmg.
#
#     sign-mac.sh UNSIGNED_APP_ZIP
#
# CERTIFICATE_BASE64 and CERTIFICATE_PASSWORD are a PKCS12 "Developer ID Application".
set -eu

app=$1
certificate="$RUNNER_TEMP/certificate.p12"
keychain="$RUNNER_TEMP/signing.keychain-db"
trap 'rm -f "$certificate"; security delete-keychain "$keychain"' EXIT
keychain_password=$(uuidgen)
security create-keychain -p "$keychain_password" "$keychain"
security set-keychain-settings "$keychain"
security unlock-keychain -p "$keychain_password" "$keychain"
printf %s "$CERTIFICATE_BASE64" | base64 --decode > "$certificate"
security import "$certificate" -f pkcs12 -P "$CERTIFICATE_PASSWORD" \
  -k "$keychain" -T /usr/bin/codesign
# Without it, codesign waits for someone to allow it to use the key.
security set-key-partition-list -S apple-tool:,apple: -s \
  -k "$keychain_password" "$keychain" > /dev/null
# codesign looks for Apple's intermediate certificates in this list.
security list-keychains -d user -s "$keychain" login.keychain-db

ditto -x -k "$app" disk
codesign --force --options runtime --timestamp \
  --sign "Developer ID Application" disk/PhonePaste.app
codesign --verify --strict --verbose=2 disk/PhonePaste.app

ln -s /Applications disk/Applications
hdiutil create -volname PhonePaste -srcfolder disk -format UDZO PhonePaste.dmg
codesign --timestamp --sign "Developer ID Application" PhonePaste.dmg
