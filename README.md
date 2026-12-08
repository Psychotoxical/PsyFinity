<p align="center">
<img alt="PsyFinity" src="docs/psyfinity-wordmark.svg" width="420"/>
</p>

<p align="center"><em>Unleash Your Movies</em></p>

<p align="center">
A Jellyfin client for Google TV and Android TV with the calm list layout of Kodi's Estuary skin.
<br/>
<a href="https://github.com/Psychotoxical/PsyFinity/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Psychotoxical/PsyFinity"/></a>
<a href="LICENSE"><img alt="GPL 2.0 License" src="https://img.shields.io/github/license/Psychotoxical/PsyFinity.svg"/></a>
</p>

<p align="center">
<img alt="PsyFinity on a TV: home screen, movie list, poster wall, info page, player, music and sign-in" src="docs/psyfinity-tour.webp" width="960"/>
</p>

## Why

I have loved Kodi and its Estuary skin for years. To me it is still the best interface a media player has ever had: lists you can
read from the couch, the poster and the plot right next to them, the flags that tell you at a glance what you are about to play,
and a remote that always does what you expect. No endless rows of tiles that scroll sideways, no guessing where the focus went.

Jellyfin has the better backend. The server keeps the library, the metadata, the watched states and the transcoding in one place,
and every device in the house sees the same thing. What I missed was the feeling of Kodi on top of it.

So PsyFinity combines the two: Jellyfin underneath, the look and feel of Estuary on top, dressed in the colours I use for all my
Psy apps (Catppuccin Mocha with a mauve focus). It started as a project for my own living room, a projector and a TV, and grew into
an app I want to share.

PsyFinity began as a fork of [Jellyfin for Android TV](https://github.com/jellyfin/jellyfin-androidtv). It keeps the proven
player and server support of the official app and replaces the browsing screens with its own. From version 1.0 on it is developed
independently.

## Features

- **Home screen:** main menu on the left (movies, shows, music, other libraries), "Continue watching" and "Recently added" as
  lists on the right. While music plays, previous, pause, stop and next sit right below the menu.
- **Library lists:** title, tagline and plot on the left, the list in the middle, poster on the right, media flags below
  (resolution, HDR, codecs, audio). Eight views like Estuary: List, WideList, InfoWall, Wall, Poster, Shift, FanArt and Banner,
  remembered per library.
- **Side menu:** sort, filter, change the view or the area, search, and the music controls.
- **Info page:** cast with photos, a plot that scrolls by itself, details, resume, trailer, media details, extras, same director,
  collection and versions.
- **Actor pages:** everything in your library with that person.
- **Folder libraries** such as concerts without metadata, as one flat list or folder by folder.
- **Music:** artists, albums, songs, genres and playlists; a "Now playing" page with lyrics or the artist picture and the queue.
- **Player:** a bar like Estuary with audio, subtitles, chapters, speed, quality and aspect ratio. The audio dialog shows how the
  sound leaves the device: passed through to the receiver (Dolby TrueHD, DTS-HD, Atmos) or decoded in the app.
- **Context menu** on every item: long press OK or the menu key.
- **Wishes** over [Seerr](https://github.com/seerr-team/seerr) (formerly Jellyseerr): search, wish movies and series, follow your wishes; admins can approve. Off until switched on in the settings; sign-in with your Jellyfin account, no password.
- **Sign-in** with Quick Connect or password, several users and servers.
- German and English, following the device language or chosen in Settings. [Adding a language](docs/translations.md)

## Installation

You need an Android TV or Google TV device with Android 7.0 or newer and a [Jellyfin](https://jellyfin.org) server.

### With the Downloader app

1. On the TV, install **Downloader** by AFTVnews from the Play Store.
2. Allow Downloader to install apps: *Settings → Apps → Security & restrictions → Unknown sources → Downloader*
   (the exact path differs a little between devices).
3. Open Downloader and enter the code **3321187** (or [aftv.news/3321187](https://aftv.news/3321187), or the address
   `https://github.com/Psychotoxical/PsyFinity/releases/latest/download/PsyFinity.apk`).
4. Install when asked, then open PsyFinity and add your server.

The code always loads the newest release. To update, run it again; your servers and settings stay.

### Manually

Download `PsyFinity.apk` from the [latest release](https://github.com/Psychotoxical/PsyFinity/releases/latest) and install it
with `adb install PsyFinity.apk`.

The app is signed. Updates install over an older version as long as both come from this repository.

## Building

PsyFinity uses Gradle and needs JDK 21 and the Android SDK (Android Studio includes both).

```shell
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug`. Debug builds use the app id `app.psyfinity.debug` and install next to a release.
See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

PsyFinity is licensed under the [GPL 2.0](LICENSE), like the Jellyfin app it is based on. Jellyfin is a trademark of the Jellyfin
project; PsyFinity is not affiliated with it.

Copyright (C) 2026 Psychotoxical for the PsyFinity changes; the Jellyfin for Android TV code stays Copyright (C) the
Jellyfin contributors. See [NOTICE](NOTICE.md), which forks keep along with the license.

The media flag wordmarks (`tools/flags/`, `psy_flag_*` drawables) are licensed under
[CC BY 4.0](tools/flags/LICENSE.md): free to use with credit. The studio logos are
[Studio Icons - White](https://github.com/XBMC-Addons/resource.images.studios.white) by Team Kodi (CC BY-SA 3.0),
scaled for PsyFinity (`app/src/main/assets/studios`).

Fonts: Inter, Space Grotesk and JetBrains Mono under the SIL Open Font License. Icons: [Lucide](https://lucide.dev) (ISC).
Colours: [Catppuccin](https://catppuccin.com) (MIT). The screenshots show the public
[Jellyfin demo server](https://demo.jellyfin.org) with public domain and Creative Commons titles.
