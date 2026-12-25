#!/bin/sh
# Signs the Android app as phonepaste.apk and its Google Play bundle as phonepaste.aab.
#
#     sign-android.sh UNSIGNED_APK UNSIGNED_BUNDLE
#
# KEYSTORE_BASE64 and KEYSTORE_PASSWORD are a PKCS12 keystore with one key.
set -eu

apk=$1
bundle=$2
keystore="${RUNNER_TEMP:-/tmp}/release.p12"
trap 'rm -f "$keystore"' EXIT
printf %s "$KEYSTORE_BASE64" | base64 --decode > "$keystore"
apksigner=$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -n 1)
"$apksigner" sign --ks "$keystore" --ks-type PKCS12 --ks-pass env:KEYSTORE_PASSWORD \
  --out phonepaste.apk "$apk"
"$apksigner" verify --print-certs phonepaste.apk
# apksigner does not sign bundles; jarsigner wants the key's name.
key=$(keytool -J-Duser.language=en -list -v -keystore "$keystore" -storetype PKCS12 \
  -storepass:env KEYSTORE_PASSWORD | sed -n 's/^Alias name: //p')
jarsigner -keystore "$keystore" -storetype PKCS12 -storepass:env KEYSTORE_PASSWORD \
  -signedjar phonepaste.aab "$bundle" "$key"
jarsigner -verify phonepaste.aab | grep -F 'jar verified.'
