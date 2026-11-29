# Contributing

Thanks for helping with PsyFinity. Bug reports, ideas and pull requests are welcome.

## Issues

- Use the issue forms: bug report, playback bug or feature request.
- One problem per issue. Say which device, Android version, PsyFinity version (Settings → About) and Jellyfin server version you use.
- Leave server addresses, user names and tokens out of logs and screenshots.

## Pull requests

- Open the pull request against `main`. Keep it to one topic.
- Add a line under `## [Unreleased]` in [CHANGELOG.md](CHANGELOG.md), written for users (Added, Changed or Fixed). The CI checks it.
- Run the unit tests before pushing:

  ```shell
  ./gradlew testDebugUnitTest
  ```

- Code style follows the existing code: Kotlin with tabs, Compose for new screens (`app/src/main/java/org/jellyfin/androidtv/psy/`),
  English for code, comments and commit messages. Texts on screen come in German and English (`tr("…", "…")`).
- Test on a real TV or Google TV device with a remote when you change focus or keys.

## Design

The look is shared by all Psy apps: Catppuccin Mocha, mauve as the only accent, Inter for text, Space Grotesk for headings,
JetBrains Mono for flags and numbers, Lucide icons. Lists stay vertical; the remote must never lose the focus.

## Releases

Releases are built by the "main → release" workflow and published by the maintainer. Small fixes wait for the next release.
