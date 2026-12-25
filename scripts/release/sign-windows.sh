#!/bin/sh
# Signs the Windows installer for the app that updates itself, as INSTALLER.sig.
# Windows itself knows nothing of this signature.
#
#     sign-windows.sh PhonePaste-Setup.exe 1.2.3
#
# UPDATE_KEY is the Ed25519 key, as PEM, that packaging/windows/update-key.der belongs to.
set -eu

installer=$1
version=$2
public="$(dirname "$0")/../../packaging/windows/update-key.der"
folder=$(mktemp -d)
trap 'rm -rf "$folder"' EXIT
(umask 077 && printf '%s\n' "$UPDATE_KEY" > "$folder/key.pem")

# The same text as `signed_text` in src/releases.rs.
hash=$(openssl dgst -sha256 -r "$installer" | cut -d ' ' -f 1)
printf 'phonepaste windows %s %s' "$version" "$hash" > "$folder/text"
openssl pkeyutl -sign -rawin -inkey "$folder/key.pem" -in "$folder/text" -out "$installer.sig"
# With another key, every app would refuse the update.
openssl pkeyutl -verify -rawin -pubin -keyform DER -inkey "$public" \
    -in "$folder/text" -sigfile "$installer.sig"
