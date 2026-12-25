#!/bin/sh
# Signs an archive for the App Store and uploads it to App Store Connect.
#
#     upload-ios.sh PhonePaste.xcarchive
#
# IOS_CERTIFICATE_BASE64 and IOS_CERTIFICATE_PASSWORD are an "Apple
# Distribution" certificate with its key; the rest is the key app_store.py uses,
# with which Xcode fetches the provisioning profiles.
set -eu

archive=$1
work=$(mktemp -d)
keychain="$work/signing.keychain-db"
trap 'security delete-keychain "$keychain" 2>/dev/null || true; rm -rf "$work"' EXIT

keychain_password=$(uuidgen)
security create-keychain -p "$keychain_password" "$keychain"
security set-keychain-settings "$keychain"
security unlock-keychain -p "$keychain_password" "$keychain"
printf %s "$IOS_CERTIFICATE_BASE64" | base64 --decode > "$work/certificate.p12"
security import "$work/certificate.p12" -f pkcs12 -P "$IOS_CERTIFICATE_PASSWORD" \
    -k "$keychain" -T /usr/bin/codesign
# Without it, codesign waits for someone to allow it to use the key.
security set-key-partition-list -S apple-tool:,apple: -s \
    -k "$keychain_password" "$keychain" > /dev/null
security list-keychains -d user -s "$keychain" login.keychain-db

# The team is in the certificate, so the repository need not name it.
team=$(security find-certificate -c "Apple Distribution" -p "$keychain" |
    openssl x509 -noout -subject -nameopt multiline |
    sed -n 's/^ *organizationalUnitName *= //p')
[ -n "$team" ] || { echo "The certificate is not an \"Apple Distribution\" one" >&2; exit 1; }

printf %s "$APP_STORE_KEY" > "$work/key.p8"
options="$work/options.plist"
plutil -create xml1 "$options"
plutil -insert method -string app-store-connect "$options"
plutil -insert destination -string upload "$options"
plutil -insert signingStyle -string automatic "$options"
plutil -insert teamID -string "$team" "$options"
# Otherwise Xcode picks another build number than the one submitted afterwards.
plutil -insert manageAppVersionAndBuildNumber -bool NO "$options"

xcodebuild -exportArchive -archivePath "$archive" -exportPath "$work/export" \
    -exportOptionsPlist "$options" -allowProvisioningUpdates \
    -authenticationKeyPath "$work/key.p8" -authenticationKeyID "$APP_STORE_KEY_ID" \
    -authenticationKeyIssuerID "$APP_STORE_ISSUER_ID"
