# AirBridge, Android and Windows

[![Fork build](https://github.com/bodhanreddy/AirBridge/actions/workflows/fork-build.yml/badge.svg)](https://github.com/bodhanreddy/AirBridge/actions/workflows/fork-build.yml)
[![Latest release](https://img.shields.io/github/v/release/bodhanreddy/AirBridge?label=release&color=333)](https://github.com/bodhanreddy/AirBridge/releases/latest)
[![License: AGPL-3.0](https://img.shields.io/badge/license-AGPL--3.0-333)](LICENSE.md)

AirBridge links your Android phone and your Windows PC: copy on one, paste on the other, send files, use one mouse and
keyboard, answer your phone's calls on the PC.

This is a fork of [ShazanZaidii/AirBridge](https://github.com/ShazanZaidii/AirBridge) that keeps only the Android and Windows
apps. The Mac, Linux and iPhone apps were removed from this repository; the [protocol](docs/protocol.md) is unchanged, so these
apps still speak to anything that follows it.

Everything goes over your own Wi-Fi. There's no account, no cloud, and nothing is collected.

## Download

<!-- download-links:start -->
**Latest build: #14**, 2026-12-20, commit [`139d855`](https://github.com/bodhanreddy/AirBridge/commit/139d8554014585a69abb62a87076a47ce14a1ce1), [release page](https://github.com/bodhanreddy/AirBridge/releases/tag/build-14). Older builds are under [Releases](https://github.com/bodhanreddy/AirBridge/releases).

| | | First time you open it |
|---|---|---|
| **Android** | [APK](https://github.com/bodhanreddy/AirBridge/releases/download/build-14/AirBridge-Android.apk) | Allow installs from your browser if it asks. If Play Protect blocks it, see below |
| **Windows** | [Installer](https://github.com/bodhanreddy/AirBridge/releases/download/build-14/AirBridge-Windows-x64.exe) ([ARM](https://github.com/bodhanreddy/AirBridge/releases/download/build-14/AirBridge-Windows-ARM64.exe)) | If Windows warns you: More info › Run anyway |
<!-- download-links:end -->

You need Android 8 or newer, or Windows 10 or newer. Windows warns you because the exe isn't signed with a paid certificate.

**If Play Protect blocks the Android app** and only offers "Got it": Google blocks apps from outside the Play Store
that ask for notification or accessibility access, and AirBridge needs both. Open the Play Store, tap your profile
picture › Play Protect › ⚙️, turn off "Scan apps with Play Protect", install the APK, then turn the scan back on.
If a switch is greyed out later: Settings › Apps › AirBridge › ⋮ › Allow restricted settings.

**Watch the whole Android setup**, from install to pairing, on a fresh phone (a video from the upstream project):

[![Setting up AirBridge on Android](https://shazanzaidi.com/airbridge/setup-video.jpg)](https://youtu.be/Z-OAOSxYvUE)

Then:

1. Open AirBridge on both devices, on the same Wi-Fi.
2. Pick one from the other's list.
3. Scan the QR code, or check that both screens show the same digits.

The app asks for the permissions it needs one by one, and tells you why.

## What it does

- **One clipboard.** Text, pictures and files. Copy here, paste there.
- **Files of any size.** Send them from either device; on Windows you can also drag them off the edge of the screen.
  They go about as fast as [your Wi-Fi can carry them](docs/what-works-where.md).
- **One mouse and keyboard** for your PC and your Android phone. Or the other way round: your phone as the trackpad.
- **Calls and notifications on your PC.** Answer, reply or clear them there.
- **Screens in a window.** See and control your Android phone from the PC, or the PC from your phone.
- **AirWeb**, for people who don't have AirBridge. They scan a QR code and swap files with you in their browser.

There are smaller things too, like screen time from both devices in one place, or pressing Space to peek into a file on
Windows. Not everything works on both systems: [this table](docs/what-works-where.md) shows what works where.

## What this fork adds

- **Android:** a real Stop, in the notification and in Settings. The app stays stopped until you open it.
- **Android:** a Send button on each connected device's card.
- **Windows:** a tray menu with Pause/Resume and Quit.
- **Both:** a per-device "allow files" switch, in both directions.
- **Windows:** an option to pair with a QR code only, which refuses 6-digit confirm pairing.

## Languages

| | |
|---|---|
| **International** | English · Deutsch · Français · Español · Русский |
| **Indian** | हिन्दी · বাংলা · தமிழ் · తెలుగు · मराठी · ગુજરાતી · ಕನ್ನಡ |

Pick yours in AirBridge's settings, on either device. AirWeb goes by the browser of whoever opens it. Some of these
haven't been checked by someone who speaks them yet.

## Before you install it

- **The builds are made by GitHub Actions.** The Android unit tests and the Windows test projects run there, and the Windows exe is
  started on a Windows runner. Nothing runs the APK on a phone, so a new build can still surprise you.
- **The Android app is signed with a key this fork keeps in its build cache.** If that key is ever lost, the release page says
  so, and you have to uninstall AirBridge and pair again. The same goes for an AirBridge you installed from the upstream project:
  uninstall it first.
- **The apps don't update themselves.** They are pointed at this fork, so they never offer the upstream project's releases.
  To update, install the newest build from [Releases](https://github.com/bodhanreddy/AirBridge/releases).
- **Nobody outside has checked the security.** There are known gaps, and remote control on Android needs the accessibility
  permission, which is a powerful one. All the code is here if you want to look first.

## Privacy

Your devices talk straight to each other. After you pair them once, everything between them is encrypted
([how it works](docs/protocol.md)). The only thing the apps ask the internet is whether there's a newer version, and you can
switch that off in Settings.

On Android, remote control switches itself off while Google Pay, PhonePe, Paytm or BHIM is open.

## Questions

**Does it need internet?** No, just the same Wi-Fi. Some public and guest networks stop devices from seeing each other; a
phone hotspot gets around that.

**Do I have to keep it open?** No, it runs in the background, until you Stop it.

**Where do received files go?** Into Downloads, in a folder called AirBridge Transfers.

**How is it different from KDE Connect, LocalSend or Phone Link?** They're good, and if one of them already does what you
need, stay with it. LocalSend sends files and text. KDE Connect does a lot more and is at its best on Linux. Phone Link is
Windows only. AirBridge is for when you want all of it between an Android phone and a Windows PC, plus one mouse across your screens.

## Want to help?

[Here's how to build it](docs/building.md), [how this fork's builds and releases work](docs/fork-builds.md), and
[the protocol](docs/protocol.md) if you'd like to write an app for something else.

## Credit and license

AirBridge is by Shazan Hussain Zaidi: [the upstream project](https://github.com/ShazanZaidii/AirBridge) and its
[website](https://shazanzaidi.com/airbridge/). This fork keeps the [GNU AGPL v3](LICENSE.md), so it stays free and open source.
