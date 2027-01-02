# Changelog

Every version has its own section. The section of a version becomes the text of its release draft. Changes that are not released yet collect under `## [Unreleased]`.

## [Unreleased]

### Added

- Settings, Playback: choose the audio language, the subtitle language and when subtitles show. The choice is kept in the Jellyfin account and applies on every device you use with it.
- Player: a new button shows the actors of the running scene. It appears for films and episodes that the [X-Ray plugin](https://github.com/jobinlawrance/jellyfin-xray) on the server has analysed; without the plugin nothing changes.

### Changed

- Player: an audio track or subtitles picked by hand stay for that film, or for the whole series. The next film starts with the languages from the settings again.

### Fixed

- Player: films whose subtitle tracks are not numbered in order could crash the app when they started.
- Player: a lost connection while jumping, changing the episode or loading intro markers no longer closes the app.
- Player: a film sent from another device while one is already playing now starts instead of closing the player.
- Playback started from another device: a list begins with the chosen title and its resume point. Titles that are gone show a message.
- Music keeps playing when its lyrics cannot be loaded.
- Adding a server works even if the look of its login screen cannot be loaded.
- Switching users: the login, settings, collections and Seerr session of the previous user are no longer used for the next one.
- Signing out or removing the account in use returns to the login screen right away.
- Login: leaving the page or changing to the password cancels the Quick Connect code and a running sign-in.
- Login: a wrong password and a server that does not answer now show different messages.
- An account or server removed while the server answers no longer comes back.
- Settings kept on the server are no longer replaced by defaults after a failed load. A change that cannot be saved is undone with a message.
- Wishes: "Disconnect" switches wishes off instead of signing in again a little later.
- Player: a paused film stays paused when jumping to another position and when the audio output changes.
- Player: changing the episode quickly no longer starts the wrong one. Jumps and the position no longer carry over to the next episode.
- Player: the next episode starts by itself when only the "Still watching?" question is switched on.
- Player: the app no longer changes to a commentary or audio description by itself, and keeps the audio track you picked when the film is loaded again.
- Player: subtitles the server marks as default or forced show up again, also after a film without subtitles.
- Player: "Skip" is no longer offered after jumping back to before the segment.
- "Still watching?" no longer appears right after an episode in which the remote was used.
- Resuming a film no longer reports the position 0 to the server first.
- Pause and continue from another device no longer toggle a video that is already paused or playing.
- Music: "Previous" goes back to the title heard before, also after choosing one in the queue.
- Music: long playlists, albums and artists are queued completely (up to 2000 titles), also when started before the list has loaded to its end.
- Music: a song that is in a playlist several times is shown and played every time.
- Music: shuffle plays every title once, follows the preview and no longer ends early after repeating a title or changing the album.
- Music: "Add to queue" leaves paused music paused. After the end of a queue it starts with the added title instead of the old album.
- Music: a title skipped while it loads no longer starts.
- Music: a title that cannot be played is skipped with a message. When the server does not answer, the queue waits, and Play tries again.
- Music: loading in between is no longer reported as a pause, and the server gets the position regularly and after jumps.
- Music: playback errors and the repetition of a single title are reported to the server as what they are.
- Media controls of the device: previous and next follow shuffle and history, and "Repeat one" works. "Repeat all" no longer repeats a single title.
- Media controls of the device show the artist of the title instead of "Various Artists".
- Media keys work while the screensaver is showing.
- The log of the device no longer contains addresses, keys, user names, search terms or titles.
- Other apps on the device can no longer search the library or load images from any address through PsyFinity. The search of the TV still works.
- PsyFinity no longer asks for the microphone, which it did not use.
- Wishes: lists with more than 100 wishes are complete, and a wish whose details cannot be loaded stays in the list.
- Wishes: picking 4K shows which seasons are there or wished in 4K. The wish can only be sent once the quality choices have loaded.
- Wishes: changing the area clears the old list at once, so its titles can no longer be pressed by mistake.
- Wishes: "Wish again" looks in Jellyfin once more before it deletes anything in Seerr, and says that the wishes of others are deleted too.
- A failed search for updates says so instead of calling the installed version the newest one. A failed update leaves no files behind.
- Back works on the first try after a page was opened from the TV home screen.
- Info page: every button can be reached, long lists of extras can be scrolled, and trailers, extras and playback say when nothing could be loaded. Without a local trailer the one from YouTube plays.
- Trailers: the play and pause keys no longer do the opposite.
- "Commentary", "Audio description", "Stop" and "Play" follow the language of the app.
- Titles taken out of "Watch next" on the TV home screen stay out until they are watched again.
- Player: the reason a server gives for refusing a title is shown, the chapter list opens at the first chapter too, and a chapter name no longer clears the label of a button.
- Playing in another app works for titles whose file has its own ID.
- The server is told which file of a song is playing.
- The screensaver no longer asks the server all the time when a library has no pictures, and stops asking in the background.
- Signing out or removing an account that could not be saved is reported, and the account stays in the list. The automatic sign-in only offers accounts that are signed in and ends with its account.
- Sign-in: refreshed server details are shown right away, and a new search no longer lists servers that are gone.
- Crash reports are no longer sent with the login of an account that has signed out.
- The position of the music keeps up while paused and while loading, and the screensaver timer survives closing a page.
- Removed settings pages no menu led to and other unused code.
- Music: an album or list started in the middle is queued as a whole. Playback begins with the chosen title, "Previous" goes back to the ones before it and shuffle includes them.
- "Always ask for credentials" can only be turned off by an administrator account, with its password.
- Player: changing the audio track or the subtitles while paused no longer starts the film. The new track plays from the same position when it goes on.
- Home screen: with many libraries the menu on the left scrolls with the selection. Entries at the bottom, "Wishes" and the music controls are no longer cut off.

## [1.0.8] - 2027-01-01

### Added

- Player: Up and Down jump to the next or previous chapter while the bar is hidden. The chapters are marked on the seek bar.

### Changed

- Player: a short press on Left or Right jumps right away, without OK; several presses add up.
- Player: holding Left or Right searches slowly at first and faster the longer it is held. Releasing jumps there, Back cancels.

### Fixed

- Player: a jump made while the previous one was still loading was lost.

## [1.0.7] - 2026-12-28

### Added

- Movies and series: Right opens the letters A–Z at the edge of the list, up and down jump to the first title of a letter.
- Library lists: holding a direction key scrolls faster the longer it is held.

### Fixed

- DTS-HD on devices with little audio memory (Fire TV Cube): playback no longer stops with an error.
- Plain DTS goes to the receiver unchanged on devices that only announce DTS-HD, instead of being decoded.
- A film in the language of the last one no longer starts with a track the output cannot take when another one goes through.

### Changed

- The motto "Unleash Your Movies" under the heading in Settings › About and under the logo in the README.

## [1.0.6] - 2026-12-02

### Changed

- New app icon and TV banner.
- New wordmark on the home screen and in the README, in the accent gradient.

## [1.0.5] - 2026-12-01

### Added

- NOTICE: where PsyFinity comes from and who holds the copyright of which part.
- Wishes: a wished series takes more seasons. In own wishes the line asks between wishing more seasons and taking the wish back; in the search it opens the seasons right away.

### Fixed

- Wishes: a title deleted from Jellyfin no longer shows as available while Seerr still lists it. It shows as "Gone"; admins can wish it again right away, others after Seerr's daily check.
- Wishes: seasons asked for in a running wish can no longer be picked again.

## [1.0.4] - 2026-11-30

### Added

- Wishes: pick the quality when wishing, with the quality profiles of Radarr or Sonarr in Seerr and "4K" where Seerr has a 4K server; the rights in Seerr decide who may pick. Without Radarr or Sonarr in Seerr the dialog stays as before. 4K wishes carry a "4K" mark in the lists.
- Wishes: a green dot behind "Wishes" in the menu shows new open wishes (for approvers) and own wishes that arrived; the tab and the line with the news carry the dot too. Checked every five minutes.
- Wishes: an own wish can be taken back while it waits; admins can also take back approved ones.

### Changed

- Wishes: an own wish that arrived opens its info page, also when Seerr does not know its Jellyfin id.
- Wishes: moving along the tabs shows each area right away, and Up lands on the tab of the area shown.

### Fixed

- Wishes: searching for more than one word ("top gun") no longer says Seerr is not reachable.
- Wishes: the menu entry appears right after connecting, without restarting the app.

## [1.0.3] - 2026-11-30

### Added

- Wishes over Seerr (formerly Jellyseerr): search movies and series, wish them (series season by season), see your wishes and their state; admins can approve or decline the open wishes of everybody. Off until switched on under Settings → Wishes (Seerr); the sign-in runs over Quick Connect with the Jellyfin account.
- Settings → Language: like the device, German or English. Further languages can be added as one text file each (docs/translations.md).

### Changed

- A long title in a list runs slowly to the left while its line has the focus, instead of ending in dots.
- The tagline on the info page uses up to two lines instead of being cut after one.
- Old screens that nothing led to any more (the previous home page, search and music player) are removed.
- CI: detekt and Android lint results stay in the build log instead of the repository's security tab.

### Fixed

- Trailers that YouTube refuses no longer switch to the YouTube app on their own: the next trailer of the film plays, after the last one a note offers "Open in YouTube".
- Long lists load the next lines earlier, so holding a key no longer stops at line 100.
- When the output cannot take the default audio track as a bitstream (TrueHD on plain ARC), the best track of the same language that it can take plays instead, for example Atmos in Dolby Digital Plus. A track chosen by hand stays.
- After an update from within the app, PsyFinity opens again on its own instead of staying closed. The update dialog asks once for "Display over other apps", which Android requires for this.
- Coming back to a list no longer flicks the focus to the top line and back, and the focus no longer jumps while scrolling.

## [1.0.2] - 2026-11-30

### Added

- YouTube trailers play inside PsyFinity instead of opening the YouTube app: OK pauses, left and right jump 10 seconds, Back closes. Videos YouTube does not allow to embed still open in the YouTube app.
- Fullscreen music player, opened from "Now playing": the artist backdrop over the whole screen, cover, title and what comes next at the bottom; the buttons fade after a few seconds.

### Changed

- Studio logos only in the info page header, all about the same size; logos that come as a picture on their own background are left out.

## [1.0.1] - 2026-11-30

### Added

- Info page header with the clear logo on the left and the studio logo on the right; studio logos also in the footer of lists, from Kodi's Studio Icons (Team Kodi, CC BY-SA 3.0, credited under Settings → About).
- Update check: PsyFinity looks for a newer release on GitHub at start, shows what is new and updates itself after one confirmation; Settings → About has "Check for updates".
- Media flags as wordmarks in the footer of lists and the info page (4K, Dolby Vision, HDR10+, HEVC, TrueHD, Atmos, DTS-HD MA, DTS:X, 7.1 and more); Settings → Customization switches to symbol and text.
- The media flag wordmarks are licensed under CC BY 4.0 (tools/flags/LICENSE.md).

### Changed

- The footer no longer repeats the runtime; it stays in the info block on the left.

- README: Downloader code 3321187 for installing on the TV.

## [1.0.0] - 2026-11-29

### Added

- First release of PsyFinity: a Jellyfin client for Google TV and Android TV with a layout like Kodi's Estuary skin, in the Psy look (Catppuccin Mocha, mauve).
- Movies, shows, music, music videos and file libraries as lists with details, poster and media flags; eight Estuary views per library (List, WideList, InfoWall, Wall, Poster, Shift, FanArt, Banner).
- Info pages for movies, shows and people, search, context menu on a long press of OK.
- Player bar like Estuary with audio, subtitle, chapter, speed, quality and aspect ratio controls; audio dialog that shows how the sound leaves the device.
- Music with artists, albums, tracks, genres and playlists, a "Now playing" page with lyrics or the artist picture.
- Sign-in, user and server selection in the Psy look, German and English.
- Music controls (previous, pause, stop, next) at the bottom of the side menu and on the home screen while music plays.

### Fixed

- The player no longer crashes when the clock is set to "Never" or "In menus".
- The side menu takes the focus in music, file, folder, season and episode lists.
- A playlist with the same track twice opens without crashing.
- Playback stops with a message instead of an endless spinner when the server does not answer.
- Skipping to the next or previous item while loading no longer keeps the old item playing.
- One network hiccup no longer makes the rest of a film transcode; lossless audio stays.
- Access tokens are no longer part of cloud backups and device transfers.
- "Now playing" no longer redraws the whole page every frame.
- Down from the password field goes to "Sign in".
- Crash and device profile reports name the PsyFinity repository.

### Changed

- README with a slideshow, installation with the Downloader app, CONTRIBUTING.md and issue forms for PsyFinity; the Jellyfin store texts are removed.

