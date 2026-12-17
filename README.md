<p align="center"><img src="docs/images/logo.svg" alt="YouZ logo" width="140"></p>
<h1 align="center">YouZ</h1>
<p align="center">An unofficial YouTube client for Android with uBlock Origin built in.</p>
<p align="center"><a href="https://github.com/AnasRiz911/YouZ/releases/latest"><b>Download the latest APK</b></a></p>

## Screenshots
| Home | YouZ menu | Offline player |
|---|---|---|
| <img src="docs/images/home.png" alt="Home screen with the pill dock" width="260"> | <img src="docs/images/youz.png" alt="YouZ menu" width="260"> | <img src="docs/images/offline.png" alt="Offline player" width="260"> |

*Version 1.8.0 on an Android emulator, signed out.*

## Features
- uBlock Origin ad and tracker blocking
- Toggles to hide Shorts, comments, related videos, home feed, end cards, or your own CSS selectors
- Account sign-in, switching and sign-out
- Material Expressive style, animated splash and floating pill dock
- Extension manager, including developer ZIP loading
- Share the app with a contact from the menu
- Editable dock, colour themes, start page and text size
- Sleep timer for offline audio
- Background playback
- Offline library: a Downloaded section lists audio and video saved in your Downloads folder and plays them with no internet; plus music already on your phone
- Expressive full-screen player and a pop-up mini player on every screen, with a playback notification
- Update prompt when a new release is published

YouZ itself does not download media from YouTube. The extension manager has an optional install button for [YouTube Downloader by avi12](https://github.com/avi12/youtube-downloader) (Apache-2.0, not bundled). On a test phone, Firefox for Android's engine (GeckoView) refused it with install error -11, so it may not install on your phone. [Arroxy](https://github.com/Arroxy/Arroxy) is a desktop app (Windows, macOS, Linux), so it cannot be added to YouZ.

## Credits
The player and mini player layouts are adapted from [The Music App](https://github.com/Ivorisnoob/TheMusicApp) by Ivorisnoob, licensed CC BY-NC 4.0 (changes made: rewritten for YouZ's offline player). YouZ must stay non-commercial.

## Install
1. Download the APK from the [latest release](https://github.com/AnasRiz911/YouZ/releases/latest).
2. Open it and allow installation from your browser when Android asks.

Needs Android 8 or newer on a 64-bit (arm64) device.

## Splash screen
<img src="docs/images/splash.svg" alt="Illustration of the YouZ splash screen" width="200">

*Illustration, not a device screenshot.*

## Releasing a new version
Versions are `major.minor.patch`, set in [`version.properties`](version.properties). The Android version code is `major × 10000 + minor × 100 + patch`.

1. Raise the version and add an entry to the [changelog](CHANGELOG.md).
2. Push to `main`. GitHub Actions builds, signs and publishes the release, with a patch from the previous version.

The GeckoView and uBlock Origin versions are pinned to keep patches small. Upgrade them on purpose.

## Project layout
| Path | Contents |
|---|---|---|
| `app/src/main/java` | App code |
| `app/src/main/assets/youz` | Hide toggles and background-play script |
| `app/src/main/res` | Logo, splash and theme |
| `.github/workflows` | Release build |

## Developer
**Anas Rizwan** · [anasrizz@proton.me](mailto:anasrizz@proton.me) · [@AnasRiz911](https://github.com/AnasRiz911)

## Legal
See [LEGAL.md](LEGAL.md). YouZ is not affiliated with YouTube or Google.
