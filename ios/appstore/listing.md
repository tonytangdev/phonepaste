# App Store listing

What App Store Connect asks for, ready to paste. Apple refuses metadata that names
another platform, so unlike the Google Play texts, these never mention Android.

## App information

- Name: PhonePaste: Share Clipboard
- Subtitle (30 characters at most): Links and text to your Mac
- Category: Utilities. Second category: Productivity.
- Privacy policy: https://tonytang.dev/privacy/
- Content rights: no third-party content.
- Age rating: answer *None* or *No* to every question. That gives 4+.

## Version page

Promotional text (170 characters at most; it can change without a review):

> Share a link and it opens on your Mac. Share text and it is on the Mac's clipboard.
> No account, no server: your devices talk to each other directly.

Description:

> Share a link from your iPhone or iPad and it opens in your Mac's browser. Share text and
> it is on the Mac's clipboard, ready to paste.
>
> PhonePaste needs its free companion app on your Mac: tonytang.dev/phonepaste
>
> FROM THE IPHONE OR IPAD
> • Share a link or text from any app and pick PhonePaste
> • Tap Paste in the app to send the clipboard
> • Pair several Macs, and pick one each time you share
>
> FROM THE MAC
> • One shortcut sends the Mac's clipboard to your iPhone or iPad
> • Open PhonePaste there: text lands on the clipboard, a link waits for a tap
> • Add the From computer control to Control Center, the Lock Screen or the Action button
>
> PRIVATE
> • No account and no server: devices talk to each other directly
> • Pair once, by comparing a six-digit code on both screens
> • Everything between paired devices is encrypted
> • No analytics, no ads
>
> Works on your Wi-Fi. With Tailscale on both devices, it works from anywhere.
>
> PhonePaste is free and open source.

What's New (0.11.1). Write it again for each version:

> A tidier main screen:
> • Send a test and Change computer now sit together in one panel
> • Other small links are now buttons, easier to see and to tap
> • When you send the clipboard, the paper leaves from the Paste button

Keywords (100 characters at most, commas without spaces):

> clipboard,copy,paste,send,link,url,text,mac,macbook,share,transfer,wifi,desktop,computer

- Support URL: https://tonytang.dev/phonepaste/
- Marketing URL: https://tonytang.dev/phonepaste/
- Copyright: 2026 Tony Tang
- Version: the version of the build you add, `MARKETING_VERSION` in
  `ios/Config/PhonePaste.xcconfig`. App Store Connect refuses a build whose version
  differs from this field.

Screenshots: the `iphone-*.png` and `ipad-*.png` beside this file, in the order of their
numbers. Apple asks for a set for the iPhone with Dynamic Island, medium screen
(1206 × 2622) and, because the app runs on iPad, one for the 13-inch iPad (2048 × 2732).
They have no alpha channel, which App Store Connect refuses. They come
from the simulators, with the paired computer written into the app's settings: use a
computer named `macbook-pro`, made-up text, and a status bar in English at 9:41. Put the
made-up text on the simulator's clipboard first: iOS dims Paste while it is empty.

## App Review

- **Sign-in required**: off. There is no account.
- **Contact**: the owner's own details, typed in App Store Connect, never written here.

Notes:

> PhonePaste has no account. It sends links and text from this device to the person's
> own Mac, so testing it needs a Mac on the same Wi-Fi:
>
> 1. On the Mac, download PhonePaste from https://tonytang.dev/phonepaste/ and open it.
>    A window shows that it is looking for a device.
> 2. Open PhonePaste on the iPhone or iPad and allow it to find devices on the local
>    network. Tap the Mac's name, check that both screens show the same code, and confirm
>    on both.
> 3. Share a web page from Safari and pick PhonePaste: it opens on the Mac. Share some
>    text, or tap Paste in the app: it lands on the Mac's clipboard.
>
> The local network permission is used only to find the person's own Mac and talk to it.
> Nothing is sent to us or to any server.

Add the link to the screen recording of these steps under the notes, in App Store
Connect only, in case the reviewer has no Mac at hand.

## App privacy

**Data not collected.** What is sent goes from one of the person's devices to the other,
encrypted, and never reaches us. Feedback is an email the person writes and sends from
their own mail app; the app does not send it.

## Distribution in mainland China

App Store Connect asks for a security assessment and an AI-generated content (AIGC)
declaration before distributing there. PhonePaste generates no content, but the simplest
way to avoid both is to leave China mainland out under *Pricing and availability*.
