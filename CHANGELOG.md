# Changelog

Everything that changes in Mycopi, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[Semantic Versioning](https://semver.org/).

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
