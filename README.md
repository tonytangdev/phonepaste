# PhonePaste

Send a link or a piece of text from one of your devices to your computers, over
your Wi-Fi or from anywhere. A web link opens in the default browser; anything
else lands on the clipboard. Nothing asks for confirmation.

There is no server and no account. Pair each device once, by comparing a
six-digit code on both screens. Only paired devices are listened to, and
everything between them is encrypted. Add [Tailscale](https://tailscale.com) to
both to send from anywhere; without it, PhonePaste works on your Wi-Fi.

| From | To | How | What happens |
|---|---|---|---|
| Android | Computer | Share sheet, or a Quick Settings tile for the clipboard | A link opens in the browser; text lands on the clipboard |
| iPhone, iPad | Computer | Share sheet, or the app's Paste button for the clipboard | The same |
| Computer | Android | Ctrl+Option+Cmd+V, or the menu, sends the clipboard | Text lands on the clipboard; a link arrives as a notification |
| Computer | iPhone, iPad | The same, then open PhonePaste there | Text lands on the clipboard; a link waits for a tap |

Status: early. The desktop agent works on macOS and is written to be portable,
but has not been run on Windows or Linux yet, and only pairs on a Mac so far.
iOS does not let an app keep listening in the background, so what a computer sends to
an iPhone waits on the computer until PhonePaste is opened there.

## Run

Download `PhonePaste.dmg` from the
[latest release](https://github.com/tonytangdev/phonepaste/releases/latest), drag
PhonePaste to Applications and open it. It runs on macOS 11 or later, on Apple
silicon and Intel. To build it instead:

    make mac-app
    mv target/PhonePaste.app /Applications/
    open /Applications/PhonePaste.app

With no device paired yet, a window shows how to set your phone up: scan the code in it
to get PhonePaste there. The icon in the menu bar says what it is doing and sends the
clipboard to any phone you click. **Manage devices** there picks the one phone that
**Ctrl+Option+Cmd+V** (⌃⌥⌘V) sends to and removes devices; **Settings** has **Launch at
login** and the rest. macOS asks once whether it may find devices on the
local network; without that, phones cannot find it.

### Update

PhonePaste checks for a newer version once a day and tells you about each one once. Its
icon in the menu bar has a dot for as long as one is waiting, and fades while it checks or
updates. Click
that notification, or choose **Update to PhonePaste …** in the menu: it downloads the new
version, checks that it is signed by the same developer, restarts and says so. Your
devices stay paired. If macOS does not let it replace itself, the download page opens instead.

**Check for updates** in the menu looks right away. The check asks GitHub for the number
of the latest release and sends nothing about you or your devices, though GitHub sees your IP
address, as any website does. Turn off **Check for updates every day** under **Settings** to stop it.

Versions up to 0.9.0 cannot do this yet: download the next one by hand and drag it over the
old one. An app you built yourself does not update itself.

## Pair

1. On the computer, choose **Add a device…** in PhonePaste's menu. Its window opens by
   itself when nothing is paired yet, and looks for ten minutes or until you close it.
2. Open PhonePaste on the phone, on the same Wi-Fi, and tap the computer. Until it
   finds one, it shows where to get PhonePaste for the computer.
3. Compare the codes, and tap **Same code** on both screens if they are.

The codes differ when somebody sits between the two, so look before confirming. A
phone can be paired with several computers, and a computer with several phones.

Some networks, such as guest Wi-Fi, hide devices from each other, so the computer
never shows up on the phone. With Tailscale on both, type the computer's Tailscale
name or address on the phone instead; the window shows the address under **It's not
showing up**. The code is compared all the same.

How it works is written down in [protocol/pairing.md](protocol/pairing.md).

## Send to one of several phones

**Ctrl+Option+Cmd+V** always sends to the phone picked under **Manage devices** in the menu. Each phone
also has a number, shown next to its name there: **Ctrl+Option+Cmd+1** sends
to the first, whichever one is picked. A phone keeps its number when another is removed;
the next one you pair gets the lowest that is free.

To send without keys, click the phone's name in the menu. The phone picked for
Ctrl+Option+Cmd+V stays the same.

An iPhone or iPad says **(only sends so far)** there until a PhonePaste that can receive
has been open on it. Its keys then tell you so instead of sending.

## Send to one of several computers

Tap **Add a computer** in PhonePaste on the phone to pair it with another one. After that:

- The app sends to the computer it names at the top. Tap another one under it to change
  that; it stays that way until you change it again.
- When you **share** something and pick PhonePaste, it asks which computer, the usual one
  first. So does the Quick Settings tile on Android.
- On Android, the share sheet also shows each computer by its name, which skips the
  question. Holding PhonePaste's icon shows them too, and opens the app on the one you tap.

Every paired computer can send to the phone, whichever one is at the top.

**Remove** in the app forgets the computer at the top. The computer still lists the phone:
remove it there under **Manage devices**.

## Send from anywhere

Install Tailscale on both devices and sign in to the same tailnet. There is nothing
to set up in PhonePaste: paired devices tell each other their Tailscale address
whenever one sends to the other, so after adding Tailscale, send once on the Wi-Fi.

A send tries the Wi-Fi first and Tailscale only when the other device is not there,
which on somebody else's Wi-Fi takes a few seconds. Turning off **Use the local
network** under **Settings** in the menu leaves Tailscale as the only way.

## Send from a script

A script cannot pair. Name its device when starting the agent, by tailnet name or
address, and it may send over Tailscale in plain HTTP, which Tailscale encrypts:

    /Applications/PhonePaste.app/Contents/MacOS/phonepaste --allow my-server

    POST http://<this-computer>:7777/send
    body: the link or text, as plain text

The agent listens for scripts on this computer's Tailscale address only (port
7777, change with `--port`). Paired devices use the same request over TLS, on
port 7778.

| Reply | Meaning |
|---|---|
| `200 opened` | The body was a single `http`/`https` link and was opened. |
| `200 offered` | The same, from a phone: the link is waiting in a notification. |
| `200 copied` | Anything else; it is on the clipboard. |
| `400` | The body was empty. |
| `403` | The sending device is not paired or allowed, or the request came from a web page. |
| `404` | Not a `POST` to `/send` (a computer answers `405` to another method). |
| `413` | The body was larger than 1 MiB. |
| `500` | The device could not open, offer or copy it. |

Copied text is never shown in the notification, and clipboard managers are
asked not to keep it, since it is often a password or a code. An opened link is
announced by its site only.

On a Mac, what arrives also makes a short sound. macOS asks once, at the first
notification, whether PhonePaste may show them; change it later in System
Settings → Notifications.

## Send feedback

Choose **Send feedback…** in the menu on the computer, or tap **Feedback** in the app on
the phone. Both start an email to phonepaste@tonytang.dev, with a subject that says which
app it is about. Nothing else is filled in, and nothing is sent until you send it.

## Known limits

- Without Tailscale, the devices have to be on the same network, and it has to let
  them see each other.
- While the local network is used, the computer announces a random identifier on
  every network it joins. It never changes, so somebody who sees it twice can tell
  that it is the same computer. **Use the local network** under **Settings** in the menu turns it off.
- Tailscale addresses are recognised by their range (100.64.0.0/10), which some
  carrier networks also use.
- IPv4 only.

### From Android

Download `phonepaste.apk` from the
[latest release](https://github.com/tonytangdev/phonepaste/releases/latest) on the
phone and open it; Android asks once to allow installs from the browser. Open
PhonePaste and pair it. After that:

- **Share** a link or text from any app and pick PhonePaste.
- **Clipboard**: tap **Send the clipboard** in PhonePaste, or add the "Clipboard to
  computer" tile to Quick Settings to do it from anywhere.

A card says what the computer did with it. In the app and on that card, what you
send is drawn as a sheet of paper: it goes into the computer when it arrives, stays
on the phone when it does not, and stops between the two when the connection broke
and nobody can tell.

The app also listens for the computer (port 7778), which is why it keeps a
permanent "Listening for your computer" notification. It accepts sends only
from the computers it is paired with.

If you only send from the phone, turn off **Listen for your computer** in the app: the
notification goes away and nothing can arrive. The phone tells its computers, whose menu
then says **(not listening)** and whose keys tell you so instead of sending. If a
computer was out of reach at that moment, it hears it the next time you open the app or
send something.

A newer release installs over the older one and stays paired. Up to 0.2.0 the app
was called Pasteport, and to Android that is another app: install PhonePaste, pair it,
then uninstall Pasteport. A build you made yourself is signed with another key, so
uninstall the other one first and pair again.

To build it instead, run `cd android && ./gradlew :app:assembleDebug`; the app is
`android/app/build/outputs/apk/debug/app-debug.apk`.

### From iPhone or iPad

Install it from the [App Store](https://apps.apple.com/app/id6849346163); it needs iOS
or iPadOS 18 or later. Open it, allow it to find devices on the local network, and pair.
After that:

- **Share** a link or text from any app and pick PhonePaste.
- **Clipboard**: open PhonePaste and tap Paste.
- **From the computer**: press Ctrl+Option+Cmd+V there, then open PhonePaste. Text is
  on the clipboard at once; a link shows its site and a button that opens it. While
  PhonePaste is open, both arrive within a second or two.

To get there in one tap, add the **From computer** control to Control Center, to the Lock
Screen or to the Action button. The same action is in Shortcuts.

The computer keeps only the last thing you sent, in memory, for five minutes, and hands
it to that device once. PhonePaste shows which keys send to this device; the computer
gives it some the first time the app is open after pairing.

To build it instead, you need a Mac with Xcode and an Apple developer account:

1. Write your team's ID in `ios/Config/Local.xcconfig`, which git ignores:
   `DEVELOPMENT_TEAM = ABCDE12345`
2. Open `ios/PhonePaste.xcodeproj` and change the three bundle identifiers and the app
   group to ones your team owns, unless it is the team that publishes PhonePaste.
3. Run it on the device.

## Develop

    make check    # everything CI runs: repository rules, formatting, lints, dependency policy, tests, the Android and iOS builds
    make fix      # apply formatting
    make hooks    # run the checks before every commit (once per clone)

`make check` needs [cargo-deny](https://github.com/EmbarkStudios/cargo-deny)
(`cargo install --locked cargo-deny`), JDK 17 and the Android SDK, and on a Mac
Xcode 26 or later for the iOS app; elsewhere that part is skipped. Lints are
strict and warnings are errors everywhere; [AGENTS.md](AGENTS.md) has the
rules for contributors, human or not.

### Release

Push a version tag from `main`:

    git tag v0.1.0 && git push origin v0.1.0

The tag becomes the version of every app, and has to be three numbers: Mac
apps look for `v1.2.3` and for `PhonePaste.dmg` in the latest release to update themselves. Once CI has passed
on `main` for that commit and the `release` environment is approved, the Mac app and the APK appear under Releases, signed.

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
| `NOTARY_KEY_BASE64` | An App Store Connect API team key (`.p8`) with the Developer role. |
| `NOTARY_KEY_ID`, `NOTARY_ISSUER_ID` | Its two identifiers, shown next to it in App Store Connect. |
| `PLAY_SERVICE_ACCOUNT_JSON` | The JSON key of a Google Cloud service account, invited in the Play Console with the right to release this app. Its project needs the Google Play Android Developer API turned on. |
| `IOS_CERTIFICATE_BASE64` | An "Apple Distribution" certificate with its key, exported as `.p12`. It lasts a year. |
| `IOS_CERTIFICATE_PASSWORD` | The password chosen while exporting it. |
| `APP_STORE_KEY` | An App Store Connect API team key with the App Manager role. |
| `APP_STORE_KEY_ID`, `APP_STORE_ISSUER_ID` | Its two identifiers. |

The secrets named `_BASE64` are files stored as one line of text: `base64 -i file | pbcopy`.
The Google key and `APP_STORE_KEY` are stored as they are.

## License

MIT. See [LICENSE](LICENSE). The Mac app contains
[option-ext](https://crates.io/crates/option-ext), unchanged, under the MPL 2.0.
