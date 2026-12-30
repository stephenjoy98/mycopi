# Changelog

Everything that changes in Mycopi, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

## [1.10.0] - 2026-12-30

### Added

- **Settings › Localization**: choose how dates are written. The usual one is 2028-01-31; the dates under Backed-up
  photos and in the changelog follow your choice. "Same in all my apps" keeps it the same in my other apps on your phone,
  without an account.

### Changed

- **Fitting a picture from Find online** has lines at the thirds and through the middle, and the picture snaps to the
  middle, where the line turns green. The picture is still saved as a square that contacts apps show as a circle.
- **Swiping back** keeps the page solid under your finger, smaller, over the darkened page behind it.
- **Vibrations are stronger**, a sheet sliding up is felt, and an update's download is felt all the way to the end:
  a tick as it fills, then a different one when it's ready or when it failed.

## [1.9.2] - 2026-12-29

### Fixed

- A tap right after going back no longer presses something on the page you just left.
- The search box lets go when the keyboard is hidden, so the keyboard doesn't come back by itself.

### Changed

- The dock's tabs get narrower on small screens so they always fit.

## [1.9.1] - 2026-12-28

### Changed

- **You can feel things working**: a light tick as Fill in all, an update download or a page in Find online fills up,
  firmer towards the end, and a soft steady tick while Mycopi is busy setting a picture or loading your contacts.
- **Snow settles on more cards**: the picture card on a contact's page, the arrows below it, the Fill in all card and the
  Updates card.

## [1.9.0] - 2026-12-28

### Added

- **More to feel**: choosing which updates to get, and the Undo in the bar at the bottom.

### Changed

- **The winter snow behaves like snow**: it falls where the phone tilts and piles up slowly on the cards. Tilt the phone far and
  part of it slides along the card while part crumbles and falls; tilt the other way and it all turns round.
- **What's new in an update is easier to read**: the notes have a box of their own with a scrollbar.
- **Vibrations feel clearer**: good news rises, bad news is heavy, and phones without fine vibration get short clicks instead of a
  buzz.

## [1.8.2] - 2026-12-28

### Changed

- **Every search bar looks the same** now: a filled pill, also when you choose contacts or look for a picture online.

## [1.8.1] - 2026-12-27

### Fixed

- **App icons in About are up to date**: when one of my apps gets a new icon, the list shows it the next time you open About. It
  could take a week.

### Removed

- Cookbook Recipes from the list of my apps, while it's still work in progress.

## [1.8.0] - 2026-12-23

### Removed

- The Vibration switch in Look and feel. Buttons and switches always give their buzz now, unless touch feedback is off in your
  phone's own settings.

## [1.7.0] - 2026-12-23

### Changed

- **Settings is one short page** of sections instead of a long list, in the same order in all my apps: Look and feel first, then
  Pictures and Backed-up photos, and Updates and About last. Nothing was removed.
- Pictures has the style, the letters and the size; Backed-up photos has the switch for keeping them and Restore. Both
  rows say how they're set, without opening them.

## [1.6.0] - 2026-12-22

### Added

- A winter theme: snow falls slowly in front of the pages and settles in a drift of its own on top of every card,
  chip and button. It's on by itself from December to February; Settings → Look → Winter turns it off or on.

### Changed

- A floating dock at the bottom, the same in all my apps: Contacts · Settings, with Contacts always on the left and Settings
  always on the right. Settings moved there from the top bar.
- What's new after an update is short: each change in a few words, newest first; All the notes shows them in full.

## [1.5.0] - 2026-12-15

### Changed

- **Material 3 expressive everywhere**: single choices (Theme, the Letters choice and the picture style) are connected button groups: separate
  buttons, the chosen one filled and fully round, corners that morph with a little bounce. Pages and other moving
  parts animate on Material 3 expressive springs, and colours fade without bouncing.
- **Predictive back, Material 3 expressive style**: swiping back from a page shrinks it, rounds its corners and leans
  it with your finger, with the page you're going back to already showing behind it. Let go and it finishes from
  there; change your mind and it springs back.
- **Stronger vibration**: every kind of haptic now plays at full strength; taps are a light click rather than a
  faint tick.

## [1.4.0] - 2026-12-15

### Added

- Vibration: every button, switch, tab and list row now buzzes, and each kind of action has its own feel: a light
  tick for a tap, a softer one for picking from a list, a click for switching on and a low tick for switching off,
  a double click when something worked, a rising buzz before something you can't undo, a double thud when something
  failed or was deleted, and a little rising flourish when a long job finishes. Setting a picture, saving one or
  putting a photo back clicks twice; removing or deleting thuds; the Replace, Remove and delete questions warn first;
  Fill in pictures ends with the flourish. Settings → Feel → Vibration turns it off (it also follows the phone's own
  touch feedback setting).

## [1.3.1] - 2026-12-13

### Changed

- The list of my other apps on the About page shows straight away, even offline on a new install. It now comes from
  the same shared library as the rest of the look.

## [1.3.0] - 2026-12-13

### Changed

- **Settings look like Gmail's**: every setting is its own rounded tile, grouped under small headings, the same in
  all my apps. Theme buttons are now in the order Light, Dark, System.
- **Filled icons** with rounded corners everywhere, instead of outlines, the same in all my apps.
- Under the hood: the look all my apps share (theme, settings tiles, About page, icons) now comes from one shared
  library, app-common, so they stay alike.

## [1.2.3] - 2026-12-10

### Fixed

- About: "See all" now opens the full feature list on its own page; the sliding sheet jumped while you scrolled it.

## [1.2.2] - 2026-12-10

### Changed

- About looks the same as in Location Ticker: a short description under the icon, "What it does" shows the first
  three features with "See all" sliding up a sheet with the whole list, the links card comes before "Based on
  Micopi", and a new **Open-source libraries** card lists everything Mycopi is built with.

## [1.2.1] - 2026-12-09

### Changed

- About: "Your contacts never leave your phone." now sits on its own just above "Made with", the same as in
  Location Ticker; the JoyPixels flag credit moved to the Licence row.

## [1.2.0] - 2026-12-09

### Added

- Micopi 6's three styles, drawn the way Micopi 6.1.92 drew them: **Material collage** (layered paper-like shapes
  with soft shadows), **Explosive beams** (bright square outlines bursting from a corner) and **Gallery tiles** (a
  grid of coloured, textured tiles), with Micopi 6's own textures.
- Style in Settings now offers **One style** (radio buttons), **Mix** (tick any of the five styles and each contact
  gets one of them, the way Micopi 6 picked) or **Auto** (Shapes or Pixels, as before), with four sample contacts
  for each. A contact's page lists every style as chips, plus Mix.
- **Letters**: None, First letter or Initials (up to three, like Micopi 6).
- Fill in pictures can **redo the pictures Mycopi made** in the current style, or work on **contacts you choose**
  from a searchable list.
- About lists my other apps at the bottom: **My apps** (installed, tap to open, hold for details) and **More apps
  by @stephenjoy98** (tap for what it does, its GitHub releases, and Install, which downloads the latest stable
  release and hands it to Android's installer). The list comes from github.com/stephenjoy98/apps.
- Restore has a menu: **Delete all backups…**, and **Remove every picture…**, which asks twice and backs up every
  photo first (even with backups off) so you can put them back.

### Changed

- About: "What it does" folds up (tap it to see every feature), there's a GitHub link, and the credit at the bottom
  now reads "Made with ♥ by @stephenjoy98, with the help of Claude by Anthropic, in 🇨🇦 Canada".
- "Colours from wallpaper" is on by default, as in my other apps, so they all look the same. If you'd turned it
  off yourself, it stays off.
- "Show the first letter" became **Letters** (None / First letter / Initials). On is First letter, off is None, so
  nothing changes for pictures you already have.

## [1.1.1] - 2026-12-09

### Fixed

- A contact's page now shows the picture they actually have, so a picture set from Find online, Restore or
  Contacts shows up straight away. The new picture appears once you tap "Make a new picture", "Another one" or
  change the style or letter; "Show current picture" goes back.
- The "Picture set" message with Undo now shows after setting a picture from Find online (it was cleared before
  it could appear).

## [1.1.0] - 2026-12-09

### Added

- Find online: on a contact's page, "Find online" opens Google Images for their name inside Mycopi (you can change
  the search). Open a picture, long-press it, drag and pinch it to fit the circle, and set it as their picture. Their
  old photo is backed up first, and Undo puts it back. Only the search you type is sent to Google.
- Style now shows four sample contacts drawn in each style (Auto, Shapes, Pixels), so you can see what you're picking.
- Restore lists the pictures Mycopi made too: tap one to take it off (the contact gets their old photo back if there's
  a backup, otherwise no picture), or remove all of them at once.

### Fixed

- Putting a backed-up photo back failed. Pictures are now decoded and saved again before being handed to
  Contacts, an account that refuses the full-size photo gets the small one, and if it still fails you're told why.

## [1.0.0] - 2026-12-09

### Added

- Mycopi is here: a fresh, Material 3 take on Micopi. It gives contacts without a picture one of their own, made
  from their name, phone number, e-mail and birthday, the same picture Micopi would have made.
- Contacts list with search, and filters for contacts with no picture, pictures made here, or everyone. Tap the
  sparkle on a row to give that contact a picture straight away (with Undo).
- A page for each contact: a large preview, "Another one" to step through endless versions, Auto, Shapes or
  Pixels style, and the first letter on or off. Set it as the contact picture, save it to Pictures/Mycopi or
  share it.
- Fill in pictures: give every contact without a picture (or every contact) one in the background, with the
  pictures appearing as they're made and a progress notification.
- Backups: a photo is kept in Pictures/Mycopi/Backups before Mycopi replaces it, and "Backed-up photos" puts it
  back. You can also remove a picture.
- Settings: light, dark or system theme, colours from your wallpaper (Android 12+), Material expressive, default
  style, first letter and picture size (720, 1080 or 1440 px).
- Pictures are always composed at 1080 px and scaled, so a contact looks the same on every phone.
- Updates: Settings › Updates shows whether a newer version is out, with what's new, and downloads and installs
  it. Choose stable releases, stable releases with new features only, or every beta; update automatically once
  you leave the app, on Wi-Fi only if you like. A new version also slides up on the contacts list once per visit.
- About page with everything Mycopi does, credits to Micopi, and this changelog. "What's new" shows after updates.
