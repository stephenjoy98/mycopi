#!/usr/bin/env bash
# Emulator smoke test, run by CI on a booted emulator: installs the debug APK, adds a few test contacts, taps
# through every screen (contacts, a contact, Another one, Pixels, set a picture, Made here, Fill in pictures,
# Settings incl. wallpaper colours and light theme, backups, About, Changelog) and saves a screenshot of each,
# a screen recording, the UI tree where a tap missed, and the logs. Exits non-zero only if the app crashed.
#
#   tools/emulator-smoke.sh <debug.apk> <version> [output dir] [suite]
#
# suite = pictures, app, restore or all (default). CI runs the suites at the same time, each on its own
# emulator (app-common docs/CI.md); screenshot names don't overlap, so they can share one folder.
set -uo pipefail

APK=$1
VERSION=$2
OUT=${3:-emulator-output}
SUITE=${4:-all}
PKG=io.github.stephenjoy98.mycopi
mkdir -p "$OUT"
NOTES="$OUT/steps.txt"
: > "$NOTES"

note() { echo "$*" | tee -a "$NOTES"; }

# Waits (default 2 s, or $2) for the screen to settle, then saves a screenshot. Taps already wait for what
# they tap, so this pause only covers the animation into the new screen.
shot() {
    sleep "${2:-2}"
    adb exec-out screencap -p > "$OUT/$1.png" && note "screenshot $1"
}

# The emulator itself sometimes shows "… isn't responding" (often the launcher); tap Wait so it doesn't block.
dismiss_system_dialogs() {
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    if adb shell cat /sdcard/ui.xml | grep -q "isn't responding\|keeps stopping"; then
        local xy
        xy=$(adb shell cat /sdcard/ui.xml | python3 -I -c "
import re, sys
for m in re.finditer(r'text=\"(Wait|Close app|OK)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]', sys.stdin.read()):
    x1, y1, x2, y2 = map(int, m.groups()[1:])
    print((x1 + x2) // 2, (y1 + y2) // 2)
    break
")
        if [ -n "$xy" ]; then
            # shellcheck disable=SC2086
            adb shell input tap $xy
            note "dismissed a system 'not responding' dialog"
            sleep 2
        fi
    fi
}

# Taps the centre of the first on-screen element whose text (mode text) or content description (mode desc)
# is exactly $2. Saves the UI tree and notes it if there's no such element.
# A slow emulator can still be drawing (or showing the launcher) at the first look, so it looks again for ~15 s.
tap() {
    local mode=$1 label=$2 xy="" try
    # One UI dump per look (each takes about a second): the same tree is checked for a "not responding" dialog.
    for try in 1 2 3 4 5 6 7 8 9 10; do
    # A failed dump would leave the previous tree behind; start from none.
    adb shell rm -f /sdcard/ui.xml
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    if grep -q "isn't responding\\|keeps stopping" "$OUT/.ui.xml" 2> /dev/null; then
        dismiss_system_dialogs
        continue
    fi
    xy=$(python3 -I - "$OUT/.ui.xml" "$mode" "$label" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, mode, label = sys.argv[1:4]
attr = "text" if mode == "text" else "content-desc"
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    if node.get(attr) == label:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
    [ -n "$xy" ] && break
    sleep 1
    done
    if [ -n "$xy" ]; then
        # shellcheck disable=SC2086
        adb shell input tap $xy
        note "tapped $mode \"$label\" at $xy"
    else
        local name
        name="missing-$(echo "$label" | tr -c 'A-Za-z0-9' '-')"
        cp "$OUT/.ui.xml" "$OUT/$name.xml" 2>/dev/null
        note "MISSING $mode \"$label\" (UI tree saved as $name.xml)"
    fi
}

back() { adb shell input keyevent KEYCODE_BACK; sleep "${1:-1}"; }

# Prints "x y" for the centre of the first element whose text is exactly $1 (nothing if there's none).
centre_of() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    if node.get("text") == sys.argv[2]:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

# Centre of the first element whose text starts with $1 (mode "prefix") or whose content-desc is $1 (mode "desc").
centre_match() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" "$2" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
mode, want = sys.argv[2], sys.argv[3]
for node in root.iter("node"):
    ok = (node.get("text") or "").startswith(want) if mode == "prefix" else node.get("content-desc") == want
    if ok:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

# Prints the first on-screen text that matches the regular expression $1 in full (nothing if there's none). A failed dump
# would leave the tree before it behind, so the old one is deleted first (app-common docs/CI.md, trap 9).
text_matching() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    t = node.get("text") or ""
    if re.fullmatch(sys.argv[2], t):
        print(t)
        break
PY
}

# Like tap, but scrolls down (up to 5 times) until the element is on screen.
tap_scrolling() {
    local mode=$1 label=$2 attr
    [ "$mode" = text ] && attr=text || attr=content-desc
    for _ in 1 2 3 4 5; do
        adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
        if adb shell cat /sdcard/ui.xml | grep -q "$attr=\"$label\""; then
            tap "$mode" "$label"
            return
        fi
        adb shell input swipe 540 1700 540 700 300
        sleep 1
    done
    tap "$mode" "$label"
}

# Adds a phone-only contact with a name and phone number (and an e-mail if given).
add_contact() {
    local name=$1 phone=$2 email=${3:-} raw
    adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
    raw=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -o '_id=[0-9]*' | cut -d= -f2 | sort -n | tail -n1)
    adb shell content insert --uri content://com.android.contacts/data --bind "raw_contact_id:i:$raw" \
        --bind mimetype:s:vnd.android.cursor.item/name --bind "data1:s:$(printf %q "$name")"
    adb shell content insert --uri content://com.android.contacts/data --bind "raw_contact_id:i:$raw" \
        --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind "data1:s:$phone" --bind data2:i:2
    if [ -n "$email" ]; then
        adb shell content insert --uri content://com.android.contacts/data --bind "raw_contact_id:i:$raw" \
            --bind mimetype:s:vnd.android.cursor.item/email_v2 --bind "data1:s:$email" --bind data2:i:1
    fi
    note "added contact $name"
}

adb wait-for-device
note "Suite $SUITE: Mycopi $VERSION on $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"

for c in "Alex Morgan|604-555-0101|alex@example.com" "Ana Ruiz|604-555-0102|" "Chris O'Neil|604-555-0103|chris@example.com" \
         "Dana Kim|604-555-0104|" "Jordan Lee|604-555-0105|jordan@example.com" "Priya Shah|604-555-0106|" \
         "Sam|604-555-0107|" "Taylor Brooks|604-555-0108|taylor@example.com"; do
    IFS='|' read -r n p e <<< "$c"
    add_contact "$n" "$p" "$e"
done

# -g grants the runtime permissions it asks for (contacts, notifications).
adb install -r -g "$APK" | tee -a "$NOTES"

# Every haptic played goes to the log (app-common's docs/HAPTICS.md); steps.txt lists them at the end.
adb shell setprop log.tag.Haptics VERBOSE
# The emulator's log is small and drops its oldest lines in a long suite (app-common docs/CI.md, trap 8).
adb logcat -G 16M
adb logcat -c
adb shell screenrecord --time-limit 170 --bit-rate 3000000 /sdcard/run.mp4 &
REC=$!

adb shell am start -W -n "$PKG/.ui.MainActivity" | tee -a "$NOTES"
# Wait (up to a minute) until the contacts list is really on screen before the first screenshot.
for _ in $(seq 1 20); do
    dismiss_system_dialogs
    adb shell cat /sdcard/ui.xml | grep -q 'text="Search contacts"' && break
    sleep 3
done
dismiss_system_dialogs

# Suite pictures: a contact's picture in every style, set it, Made here, quick fill, Fill in all.
suite_pictures() {
    shot 01-contacts-no-picture 6

    # One contact: preview, another version, pixels, then set it.
    tap text "Alex Morgan"
    shot 02-contact 4
    tap text "Another one"
    shot 03-another-one 3
    tap text "Pixels"
    shot 04-pixels 3
    tap text "Material"
    shot 04b-material 3
    tap text "Beams"
    shot 04c-beams 3
    tap text "Tiles"
    shot 04d-tiles 3
    tap text "Initials"
    shot 04e-initials 3
    tap text "First"
    tap text "Auto"
    tap_scrolling text "Set as contact picture"
    shot 05-picture-set 5
    back
    shot 06-contacts-after-set 3
    tap_scrolling text "Made here · 1"
    shot 07-made-here 3
    # The sparkle on a row sets a picture straight away.
    tap text "No picture · 7"
    tap desc "Give Ana Ruiz a picture"
    shot 08-quick-fill 4

    # Fill in all: options, then run it and wait for the pictures. The FAB sometimes isn't in the UI tree, so fall
    # back to its place at the bottom right.
    read -r fx fy <<< "$(centre_match desc "Fill in pictures")"
    if [ -z "${fx:-}" ]; then
        read -r sw sh <<< "$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -n1 | tr x ' ')"
        fx=$((sw - sw / 6)); fy=$((sh - sh / 9))
        note "Fill in pictures button not in the UI tree; tapping its usual place"
    fi
    adb shell input tap "$fx" "$fy"
    note "tapped Fill in pictures at $fx $fy"
    shot 09-fill-options 3
    tap text "Contacts I choose…"
    shot 09b-choose-contacts 2
    tap text "Cancel"
    tap text "Only contacts without a picture"
    tap text "Start"
    shot 10-fill-running 3
    sleep 15
    shot 11-fill-done 1
    adb shell cmd statusbar expand-notifications
    shot 11b-fill-notification 2
    adb shell cmd statusbar collapse
    sleep 1
    tap text "Done"
    shot 12-contacts-all-filled 3
    tap text "All · 8"
    shot 13-all-contacts 3
}

# Suite app: Settings, wallpaper colours, light and dark, picture size, backups, Updates, About, Changelog, winter, What's new.
suite_app() {
    # Settings, wallpaper colours, light theme.
    tap desc "Settings"
    shot 14-settings 3
    tap text "Look and feel"
    shot 14b-look 2
    tap text "Colours from wallpaper"
    shot 15-settings-wallpaper-colours 3
    tap text "Light"
    shot 16-settings-light 3
    back
    shot 16b-settings-light 2
    back
    shot 17-contacts-light-wallpaper 3
    tap text "All · 8"
    tap text "Alex Morgan"
    shot 18-contact-light-wallpaper 4
    back
    tap desc "Settings"
    tap text "Look and feel"
    tap text "Dark"
    tap text "Colours from wallpaper"
    shot 18b-look-dark 2
    back
    back
    shot 18c-contacts-dark 3
    tap text "Alex Morgan"
    shot 18d-contact-dark 4
    back
    tap desc "Settings"
    tap text "Pictures"
    shot 18e-pictures 2
    tap text "Picture size"
    shot 19-picture-size 2
    back
    back
    tap text "Backed-up photos"
    shot 19b-backed-up-photos 2
    tap text "Restore"
    shot 20-backups 3
    back
    back
    tap_scrolling text "Updates"
    shot 20b-updates 5
    back
    tap_scrolling text "About Mycopi"
    shot 21-about 3
    # "See all N features" slides up a sheet with every feature; back closes it.
    xy=$(centre_match prefix "See all")
    if [ -n "$xy" ]; then adb shell input tap $xy; note "tapped See all at $xy"; else note "MISSING \"See all\" features row"; fi
    shot 21b-about-features 2
    back
    tap_scrolling text "Changelog"
    shot 22-changelog 3
    back
    for i in 1 2 3 4 5; do adb shell input swipe 540 1800 540 400 300; done
    shot 22b-about-bottom 2
    back
    back
    shot 23-home-again 3


    # 1.9.2: a tap right after Back must not reach the page that's leaving (app-common's PredictiveBackPages let it
    # through for ~0.5 s and changed settings unseen). Snow off (uiautomator can't read a page that never stops
    # drawing), animations 5× slower so the page is still leaving, then Back and a tap on the switch it showed, in
    # one adb call. The switch's setting must stay as it was.
    adb shell am force-stop "$PKG"; sleep 1
    printf '%s' '<?xml version="1.0" encoding="utf-8"?><map><boolean name="on" value="false" /><boolean name="tried" value="true" /></map>' > "$OUT/.snow.xml"
    adb push "$OUT/.snow.xml" /data/local/tmp/snow.xml > /dev/null
    adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/snow.xml shared_prefs/app_common_snow.xml'"
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    sleep 3
    tap desc "Settings"
    tap text "Backed-up photos"
    sleep 2
    before=$(adb shell "run-as $PKG cat shared_prefs/mycopi.xml" | grep -o 'name="backups" value="[a-z]*"')
    xy=$(centre_of "Back up photos before replacing")
    if [ -n "$xy" ]; then
        scale=$(adb shell settings get global animator_duration_scale | tr -d '\r')
        adb shell settings put global animator_duration_scale 5
        adb shell "input keyevent KEYCODE_BACK; sleep 0.3; input tap $xy"
        sleep 4
        shot 96-tap-after-back 1
        adb shell settings put global animator_duration_scale "${scale:-1}"
        after=$(adb shell "run-as $PKG cat shared_prefs/mycopi.xml" | grep -o 'name="backups" value="[a-z]*"')
        if [ "$before" = "$after" ]; then
            note "tap after back: the page that was leaving took no tap (backups ${before:-default} before and after)"
        else
            note "TAP AFTER BACK REACHED THE LEAVING PAGE: backups ${before:-default} -> $after"
        fi
    else
        note "MISSING \"Back up photos before replacing\" for the tap-after-back check"
    fi
    # Snow back to its own default for the winter switch below.
    adb shell am force-stop "$PKG"; sleep 1
    adb shell "run-as $PKG rm -f shared_prefs/app_common_snow.xml"

    # 1.x (2026-12-22): the winter switch, then What's new after an update (short, then all the notes). Pretends the
    # last version seen was 1.0.0 and opens the app again.
    adb shell am force-stop "$PKG"; sleep 1
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    sleep 3
    shot 90-home-dock 2
    tap desc "Settings"
    tap text "Look and feel"
    tap_scrolling text "Winter"
    shot 91-winter-switched 2
    tap_scrolling text "Winter"
    shot 92-winter-back 2
    adb shell am force-stop "$PKG"; sleep 1
    adb shell "run-as $PKG sed -i 's|name=\"last_seen_version\">[^<]*<|name=\"last_seen_version\">1.0.0<|' shared_prefs/mycopi.xml"
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    shot 93-whats-new-short 6
    tap text "All the notes"
    shot 94-whats-new-all 3
    tap text "Got it"
    shot 95-after-whats-new 2
}

# Suite restore: Style previews, a real backup and Put back, Find online.
suite_restore() {
    # Style choices with their previews.
    tap desc "Settings"
    tap text "Pictures"
    tap text "Style"
    shot 24-style-previews 5
    tap text "Mix"
    shot 24b-style-mix 5
    tap text "Done"
    tap_scrolling text "Letters"
    shot 24c-letters 2
    tap text "Initials (up to three)"
    shot 24d-pictures-after 2
    back
    back

    # This suite starts with no pictures: give Alex one first, so there's a photo to replace and back up.
    tap text "Alex Morgan"
    tap text "Another one"
    tap_scrolling text "Set as contact picture"
    sleep 4
    back
    # A real backup and put-back: make Mycopi forget it made Alex's picture, so replacing it keeps a backup first.
    adb shell am force-stop "$PKG"
    adb exec-out run-as "$PKG" cat shared_prefs/mycopi.xml > "$OUT/.prefs.xml"
    python3 -I - "$OUT/.prefs.xml" <<'PY'
import re, sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
s = re.sub(r'\s*<string name="made">.*?</string>', "", s, flags=re.S)
open(p, "w", encoding="utf-8").write(s)
PY
    adb exec-in "run-as $PKG sh -c 'cat > shared_prefs/mycopi.xml'" < "$OUT/.prefs.xml" && note "forgot which pictures Mycopi made"
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    sleep 4
    tap text "All · 8"
    tap text "Alex Morgan"
    tap text "Another one"
    tap_scrolling text "Set as contact picture"
    tap text "Replace"
    shot 25-replaced-with-backup 5
    back
    tap desc "Settings"
    tap text "Backed-up photos"
    tap text "Restore"
    shot 26-restore-page 4
    # 1.10.0: Settings › Localization. The backup's date shows as 2026-12-30 by default; after choosing "31 January, 2028"
    # it must read like "30 December, 2026".
    before=$(text_matching '[0-9]{4}-[0-9]{2}-[0-9]{2}')
    back
    back
    tap_scrolling text "Localization"
    shot 26b-localization 2
    tap text "Date format"
    shot 26c-date-formats 2
    tap text "31 January, 2028"
    shot 26d-localization-chosen 2
    back
    tap text "Backed-up photos"
    tap text "Restore"
    sleep 3
    after=$(text_matching '[0-9]{1,2} [A-Za-z]+, [0-9]{4}')
    shot 26e-restore-new-dates 1
    if [ -n "$before" ] && [ -n "$after" ]; then
        note "date format: the backup's date went from $before to $after"
    else
        note "DATE FORMAT CHECK FAILED: before '${before}', after '${after}'"
    fi
    tap desc "Alex Morgan"
    shot 27-put-back-dialog 2
    tap text "Put back"
    shot 28-put-back-done 6
    adb logcat -d | grep -E "ContactsRepo|Pictures" | tail -20 >> "$NOTES"
    back
    back
    back

    # Find online: Google Images for the contact in the app.
    tap text "All · 8"
    tap text "Alex Morgan"
    tap_scrolling text "Find online"
    shot 29-find-online 10
    back
    back
}

case "$SUITE" in
    pictures) suite_pictures ;;
    app) suite_app ;;
    restore) suite_restore ;;
    all) suite_pictures; suite_app; suite_restore ;;
    *) note "Unknown suite: $SUITE"; exit 2 ;;
esac

kill "$REC" 2> /dev/null
sleep 3
adb pull /sdcard/run.mp4 "$OUT/run.mp4" > /dev/null 2>&1 || note "no screen recording"

adb logcat -d > "$OUT/logcat.txt"
note "haptics played: $(grep -o 'Haptics *: .*' "$OUT/logcat.txt" | sed 's/.*: //' | tr -d '\r' | sort | uniq -c | awk '{printf "%s x%s, ", $2, $1}')"
adb logcat -d -b crash > "$OUT/crash.txt"
rm -f "$OUT/.ui.xml"

if grep -q "Process: $PKG" "$OUT/crash.txt"; then
    note "CRASH: see crash.txt"
    exit 1
fi
if ! adb shell pidof "$PKG" > /dev/null; then
    note "The app isn't running at the end of the test"
    exit 1
fi
note "No crashes"
