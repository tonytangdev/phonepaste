#!/bin/sh
# Signs an archive for the App Store and uploads it to App Store Connect.
#
#     upload-ios.sh PhonePaste.xcarchive
#
# IOS_CERTIFICATE_BASE64 and IOS_CERTIFICATE_PASSWORD are an "Apple
# Distribution" certificate with its key; the rest is in app_store_connect.py.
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
security find-certificate -c "Apple Distribution" -p "$keychain" > "$work/certificate.pem"
team=$(openssl x509 -in "$work/certificate.pem" -noout -subject -nameopt multiline |
    sed -n 's/^ *organizationalUnitName *= //p')
serial=$(openssl x509 -in "$work/certificate.pem" -noout -serial | sed 's/^serial=//')

python3 scripts/release/export_options.py "$archive" "$serial" "$team" "$work/options.plist"
printf %s "$APP_STORE_KEY" > "$work/key.p8"
xcodebuild -exportArchive -archivePath "$archive" -exportPath "$work/export" \
    -exportOptionsPlist "$work/options.plist" \
    -authenticationKeyPath "$work/key.p8" -authenticationKeyID "$APP_STORE_KEY_ID" \
    -authenticationKeyIssuerID "$APP_STORE_ISSUER_ID"
