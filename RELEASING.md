# Releasing

Push a version tag from `main`:

    git tag v0.1.0 && git push origin v0.1.0

The tag becomes the version of every app, and has to be three numbers: to
update themselves, the apps on computers look for `v1.2.3` in the latest release, and for `PhonePaste.dmg` or
`PhonePaste-Setup.exe` with its `.sig`. Once CI has passed
on `main` for that commit and the `release` environment is approved, the Mac app, the APK and the Windows installer
appear under Releases. The Windows installer is signed with a key of
our own only, which the app checks before it updates itself; Windows still warns about it.

The same run sends a phone app to its store when the tagged commit has a What's New text
for that version:

| Text | Where the version goes |
|---|---|
| `android/play/whats-new/0.1.0.txt` | Google Play, to everyone on the track |
| `ios/appstore/whats-new/0.1.0.txt` | Apple's review, then the App Store as soon as it passes |

Without the text, that store keeps the version it has, which suits a release that only
changes the computer. GitHub asks for approval again before the Google Play job, which waits
for the release to be published, and before the submission to Apple, which waits for the upload.

A release does not repeat the checks: it waits for the ones on `main`. When GitHub has no
machine with a Mac for 15 minutes, it gives up on a job. Run the failed jobs again, those on
`main` first; what already worked is kept.

While Apple still reviews one version, it refuses the next: run the failed job again once
the review is over. Screenshots and the other texts are changed by hand, from
[android/play/listing.md](android/play/listing.md) and
[ios/appstore/listing.md](ios/appstore/listing.md).

Google Play needs the app to exist in the Play Console, with a first bundle uploaded there
by hand: `play-bundle`, on the page of any release run. `PLAY_TRACK`, a variable of the
environment, names another track than `production`, such as `alpha` for the closed test.

The environment holds these secrets:

| Secret | What it is |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | A PKCS12 keystore with one key. Every release must use the same one, or phones refuse the update. |
| `ANDROID_KEYSTORE_PASSWORD` | Its password. |
| `MAC_CERTIFICATE_BASE64` | A "Developer ID Application" certificate with its key, exported as `.p12`. |
| `MAC_CERTIFICATE_PASSWORD` | The password chosen while exporting it. |
| `WINDOWS_UPDATE_KEY` | The Ed25519 key, as PEM, that `packaging/windows/update-key.der` belongs to. Every release must use the same one, or the Windows app refuses the update and everyone has to install by hand. |
| `NOTARY_KEY_BASE64` | An App Store Connect API team key (`.p8`) with the Developer role. |
| `NOTARY_KEY_ID`, `NOTARY_ISSUER_ID` | Its two identifiers, shown next to it in App Store Connect. |
| `PLAY_SERVICE_ACCOUNT_JSON` | The JSON key of a Google Cloud service account, invited in the Play Console with the right to release this app. Its project needs the Google Play Android Developer API turned on. |
| `IOS_CERTIFICATE_BASE64` | An "Apple Distribution" certificate with its key, exported as `.p12`. It lasts a year. |
| `IOS_CERTIFICATE_PASSWORD` | The password chosen while exporting it. |
| `APP_STORE_KEY` | An App Store Connect API team key with the App Manager role. |
| `APP_STORE_KEY_ID`, `APP_STORE_ISSUER_ID` | Its two identifiers. |

The secrets named `_BASE64` are files stored as one line of text: `base64 -i file | pbcopy`.
The Google key, `APP_STORE_KEY` and `WINDOWS_UPDATE_KEY` are stored as they are.
