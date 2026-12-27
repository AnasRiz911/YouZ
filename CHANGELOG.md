# Changelog

## 1.17.1 (2026-12-25)
- New: zoom vertical videos on Shorts, playing or paused. Pinch with two fingers to zoom, drag to move around when zoomed, or tap the zoom button at the bottom left to cycle Fit, Fill and 2.2x. Zoom resets on the next Short.

## 1.17.0 (2026-12-25)
- Fixed the in-app updater layout. The progress bar used to appear underneath the buttons and the release notes were shown as raw text. Now the sheet shows "your version → new version" and the download size, the release notes in their own scrolling box (so the buttons always stay visible), and the buttons at the bottom.
- New squiggly (wavy) update progress. While an update downloads you see a big percentage, the wavy line, how much of the file is done, the download speed, the time left, and what it is doing (small patch, applying the patch, full update, handing over to Android). Close the sheet and open it again and the live numbers are still there.
- Offline gallery, in the style of Wisp's vault: sort your list by Default, Newest, Size, Longest or Name, and tap the new info button on any video or song (or select one and tap Details) for a large preview with the length, resolution, size, date added and where it is stored, plus Play, Rename and Delete.
- Video player, with ideas from the Wisp player: a More options sheet (speed chips, Fit / Zoom / Fill, reset zoom, loop this video, tips) and Lock controls, which ignores every touch until you tap the unlock button, so a pocket or a child cannot skip or pause.

## 1.16.12 (2026-12-22)
- Fix: crash "Service not registered" (MediaControllerImplBase) when leaving or reopening the music player. The player no longer opens its connection to the music service twice, and it releases it safely.
- Video player: zoom in while playing or paused. Pinch with two fingers (up to 4x) and drag to move around, or tap the new zoom button to step through 1.5x, 2x, 3x and back. Zoom resets on the next video. Good for vertical videos on a wide screen.

## 1.16.11 (2026-12-21)
- Downloads: no more automatic restart (it looked like a crash). If the downloader's files are damaged it now repairs them in place and retries, and if it still cannot start it shows what is wrong.
- New: if YouZ ever closes unexpectedly, the next time you open it a sheet shows what happened, with Copy and Share buttons.

## 1.16.10 (2026-12-21)
- Fix: downloads failing with "CANNOT LINK EXECUTABLE ... libandroid-support.so". When the downloader's unpacked files are damaged, YouZ now wipes them, restarts once and unpacks them again automatically.

## 1.16.9 (2026-12-20)
- Shorts: YouTube's thin progress bar is replaced by a squiggly (wavy) Material Expressive seek bar. It waves while the short plays and flattens when paused; tap or drag it to jump anywhere in the video.

## 1.16.8 (2026-12-20)
- Shorts: the floating dock and pop-up player now step aside on Shorts so titles and channel names are no longer hidden behind them. A soft see-through back button appears on the left instead.
- Back from Shorts (the button or the phone's back) now leaves Shorts in one step to the page you came from, instead of stepping through each short or reloading.

## 1.16.7 (2026-12-20)
- Pop-up player swipes: right for the next song, left for the previous song, and a long swipe all the way to the right or left edge stops the music and hides the player (swiping down still does too).

## 1.16.6 (2026-12-20)
- Pop-up player: swipe it left for the next song or right for the previous one, or swipe it down to stop the music and hide the player.

## 1.16.5 (2026-12-20)
- Video player: double-tap to skip no longer brings up the controls over the picture. A soft see-through highlight shows on the tapped side with the seconds skipped, and tapping again quickly keeps adding 10 s.

## 1.16.4 (2026-12-20)
- New player look, matching the Wisp browser: a squiggly (wavy) progress line in the full music player, the pop-up player and the video player. The pop-up player is now a rounded card with artwork and the wavy line.
- Video player: hold to play at 2x, swipe the left side for brightness and the right side for volume, and a Fit/Zoom/Fill picture button.
- YouTube and offline audio no longer play together by accident: if audio is playing and YouTube starts, YouTube pauses and a quick prompt asks: play YouTube, keep audio, or play both with an audio volume slider.

## 1.16.3 (2026-12-20)
- Much faster downloads from Share: the downloader starts in the background when the app opens or Share is tapped, the daily yt-dlp update no longer blocks a check, quality choices appear at once while the title loads, the link is read only once (the download reuses those details), and files download in 4 parallel parts.

## 1.16.2 (2026-12-19)
- New logo and app icon: a bold Z tile with a play badge, also used on the splash screen. Includes a themed (monochrome) icon for Android 13+.

## 1.16.1 (2026-12-18)
- Fixed the dock breaking on low-resolution and narrow screens: sizes now scale with the screen, the selected pill no longer clips and labels shorten instead of overflowing

## 1.16.0 (2026-12-18)
- Links to sites outside YouTube now ask first: open in your browser, preview in a small window with a Back button, or cancel. They can no longer take over the main screen
- The dock and mini player step aside while YouTube's three-dot menu, settings or comments sheet is open, so the options are no longer hidden
- Fixed the watch page hiding the title and description while a video plays (the spacer for the dock changed YouTube's layout)
- New logo: a play button with a Z, on the app icon, splash and README; the page header now shows the YouZ wordmark instead of YZ

## 1.15.1 (2026-12-17)
- Share now offers Share link or Download to YouZ (YouTube's Share button, the dock and the menu). Download opens with the video already checked and the quality choices showing, and saves into the app's Downloaded list

## 1.15.0 (2026-12-17)
- Offline is now organised into YouZ videos, YouZ audio, Local videos, Local audio and Playlists, with counts
- Storage bar at the top: YouZ downloads, other files and free space
- Playlists: create, rename, delete (with a confirmation), add or remove items, play all; download a whole YouTube playlist and it becomes a playlist
- Edit mode in every list: select several items, delete with a prompt, add to a playlist, rename YouZ downloads
- Background play: YouTube audio keeps playing after you swipe YouZ from recents, holds Wi-Fi awake, and restarts if stopped
- New Menu > Keep playing in the background checks battery optimisation, notifications, battery saver, Data Saver, app standby, Pause app activity if unused, Don't keep activities, and phone-maker autostart limits, with a button to fix each
- Android asks you to confirm before deleting files that were not downloaded by YouZ

## 1.14.1 (2026-12-17)
- Download audio as MP3 (best quality) as well as M4A

## 1.14.0 (2026-12-17)
- Offline section redesigned: New download button, clear quality choices, a card per download with progress bar, size, speed, time left and status (merging, converting, saved, failed with reason)
- Finished downloads appear in Downloaded straight away, with video thumbnails, length, size and a delete button
- YouTube now fills the whole screen; the pill dock and mini player float over it with a shadow instead of taking their own strip, and the page keeps room at the bottom
- New video player (Material 3 Expressive): tap to show controls, double-tap to skip 10 s, play/pause, previous/next, seek bar, speed, fullscreen

## 1.13.1 (2026-12-17)
- Fixed: YouTube's Share button did nothing; it now opens Android's share sheet
- Links for other apps (mailto, tel, intent) now open in those apps; downloads open in a matching app

## 1.13.0 (2026-12-17)
- Built-in downloader (yt-dlp): paste a link or use the current page, choose 1080p / 720p / 480p / audio, with progress, a notification and cancel
- Downloads appear in Offline > Downloaded and play with no internet; long-press to delete
- GPLv3 LICENSE added; README and LEGAL updated

## 1.12.0 (2026-12-17)
- Search Mozilla add-ons inside YouZ
- One-tap install for Dark Reader, SponsorBlock and uBlacklist

## 1.11.2 (2026-12-17)
- Add-ons from Mozilla now install an Android-compatible version
- Plain explanations instead of install error codes

## 1.11.1 (2026-12-17)
- Fixed: the Offline screen crashed when opened (list adapter); the screen is now fully Compose
- Docs: README and LEGAL updated for the new player, credits and licences; honest note that the avi12 extension may be refused by Android's engine

## 1.11.0 (2026-12-17)
- Player rebuilt with Jetpack Compose and Material 3 Expressive: full-screen player with drifting colour background, artwork that changes shape with playback, expressive buttons, and a pill mini player with a progress ring
- Offline screen redesigned (Downloaded / On this phone) with the playing song highlighted
- Player layouts adapted from The Music App (CC BY-NC 4.0), credited in README and LEGAL

## 1.10.0 (2026-12-17)
- New expressive player: large artwork tile that changes shape, round and tonal controls, time labels
- Pop-up mini player above the dock on every screen: song, play/pause, next, progress; tap to open the player
- Offline library: Downloaded tab (audio and video in Downloads) and On this phone tab; works with no internet. Videos play as audio
- Asks for media access once to list your files

## 1.9.0 (2026-12-17)
- Extensions: one-tap install of YouTube Downloader by avi12 (Apache-2.0) from its latest release. It is not bundled, and may not work fully on Android
- Legal notes updated

## 1.8.0 (2026-12-17)
- Dock editor: add, remove and reorder items, including History, Share and Reload; hide labels
- Colour themes, start page and page text size
- Sleep timer for offline audio
- Fixed: tapping Later during a download could start a second download over the first

## 1.7.3 (2026-12-17)
- Share YouZ: send the APK to a contact or app from the YouZ menu

## 1.7.2 (2026-12-17)
- Cancelling the install keeps the download, so Update now reopens the installer

## 1.7.1 (2026-12-17)
- Fixed "not an APK" error when updating to 1.7.0

## 1.7.0 (2026-12-17)
- Smaller updates: only the changed parts are downloaded when possible
- About half the full download size
- "Later" button on updates; you are reminded each time the app starts
- Update sheet shows the version, build number, size and changes

## 1.6.3 (2026-12-16)
- Long dialogs scroll, so their buttons stay reachable
- "Home feed" toggle only affects Home
- Shuffle and Repeat labels stay correct; empty offline list has a hint
- Confirm before deleting a developer extension; failed updates show why

## 1.6.2 (2026-12-16)
- Fullscreen video rotates to landscape (vertical videos stay upright)

## 1.6.1 (2026-12-16)
- Spacing between offline player buttons

## 1.6.0 (2026-12-16)
- Colours follow your wallpaper on Android 12 and newer
- Grouped settings rows, icon dock and calmer buttons

## 1.5.3 (2026-12-16)
- Update download shows percentage and size

## 1.5.2 (2026-12-16)
- Fixed uBlock Origin not starting, so ads were not blocked in earlier versions

## 1.5.1 (2026-12-16)
- uBlock Origin now appears in the extension manager, where it can be configured
- "Open App" button hidden; logo spacing fixed

## 1.5.0 (2026-12-16)
Fixes: offline playback, hide toggles not applying, blank screen after the page process is killed, new-window links, slow startup, duplicate screens from the dock, and intents opening arbitrary addresses.

New: loading bar, retry on errors, open YouTube links in YouZ, picture-in-picture, share and reload, shuffle and repeat, remove songs, dark theme by default.

## 1.4.0 (2026-12-16)
- Material Expressive buttons, fields, switches and system bars
- New offline player with cards, seek bar and pill controls
- Rounder corners on YouTube pages

## 1.3.0 (2026-12-16)
- New update sheet, with download and install inside the app
- Extension manager: turn on or off, configure, delete, install from Mozilla or a signed file
- Developer ZIPs: content scripts and styles on YouTube, editable in the app

## 1.2.2 (2026-12-16)
- Top bar logo is visible in both light and dark themes

## 1.2.1 (2026-12-16)
- Removed custom styling that broke YouTube's layout and controls; YouTube's own theme is used instead
- Faster splash, and returning Home no longer reloads the page
- Playback notification shows the title and a working play/pause button
- Offline player controls sized correctly

## 1.2.0 (2026-12-16)
- Floating pill dock: Home, Subs, You, Offline and YouZ
- YouTube's bottom bar hidden in favor of the dock

## 1.1.0 (2026-12-16)
- Material Expressive style for the app and YouTube pages
- YouZ logo in place of the YouTube logo
- Animated splash that opens into the app
- Card, button and menu animations

## 1.0.0 (2026-12-16)
First release.

- YouTube mobile site with uBlock Origin
- YouZ menu: account, hide toggles, update check, developer and legal
- Background playback
- Offline audio player with playback notification
- App logo and splash screen
- Mandatory update prompt
