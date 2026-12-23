# How Mycopi fits together

A single Android module (`app`), package `io.github.stephenjoy98.mycopi`, in Kotlin with Jetpack Compose and
Material 3. No dependency injection, no navigation library, no database: a small page stack, singletons (`object`s)
holding state as `StateFlow`s, the phone's Contacts provider and one SharedPreferences file.

```
app/src/main/java/io/github/stephenjoy98/mycopi/
├── MycopiApp.kt         Application: starts prefs, the contacts store and the update check
├── engine/              The picture generators, ported from Micopi (don't change what they draw)
│   ├── Generators.kt    Seed (name, email, phone, birthday → MD5), PictureFactory, Micopi 4 Shapes and Pixels
│   ├── Painter.kt       Micopi 4 palette, textures, shadows
│   └── Micopi6.kt       Micopi 6: Rng, palette, Painter6, Material / Beams / Tiles
├── contacts/            ContactsRepo (read/write photos), ContactsStore (live list), Assign (set, undo, restore)
├── fill/FillWorker.kt   "Fill in all": a foreground WorkManager job and its FillState
├── storage/Pictures.kt  Saved pictures and backups in Pictures/Mycopi (MediaStore, or files before Android 10)
├── data/                Prefs (settings, "made here" records) and the changelog parser
├── update/              Self-update from GitHub releases
└── ui/                  Screens; Theme.kt feeds the prefs to app-common's AppTheme

app-common/              Git submodule (https://github.com/stephenjoy98/app-common), Gradle module :common:
                         theme, settings tiles, About parts, apps list, every ic_* icon, shared by all the apps
```

## Pages

`ui/MainActivity.kt` keeps a stack of `Page` keys (a sealed interface: Contact, Fill, Find, Settings, Restore, About,
Changelog, Features, Updates) in `rememberSaveable`; `open(page)` pushes, back pops with predictive back (the page
scales as you swipe). To add a screen: add a `Page`, give it a key in `Page.key()` / `fromKey`, draw it in the `when`
in `MainActivity`. Notifications open a page through `MainActivity.openIntent(context, page)`, which gives each page
its own action and request code (PendingIntents that differ only in extras are the same one).

## Shared code (app-common)

The theme (`AppTheme`, `LocalExpressive`, `spatialSpring`), settings tiles (`SettingsGroup`, `SettingRow`,
`NewBadge`), About parts (`AboutCard`, `LinkRow`, `FeaturesCard`, `CreditsCard`, `MadeWith`), the apps list,
`SwipeSnackbarHost` and the haptics engine come from app-common, package `io.github.stephenjoy98.common`. Its icons merge into this app's
`R.drawable` because `android.nonTransitiveRClass=false`. Change them there (see its README), then update the
submodule here.

Haptics: `io.github.stephenjoy98.common.haptics`. Buttons use `onClick = tapped { … }` (TAP, or
`tapped(Haptic.SELECT)` for chips, segmented buttons and radio rows, `tapped(Haptic.WARNING)` for what opens a
destructive question), tick boxes `switched { … }`; screens keep `val haptic = rememberHaptic()` for outcomes
(`Haptic.CONFIRM` worked, `REJECT` failed or deleted, `OFF` removed, `DONE` Fill finished). `SettingRow` and the About
parts buzz by themselves, so they are never wrapped. There's no switch: it follows the phone's touch feedback setting.

## Making a picture

1. `ContactsRepo` lists contacts with their `photoKey` (PHOTO_FILE_ID, or a negative PHOTO_ID for thumbnail-only
   photos) and a `Seed` (name, email, phone, birthday; no phone = "047", as Micopi did).
2. `PictureFactory.make(seed, version, options)` draws on a 1080 logical canvas scaled to the chosen size. Style
   AUTO picks pixels when `md5[3] % 4 == 1`, else shapes; Micopi 6 styles use `Micopi6.Rng`; MIX picks among the
   chosen styles with Micopi 6's RNG. Letters (none, first, initials) are drawn on top. The same contact and version
   always give the same picture: changing that is a MAJOR version.
3. `Assign.set` backs up a photo Mycopi didn't make (if Backups is on), writes the picture with
   `ContactsRepo.setPictureBytes` (JPEG ≤ 1440 px, DisplayPhoto for every writable raw contact, the Photo data row as
   a fallback, then waits ≤ 4 s for a new photoKey) and records it in `Prefs.made`.
4. "Made here" = the recorded photoKey still equals the contact's current one, so a photo replaced elsewhere stops
   counting. `Assign.restore` puts a backup back; `Assign.setPhoto` sets a picture found online (Find online page:
   WebView image search, long-press, `CropSheet`).

## Fill in all

`FillWorker` (unique work "fill", foreground with the dataSync type) goes through the contacts for the chosen
`FillMode` (missing, made with the current style, chosen ones, everyone), keeping a contact's earlier version and
style when refilling, and publishes progress in `FillState` (done/total/failed and recent thumbnails) for
`FillScreen`.

## Adding a feature

1. Code it (mockup approved first for UI). New engine styles must not change existing pictures.
2. Add a line to `FEATURES` in `ui/AboutScreen.kt`, a CHANGELOG entry with a version bump, README.
3. New settings go in a `SettingsGroup` tile (`tile(highlight = true)` + `SettingRow(new = true)` while it is new).
4. Add smoke-test taps in `tools/emulator-smoke.sh`.

## Storage

- Contacts provider: the pictures themselves (Mycopi keeps no copies).
- SharedPreferences `mycopi`: theme, wallpaper colours, expressive, style, letters, mix, size, backups, update
  channel, last seen version, and `made` (JSON: contact id → version, style, letters, photoKey, time).
- `Pictures/Mycopi` (saved pictures) and `Pictures/Mycopi/Backups` (`<contactId>_<name>_<yyyyMMdd-HHmmss>.jpg|png`).

## Background jobs (WorkManager)

- `fill` (on demand, foreground) — `fill/FillWorker`.
- `update-check` (every 6 h) and `update-check-now` on app open — `update/UpdateWorker`.

## Tests and checks

`./gradlew assembleDebug` locally (there are no unit tests yet; the engine was checked against a Python port).
CI builds debug + release and runs an emulator smoke test (`tools/emulator-smoke.sh`: adds 8 contacts, taps through
every screen) whose screenshots go to the `ci-screenshots` branch.

## Dock, What's new and winter (1.6.0)

The first page and Settings share app-common's `AppDock` (home tab on the left, Settings on the right, as in every
app), drawn by `MainActivity` over the page stack; pages leave `LocalDockInset` free at the bottom. What's new after
an update is app-common's short `WhatsNewSheet`, reading the bundled CHANGELOG.md with app-common's `Changelog`.
The winter theme is app-common's `winter` package: `ProvideSnow` in the theme, `Snowfall()` over the app and
`winterTile()` in Settings → Look and feel.

## Settings as a tree

The first page is app-common's `SettingsTree`, which decides the order in every app. All of it is in `ui/SettingsScreen.kt`:
`SettingsScreen`: Look and feel (`LookScreen`), Pictures (`PicturesScreen`), Backed-up photos (`BackupsScreen`), Updates,
About. A new setting goes on the page it belongs to, or a new `section(…)` with its own `Page` in `MainActivity`; never as a tile on the first page.
