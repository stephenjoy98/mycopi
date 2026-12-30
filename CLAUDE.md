# CLAUDE.md — Mycopi

Working notes for Claude. Read this first; it captures decisions and context from earlier sessions so work can
continue after the conversation history is compacted. README.md describes features for users; CHANGELOG.md lists
every release.

## The project

**Mycopi**: an Android app that gives contacts without a photo a generated picture, a Material 3 remake of
Micopi (Easy Target, 2014, Apache-2.0, https://github.com/easytarget2000/micopi_android). Same owner and the
**same rules as `stephenjoy98/heat-map`** (the user asked for that on 2026-12-09): mockup first, before/after
pictures, SemVer, beta/stable CI, wide dialogs, Material icons, neutral dark default theme.

- Owner: **@stephenjoy98** (GitHub), based in Canada. Licence: **GPL-3.0-or-later**; NOTICE credits Micopi
  (Apache-2.0 is GPLv3-compatible). Keep the Micopi credit in NOTICE, README, THIRD_PARTY_NOTICES and About.
- Repo: **`stephenjoy98/mycopi`** (the user insisted on this repo for the app). `main` is the default branch and where
  work goes. If a session is assigned another work branch, branch from the latest `main` and open a PR into `main`.
  Commit messages end with the Co-Authored-By / Claude-Session trailers from the session's system reminder. No
  model names in commits or code.
- Package: `io.github.stephenjoy98.mycopi`. Single `app` module.
- Toolchain (same as heat-map): Kotlin 2.2.21, AGP 8.13.0, Gradle 8.14.3, compileSdk 36, targetSdk 35, minSdk 26,
  Compose BOM 2025.09.01, Material 3, WorkManager 2.10.3. No Firebase, no Play services, **no INTERNET permission**.

## Workflow rules from the user (same as heat-map)

- **Mockup first for any UI change**: draw it (Pillow, scratchpad; before/after side by side when something
  changes), send it with SendUserFile, wait for approval, then code only the approved design. The 1.0.0 design
  (5 screens) was approved on 2026-12-09; the mockup script used `micopi_gen.py`, a Python port of the generator
  (kept in the session scratchpad, may be gone: port it again from `engine/` if needed).
- **Before-and-after pictures in every release** with a visible change: `docs/screenshots/<x.y.z>/<what>.png`,
  side-by-side labelled PNGs (~1200 px wide, <400 KB) from the ci-screenshots branch (previous vs new run) or
  mockups. CI's `tools/release_shots.py` adds them to the release notes.

## Docs in every app (user's rule, 2026-12-12)

Every app built for the user is open source and ships these docs from its first release (Toolkit 0.1.0 is the
model; copy its files and adapt them). Keep them true with every release, alongside CHANGELOG and `FEATURES`.
- **Code comments**: KDoc on every public class and function; say *why*, and explain Android quirks where they
  bite (e.g. why a step waits for window focus). A new developer should be able to change a feature from the
  comments and docs alone.
- **README.md** (for users): what the app does, feature by feature; privacy (what leaves the phone and when);
  install (release APK name, minimum Android); build (`./gradlew assembleDebug testDebugUnitTest`, any Gradle
  properties); links to the docs below; licence.
- **docs/ARCHITECTURE.md** (for developers): package layout tree, how pages/navigation work and how to add one,
  how to add a feature/tool (every file to touch, incl. FEATURES, CHANGELOG, README, smoke test), each subsystem's
  flow in order, storage (databases, prefs files), background jobs, tests and checks.
- **CONTRIBUTING.md**: house rules (design/mockup first, Material 3 + Material icons, wide dialogs, privacy by
  default, SemVer + CHANGELOG entry, comments), the checks to run before a PR, and the GPL contribution line.
- **NOTICE** (copyright + licence, bundled third-party data) and **THIRD_PARTY_NOTICES.md** (table: component,
  licence, use; test-only and server-only dependencies listed separately).
- **CLAUDE.md**: working notes for the next session (rules, toolchain, keystore SHA-1, architecture, open items).
- Any **server or extra component** gets its own README: endpoints, privacy rules it enforces, step-by-step
  setup/deploy, local development and test commands, and how to change its format safely.

## Shared code: app-common (user's request, 2026-12-13)

- **https://github.com/stephenjoy98/app-common** (public) holds everything the apps share, so one change reaches every
  app: `AppTheme` (neutral schemes, Colours from wallpaper, Material expressive, `LocalExpressive`, `spatialSpring`),
  Gmail-style settings tiles (`SettingsGroup(title) { tile(highlight) { SettingRow(..., new = true) } }`, `TiledCard` +
  `TileGap()`, `NewBadge`), About parts (`AboutCard`, `LinkRow`, `FeaturesCard`, `FeatureRow`, `CreditsCard`, `MadeWith`,
  `ClaudeMark`, `GITHUB_USER`), the apps list (`AppsSection`, `AppCatalog`, `CatalogInstallReceiver` + its manifest
  entries), `SwipeSnackbarHost`, the JoyPixels flag and **every `ic_*` icon** (Material **Round**: filled, rounded
  corners; new ones with app-common's `tools/make_icons.py`; Compose `Icons.Rounded` / `Icons.AutoMirrored.Rounded`).
- It is the `app-common/` git submodule, built from source as Gradle module `:common` (settings.gradle.kts), with
  `android.nonTransitiveRClass=false` so app code keeps writing `R.drawable.ic_*`. CI checks it out with
  `submodules: recursive`; Dependabot (`gitsubmodule`) opens a PR when it moves. Clone with `--recurse-submodules` or
  run `git submodule update --init`.
- **Haptics** (user, 2026-12-15: "different type of actions must have different haptic feel"): app-common's engine,
  `tapped { }` / `tapped(Haptic.X) { }` / `switched { }` on every control, `rememberHaptic()` for outcomes (CONFIRM,
  REJECT, OFF, WARNING, DONE); never wrap `SettingRow`/About parts (they buzz already). New buttons get a haptic too.
  **Since 2026-12-28 follow app-common's `docs/HAPTICS.md`** (Google's guides; user: "it is missing in some places in
  some apps"): every slider gets `slid(…)` / `slidRange(…)`, drags `rememberNotches`, pick-up/let-go `GRAB`/`DROP`; next to
  every progress indicator that shows work happening, `ProgressHaptics(fraction)` or `IndeterminateHaptics()` (user,
  2026-12-18).
- **Click handlers are lambdas** (app-common, 2026-12-28, from MedicRx's dead Save button): `tapped { save() }`,
  `onBack = { pop() }`, never `::save` (Compose can keep the first reference with stale captured values).
- **Text boxes** (user, 2026-12-28): app-common's `AppTextField` for every text box, `SearchField` for every search bar
  (Mycopi's search bars switched in 1.8.2), never a bare `OutlinedTextField`.
- **Update notes** (user, 2026-12-28): app-common's `UpdateNotes(markdown)` replaces `Text(notesText(release))` on the
  Updates page and in `UpdateSheet` (ui/UpdatesScreen.kt; needs the submodule past d7adb48).
- Shared things change **in app-common, through the leader chat** (see "How the chats work" below), never as a copy in
  this app. When the leader says a change is ready: `git -C app-common fetch origin main && git -C app-common checkout
  <commit>`, build, commit (version + CHANGELOG if people will see it). The app keeps only its own bits: a thin `ui/Theme.kt` that feeds its prefs
  to `AppTheme`, its About text, `FEATURES` and `LIBRARIES`. Rules still apply: settings rows are tiles (outer corners
  24 dp expressive / 16 dp, inner 4 dp, 2 dp gaps), a new feature's tile is highlighted with a NEW badge until people
  have tried it, theme buttons Light · Dark · System.

## How the chats work (owner, 2026-12-29)

- The chat named **"app-common" is the leader**: it looks after the app-common repo, every app's version and all messages
  between chats (app-common `docs/ROLLOUT.md`; `python3 -I app-common/tools/app_versions.py` shows where every app stands).
- Message **only the leader** (send_message); never another app's chat. If another chat messages this one, tell the leader.
- **Never push to app-common** or open/merge pull requests there. Need something shared added, changed or fixed: send the
  leader what and why, the file, and the code if tried here. Don't build a copy in this app meanwhile. Hand over any
  unfinished app-common work (branch, PR, done, left).
- **"A shared change is ready" from the leader = the owner's request to update this app**: without asking, move the
  submodule to the named commit, make the listed changes, bump the version, update CHANGELOG/README/About/CLAUDE.md, run
  every test, open a PR, and once checks pass and the test pictures look right, merge it and release a **beta**.
- **Still ask the owner first** for: a stable release, a new design (mockup), anything that deletes data or changes who can
  see it, and anything the leader asks beyond the item above.
- **Report to the leader** after each release and when starting or finishing something big: app, version, beta tag,
  app-common commit, what changed, what was left out and why, any problem in shared code.
- This chat still looks after Mycopi's own features, asked for here.

## How to work in this environment

- **The Android SDK is installed locally** at `/opt/android-sdk` (platform 36, build-tools 36; `dl.google.com` was
  added to the "Main" environment for it). `local.properties` (git-ignored) has `sdk.dir=/opt/android-sdk`; the
  scratchpad/SDK may be gone in a new container: reinstall with cmdline-tools + `sdkmanager "platform-tools"
  "platforms;android-36" "build-tools;36.0.0"`. `./gradlew assembleDebug` works locally (~2 min cold).
- **Fast CI and progress in chat (user, 2026-12-24: "Apply the same CI setup to all other apps and all chats in the
  future")**: the workflow follows app-common's `docs/CI.md`: `build` (debug only on branches, release too on main) ‖
  `unit-tests` ‖ the emulator smoke test as a matrix of suites (pictures, app, restore; `tools/emulator-smoke.sh <apk> <version>
  <out> <suite>`, `all` runs every one) on a cached emulator snapshot → `screenshots` merges them onto ci-screenshots
  (steps.txt has a section per suite); `publish` on main after build + unit-tests. Docs-only pushes skip the emulator,
  a newer push cancels an older branch run, gradle.properties turns on the build and configuration caches. New taps go
  in the suite they belong to.
- **Progress in chat (user, 2026-12-24, changed 2026-12-28; also in app-common's CLAUDE.md and the setup script's
  `~/.claude/CLAUDE.md`)**: every progress update starts with a bar of **20 blocks** (5% each) **in backticks** (they
  give it a background), the percentage, the time left and the finish time **in the user's own time zone
  (America/Vancouver), never UTC**, then one line per job (✓ done, … running, ✗ failed):
  `▰▰▰▰▰▰▰▰▰▰▰▱▱▱▱▱▱▱▱▱` 57% · about 4 min left (done ~8:31 AM). CI: `TZ=America/Vancouver python3 -I
  app-common/tools/ci_progress.py stephenjoy98/mycopi <commit or branch>`; local work: estimate it; no basis for a
  time = leave the time out, still show the bar. (Replaces the old 16-block bar.)
- **No emulator locally** (no KVM). CI publishes betas from `main` (`vX.Y.Z-beta.<run>`, newest 3 kept) and stable
  releases only via workflow_dispatch `stable: true` (`gh api -X POST
  repos/stephenjoy98/mycopi/actions/workflows/android.yml/dispatches -f ref=main -f 'inputs[stable]=true'`) or `[stable]`
  in the commit message: **never release stable unless the user says so** (user, 2026-12-28). The emulator suites (work
  branches only, API 34 google_apis) add 8 test contacts with `content insert`, install with `-g`, tap through the
  screens by text/content-desc, save PNGs + run.mp4 + logcat; fail only on a crash. The `screenshots` job puts them on
  the **`ci-screenshots`** branch: `git fetch origin ci-screenshots` and look at the PNGs before saying a change works.
  GitHub from here: `gh api` (REST) only.
  Keep tap labels in the script in sync with UI text (chip labels include counts: "No picture · 7", "Made here · 1").
- Icons: every `ic_*` lives in app-common (Round set; its `tools/make_icons.py`). Only the launcher icon stays here.
- Before pushing: build locally, grep for leftovers, re-read the diff.

## Versioning and releases (SemVer)

- Version only in `gradle.properties` → `appVersion` (currently **1.10.0**). versionCode = MAJOR*10000 + MINOR*100 +
  PATCH. Build fails without a `## [x.y.z]` CHANGELOG entry.
- MAJOR = breaks existing data (e.g. pictures change for the same contact, prefs format), MINOR = features,
  PATCH = fixes. Every user-visible change: bump `appVersion` + CHANGELOG entry (Keep a Changelog, written for users;
  bundled as "What's new" and About → Changelog). Fold follow-ups into an unreleased version's entry.
- Keep README.md, THIRD_PARTY_NOTICES.md and the About page's `FEATURES` list (ui/AboutScreen.kt) in sync with
  every release.
- Signing: `app/signing/dev.keystore` (pkcs12, alias dev, password mycopidev), debug and release; SHA-1
  4E:22:76:13:91:03:43:03:41:6A:1D:CD:6F:09:6F:84:93:A3:92:0B.

## Architecture (app/src/main/java/io/github/stephenjoy98/mycopi)

- `engine/`: **a faithful port of Micopi's engine; don't change drawing rules** (pictures must stay what Micopi
  made; a change is MAJOR). `Painter.kt` (ColorCollection palette, Textures from assets `texture_{noise,towel,marble}.png`,
  BitmapShader MIRROR, shadow layers), `Generators.kt`: `Seed(name, email, phone, birthday)` → `md5(version)` =
  MD5 of name+email+phone+birthday+(version*9) in ISO-8859-1, hex without leading zeros, padded with the name;
  nulls concatenate as "null" (Java), no phone = "047". `PictureFactory.make` draws on a **1080 logical canvas
  scaled to `options.size`** (Micopi used the screen width, so pictures varied by phone). AUTO style = Micopi's
  `md5[3] % 4 == 1` → pixels, else plates. `Style` AUTO/SHAPES/PIXELS; first letter optional (white, sans-serif).
- `contacts/`: `ContactsRepo` (list with PHOTO_FILE_ID/PHOTO_ID as `photoKey` (negative = thumbnail-only id),
  `seed`, thumbnails (LruCache), `photoBytes` (full size), `setPictureBytes` writes `RawContacts.DisplayPhoto` with
  "rw" for **every raw contact** (read-only accounts skipped) then reads back the photoKey, `removePicture` deletes
  Photo data rows), `ContactsStore` (StateFlow list, ContentObserver debounced 400 ms, refresh on resume),
  `Assign` (set = generate → backup non-Mycopi photo if backups on → set → `Prefs.setMade`; remove; restore).
- `data/Prefs`: SharedPreferences "mycopi" + StateFlows: theme, dynamic_color (on by default), expressive (on),
  style, show_letter, size (720/1080/1440), backups (on), last_seen_version, `made` JSON (contact id → version,
  style, letter, photoKey, time). "Made here" = made[id].photoKey == current photoKey (so a photo replaced elsewhere
  stops counting). The changelog parser is app-common's `changelog/` (since 1.6.0).
- `storage/Pictures`: Pictures/Mycopi (saved) and Pictures/Mycopi/Backups (`<contactId>_<name>_<yyyyMMdd-HHmmss>.jpg|png`)
  via MediaStore on 29+, files + WRITE_EXTERNAL_STORAGE (maxSdk 28) on 26–28. After a reinstall MediaStore hides
  older backups from the app (said in the empty state).
- `fill/FillWorker`: unique WorkManager job "fill", foreground (dataSync type; manifest merges
  SystemForegroundService's type), `FillState` StateFlow (done/total/failed/recent 144 px thumbnails) for the
  screen; keeps a contact's earlier Mycopi version/style when refilling. Notifications open the Fill page through
  `MainActivity.openIntent(context, page)` (own action + request code per page).
- `ui/`: `MainActivity` (page stack of `Page` keys in rememberSaveable, app-common's `PredictiveBackPages`, `AppDock`,
  What's new sheet after updates), `ContactsScreen` (LargeTopAppBar, pill search field, FilterChips
  with counts, letter column, ✨ quick fill with Undo, ExtendedFAB "Fill in all N", permission empty state),
  `ContactScreen` (circle preview on a surfaceContainer card, chevrons + "Another one", `ConnectedButtonGroup`, switch,
  Set (confirm dialog when replacing a non-Mycopi photo) / Save / Share via FileProvider `${applicationId}.files`,
  overflow: Open in Contacts, Remove picture, Backed-up photos), `FillScreen`, `SettingsScreen` (`SettingRow`),
  `RestoreScreen`, `AboutScreen` (+ `ChangelogScreen`, `WhatsNewSheet`, `FEATURES`), `Theme.kt` (feeds Prefs to
  app-common's `AppTheme`),
  `Common.kt` (only `LetterAvatar`; MaterialIcon, TipIconButton, BackButton, PageScaffold, WideAlertDialog, SectionHeader
  and EmptyState come from app-common's `ui/Basics.kt` since 1.9.2: import `io.github.stephenjoy98.common.ui.*`); snackbars are app-common's `SwipeSnackbarHost`.
- `update/` (ported from heat-map 2.63.2): `Updater` (GitHub `stephenjoy98/mycopi` releases; assets `mycopi-X.Y.Z.apk`;
  newer = higher SemVer or same version with a different `<!-- build: sha -->` marker vs `BuildConfig.BUILD_COMMIT`;
  PackageInstaller session; `inForeground` from MainActivity; `resumeMissedInstall` on resume), `InstallReceiver`,
  `UpdateWorker` (6 h periodic + `runNow` on every onStart). Prefs `auto_update` (off), `update_wifi_only` (on),
  `update_frequency` (STABLE / STABLE_FEATURES / BETA). UI `ui/UpdatesScreen.kt`: `UpdatesScreen` (`Page.Updates`,
  Settings › Updates with red dot when Available/Ready) and `UpdateSheet` (ModalBottomSheet on the contacts
  list once per session via `UpdatePrompt`, reset after 30 min away; never over What's new). Notifications open
  `MainActivity.openIntent(context, OPEN_UPDATES)`. **The repo must be public** for the API and asset downloads to
  work without a token (the user was asked to make it public on 2026-12-09; the proxy here refuses settings writes).
  1.0.0 is the first stable release (tag v1.0.0).
- 1.1.0 (mockups approved 2026-12-09): `ContactsRepo.setPictureBytes` returns `Written.Ok(photoKey)` / `Written.Failed(reason)`:
  decodes and re-encodes to JPEG ≤1440 px (`normalise`), DisplayPhoto per raw contact, falls back to the Photo data row
  (`writePhotoRow`, IS_SUPER_PRIMARY), waits ≤4 s for a photoKey different from before, else `makePrimary`. (Put back
  used to fail for the user; cause not pinned down on their phone, so this hardens every step and reports the reason.)
  `Assign.restore` returns an error string or null; `Assign.setPhoto`/`undo` for web pictures (old bytes + MadePicture).
  `RestoreScreen` = "Restore": backups grid + "Pictures Mycopi made" (undo one: newest backup for that contact or
  remove; "Remove all…"). Settings Style = `StyleDialog` with 4 sample contacts (`SAMPLES`, `sampleVersion` picks
  versions so Auto shows 2 shapes + 2 pixels). `ui/FindOnlineScreen.kt` (`Page.Find(contactId)`, "Find online" beside
  Save on ContactScreen): WebView on `google.com/search?tbm=isch&q=`, long-press → hitTestResult IMAGE_TYPE or
  SRC_IMAGE_ANCHOR_TYPE (`requestImageRef` "src") → `download` (data: or http with WebView UA/cookies/referer, ≤25 MB,
  ≤1440 px) → `CropSheet` (pinch/drag, circle overlay, square crop) → `Assign.setPhoto` → `PendingSnack` shown with
  Undo on the contact page. Smoke test: Style previews, forgets `made` via run-as to force a real backup, Replace,
  Restore → Put back (logs ContactsRepo lines into steps.txt), Find online.
- Launcher icon: adaptive vector (plates + M) with a monochrome layer; About draws its two layers (painterResource
  can't draw adaptive icons).

## Style (same as heat-map)

- Material 3, Google Material icons (no emoji), text a size up with no letter spacing, long-press tooltips on icon
  buttons, every AlertDialog wide (`WideAlertDialog`), neutral near-white accent in the dark default theme. Generated
  pictures keep Micopi's own colours; never theme them.
- When something can't be done exactly, do the closest sensible thing and say so plainly.
- 1.1.1: the contact page shows the contact's **current picture** (`ContactsRepo.picture`, keyed on photoKey) until you
  browse (`browsing`: Another one / style / letters / "Make a new picture"); "Show current picture" goes back. Find
  online's `PendingSnack` is collected with `snapshotFlow` (keying LaunchedEffect on it cancelled the snackbar).
- 1.2.0 Micopi 6 (6.1.92, decompiled with jadx): `engine/Micopi6.kt` = `Rng` (Java String.hashCode of
  name+email+phone+birthday+retry, × (retry or 999), Java LCG; phone "047" → ""), palette (`color(i) = P[i % (len-1)]`),
  `Painter6` (one Paint whose colour/shader/shadow carry over, like Micopi 6), Material / Beams (+ pixel mirror) /
  Tiles; broken-corner edge from `java.util.Random(rng.state)` instead of Math.random. Textures in `assets/m6/`
  (4 and 11 never existed → plain). `Style` = AUTO, SHAPES, PIXELS, MATERIAL, BEAMS, TILES, MIX; MIX picks among
  `Prefs.mix` in `Micopi6.ORDER` with Micopi 6's RNG (Shapes/Pixels picked → Micopi 4 engine). `Letters` NONE /
  FIRST / INITIALS replaced `show_letter` (migrated; MadePicture JSON keeps "l" and adds "lt", "m"). `FillMode`
  MISSING / MADE (current style) / CHOSEN (`FillState.chosen`, in memory) / EVERYONE. Restore ⋮: delete all backups;
  remove every picture (asks twice, backs up each photo first regardless of the pref, skips any it couldn't back up).
- About page (user's rule for every app; full layout in heat-map's CLAUDE.md, "About page"): description under the
  header; "What it does" card = first 3 FEATURES + "See all N features" → `FeaturesScreen` page (`Page.Features`; a sheet glitched); links card (icon rows);
  "Based on Micopi"; "Open-source libraries" `CreditsCard` (keep `LIBRARIES` in sync with dependencies); after the
  apps list, a privacy line alone (bodySmall, onSurfaceVariant, centred, top 8 dp; no credits in it), then at the very
  bottom `MadeWith` ("Made with ♥ by @stephenjoy98 / with the help of ✳ Claude by Anthropic / in 🇨🇦 Canada", taps
  open GitHub; from app-common, flag = its `joy_flag_ca.png`, JoyPixels, credited in THIRD_PARTY_NOTICES).
- Apps list (1.2.0, user's request, shared by every app; in app-common since 1.3.0): `apps.AppCatalog` +
  `apps.AppsSection`. Source: app-common's `common/src/main/assets/apps/` (`apps.json` + `icons/`,
  bundled in the APK, refreshed from raw.githubusercontent.com, cached in filesDir/cacheDir; moved from
  stephenjoy98/apps in 1.3.1). Manifest: `<queries>` MAIN/LAUNCHER intent (to
  see installed apps) + `CatalogInstallReceiver` + REQUEST_INSTALL_PACKAGES, all in app-common's manifest. Install = releases/latest of the
  app's repo, asset matching `apk` regex, PackageInstaller session (Android asks to confirm). Update only when the
  latest stable is numerically higher (`isNewer`), so betas newer than stable never "update" backwards.
- Theme: app-common's `AppTheme` (ui/Theme.kt only feeds it Prefs.theme, dynamic_color, expressive): the two switches
  "Colours from wallpaper" (Monet) and "Material expressive" (shapes, type, springs), the same in every app.
- Settings tiles (1.3.0, mockup approved 2026-12-13): app-common's `settings/SettingsGroup.kt`
  (`SettingsGroup(title) { tile(highlight) { SettingRow(..., new = true) } }`: Gmail-style tile per row, 2 dp gaps,
  outer corners 24 dp expressive / 16 dp, inner 4 dp, `surfaceContainer`; a new feature's tile = `primaryContainer`
  + `NewBadge`, until people have tried it), from app-common. Theme order Light · Dark · System
  (`ThemeChoice` in SettingsScreen.kt).

## M3 Expressive (user, 2026-12-15: "All UI, UX and animations follow M3 Expressive", in every app)

- Motion: app-common's `spatialSpring()` (moves, sizes), `fastSpatialSpring()` (small parts, corners) and
  `effectsSpring()` (colour, fades); no `tween`. Single choices: app-common's `ConnectedButtonGroup`, never
  segmented buttons. material3 1.4.0 has no public expressive components, so build missing ones in app-common on the
  M3 Expressive specs. Waypoint did it first (1.11.0); haptic strengths were raised a step in app-common the same day.
- Predictive back: app-common's `PredictiveBackPages` (seekable: previous page behind, top page shrinks, rounds and
  leans with the gesture) holds the page stack in `MainActivity`; Location Ticker's `PageHost` does the same its own way.
- **1.6.0 (owner, 2026-12-22, mockup approved in Waypoint `docs/design/dock-everywhere-mockup.png`)**: app-common's
  `AppDock` (Contacts · Settings; home always left, Settings always right, the rest is this app's), shown on the first page and
  on Settings; the top bar's gear is gone. What's new is app-common's short `WhatsNewSheet` (`changelog/`, this app's
  own `data/Changelog.kt` removed). Winter theme: `ProvideSnow` in the theme, `Snowfall()` over the app,
  `winterTile()` in Settings → Look.
- **1.7.0, the settings tree (user, 2026-12-23: "Build the settings tree as you suggested, have the same sequence, settings
  names and icons")**: app-common's `SettingsTree`, mockups there in `docs/design/settings-tree-1.png` and `-2.png`. New
  settings go inside a section's page, never on the first one.
- **1.8.0 (user, 2026-12-23)**: no Vibration switch in Look and feel any more ("Remove the vibration buttons"); the buzzing stays and
  follows the phone's touch feedback.
- **1.9.0 (user, 2026-12-28)**: app-common's snow that piles up, slides, falls and turns with the phone; `UpdateNotes` for an update's
  notes (`notesText` is gone); its haptics by Google's guides (its docs/HAPTICS.md: read it before adding a control). Gaps
  filled here: the update frequency (the rest already buzzed: checked).
- **1.9.1 (user, 2026-12-28: "Build the rest")**: `ProgressHaptics` on Fill in all, the update download and Find online's
  page bar; `IndeterminateHaptics` beside every spinner (contacts, restore list, setting a picture, Find online's download);
  `snowCap` on the contact page's picture card and arrow pill, Fill in all's card and the Updates card (`snowRoom()` above
  the first card of a scrolling page); MainActivity passes lambdas (`{ pop() }`), not `::pop`.
- **1.9.2 (leader, 2026-12-30: "time to update Mycopi", the owner's "Go ahead with the tap fix")**: app-common eb9a4e0:
  `PredictiveBackPages` no longer lets taps reach the page that's leaving (half a second after Back they used to change
  settings unseen), `SearchField` lets go of the focus when the keyboard hides, the dock shrinks on narrow screens. Mycopi's
  copies of the Basics in `ui/Common.kt` deleted.
- **1.10.0 (leader, 2026-12-30, the owner's "Yes" to app-common #48, beta only)**: app-common 4ec5a95. Find online's
  `CropSheet` replaced by app-common's `PictureCropSheet` (`crop/`, `CropShape.Circle`, `longSide` 1440, `mayShrink = false`;
  `onUse` runs `Assign.setPhoto` on the picker's thread, `onDone` refreshes and leaves the Undo snack). Localization:
  `Localization.init` in `MycopiApp` (prefs "mycopi"), `Page.Localization` ("settings/localization") with `LocalizationTiles`,
  `onLocalization` in `SettingsTree`, `SharedSettingsProvider` in the manifest, `SharedSettings.pull` in `MainActivity.onStart`;
  the dates on the Restore page go through `Dates.show` (`shownDate`); changelog dates follow by themselves. The update sheet is
  `AppSheet`; `UpdateDownloadHaptics` (`DownloadHaptics`) on the Updates page and in the sheet, outside the `when`. Backup file
  names keep their own stamp.
