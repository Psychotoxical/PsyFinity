<p align="center">
<img alt="PsyFinity" src="docs/psyfinity-wordmark.svg" width="420"/>
</p>

<p align="center">
A Jellyfin client for Google TV and Android TV with a list layout in the spirit of Kodi's Estuary skin.
<br/>
<a href="LICENSE"><img alt="GPL 2.0 License" src="https://img.shields.io/github/license/Psychotoxical/PsyFinity.svg"/></a>
</p>

---

PsyFinity is a fork of [Jellyfin for Android TV](https://github.com/jellyfin/jellyfin-androidtv). It keeps the official player and
server support and replaces the browsing screens with calm vertical lists in Catppuccin Mocha with a mauve focus, made for a remote
control.

## Why

I have loved Kodi and its Estuary skin for years; to me it is the best media player interface in the world. Jellyfin has the better
backend: server, metadata, transcoding and apps everywhere. PsyFinity combines the two: Jellyfin underneath, the look and feel of Kodi
on top.

## Features

- **Home screen:** main menu on the left (movies, shows, music, other libraries), "Continue watching" and "Recently added" as lists on the right.
- **Library lists:** title, tagline and plot on the left, the list in the middle, poster or still on the right, media flags below
  (resolution, HDR, codecs, audio). A side menu sorts and filters.
- **Info page:** cast with photos, plot that scrolls by itself, details, resume, trailer, media details, extras, same director, collection and versions.
- **Actor pages:** everything in your library with that person.
- **Folder libraries** (e.g. concerts without metadata) as one flat list across all subfolders.
- **Music:** artists, albums, songs, genres and playlists; a now playing page with lyrics or the artist image and the queue.
- **Player:** audio and subtitle choice with language, flags and codec, and how the sound leaves the device (passed through or decoded).
- **Context menu** on every item (long press OK or the menu key).
- **Search** grouped by type.

The PsyFinity screens are in German for now; settings and the player follow the device language.

## Requirements

- Android TV or Google TV with Android 7.0 or newer
- A [Jellyfin](https://jellyfin.org) server

## Building

The app uses Gradle and needs a JDK and the Android SDK (Android Studio includes both). Build a debug APK with:

```shell
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug` and can be installed with `adb install`. Debug builds use the app id
`app.psyfinity.debug` and install next to a release build.

## License

PsyFinity is licensed under the [GPL 2.0](LICENSE), like the Jellyfin app it is based on.
Fonts: Inter, Space Grotesk and JetBrains Mono under the SIL Open Font License. Icons: [Lucide](https://lucide.dev) (ISC).
Colours: [Catppuccin](https://catppuccin.com).
