# Mycopi

Mycopi gives every contact in your phone a picture of their own. Contacts without a photo get a colourful
picture made from their name, phone number, e-mail address and birthday, so each one is different and always the
same for that person.

Mycopi is a fresh Material 3 take on [Micopi](https://github.com/easytarget2000/micopi_android) by Easy Target,
whose drawing rules it keeps: a contact gets the picture Micopi would have made.

## Features

- **Contacts**: every contact, filtered to those without a picture by default, with search and "Made here" and
  "All" filters. The sparkle on a row gives that contact a picture straight away (with Undo).
- **A contact's page**: the contact's current picture; "Another one" steps through endless new versions in any style
  (Micopi 4's Shapes and Pixels, Micopi 6's Material collage, Explosive beams and Gallery tiles, a mix of them, or
  Auto), with no letter, the first letter or initials; set it as the contact picture, save it to Pictures/Mycopi, or
  share it.
- **Fill in pictures**: contacts without a picture, a redo of the pictures Mycopi made (in the current style),
  contacts you choose, or everyone, in the background with a progress notification.
- **Find online**: search Google Images for a contact inside the app, long-press a picture, fit it to the circle (it snaps to the middle,
  with lines to line it up) and set it as their picture (the old photo is backed up; Undo puts it back).
- **Restore**: before Mycopi replaces a photo it keeps it in Pictures/Mycopi/Backups, and Restore puts it back. It
  also lists the pictures Mycopi made, so you can take them off one by one or all at once. Its menu deletes all
  backups, or removes every contact's picture after backing each one up.
- **My other apps**: About lists the other apps from [app-common](https://github.com/stephenjoy98/app-common):
  installed ones open with a tap, the others show what they do with links to their releases and an Install button.
- **Vibration**: a different buzz for each kind of action (tap, choose, switch on or off, done, warning, failed,
  finished), from app-common's haptics engine; it follows your phone's touch feedback setting.
- **Look**: light, dark or system theme, colours from your wallpaper (Android 12+) and Material expressive. The
  default theme is a neutral dark theme with a near-white accent.
- **Dock**: a floating dock at the bottom, the same in all my apps: Contacts · Settings.
- **Settings**: one short page of sections, each with a page of its own, in the same order in all my apps: Look and feel,
  Pictures, Backed-up photos, Localization, Updates, About.
- **Localization**: how dates are written (2028-01-31 by default, or one of the usual other ways). "Same in all my apps"
  keeps the choice the same in my other apps on the phone, without an account.
- **Winter**: from December to February snow falls over the pages and piles up slowly on the cards. It
  follows the phone's tilt, and slides and tumbles off past 60° (Settings → Look and feel →
  Winter turns it off or on).
- Pictures are composed at 1080 px and scaled to the size you choose (720, 1080 or 1440 px), so a contact looks
  the same on every phone.
- **Updates**: Settings › Updates checks this repository's GitHub releases (stable, stable with new features only,
  or beta), shows what's new and downloads and installs the new version, by hand or automatically (Wi-Fi only if
  you like).
- Your contacts never leave your phone. Mycopi goes online for its own updates and, when you use Find online, for
  the search you type (sent to Google) and the picture you pick. With "Same in all my apps" on, other apps on the phone
  can read your date format, and nothing else.

## Install

Download `mycopi-X.Y.Z.apk` from [Releases](../../releases). Every push to `main` makes a beta (pre-release);
stable releases are made on purpose. Needs Android 8.0 or later.

## Build

```
git clone --recurse-submodules https://github.com/stephenjoy98/mycopi.git
./gradlew assembleDebug testDebugUnitTest
```

The shared look of the owner's apps (theme, settings tiles, About page, icons) comes from the
[app-common](https://github.com/stephenjoy98/app-common) submodule; after a plain clone run `git submodule update --init`.

Kotlin 2.2, Android Gradle Plugin 8.13, Jetpack Compose with Material 3, compileSdk 36, targetSdk 35, minSdk 26.
The version lives in `gradle.properties` (`appVersion`, Semantic Versioning) and the build refuses to run without
a matching `## [x.y.z]` entry in `CHANGELOG.md`.

How the code fits together: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). How to change it:
[CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

GPL-3.0-or-later (see [LICENSE](LICENSE) and [NOTICE](NOTICE)). The picture generator and its textures come from
Micopi (Copyright (C) 2014 Easy Target, Apache License 2.0). Icons are Google's Material Icons (Apache 2.0). See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
