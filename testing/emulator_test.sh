#!/usr/bin/env bash
# End-to-end check against the mock Instagram fixture on a running emulator.
# Needs: adb on PATH (emulator with `adb root`), both APKs installed, ReelBlock's accessibility service enabled.
set -u
A=${ADB:-adb}
PREFS=/data/data/app.reelblock/shared_prefs/settings.xml
fail=0

dump() { $A shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1; $A shell cat /sdcard/w.xml; }
label() { dump | grep -o 'text="[^"]*" resource-id="com.instagram.android:id/screen_label"' | sed 's/text="\([^"]*\)".*/\1/' | head -1; }
tap() {
  local b; b=$(dump | grep -o "resource-id=\"com.instagram.android:id/$1\"[^>]*bounds=\"[^\"]*\"" | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | head -1)
  [ -z "$b" ] && { echo "  (no node $1)"; return 1; }
  set -- $(echo "$b" | tr '[],' '   ')
  $A shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
swipe_up() { $A shell input swipe 540 1600 540 600 200; }
expect() { local got; got=$(label); if [ "$got" = "$2" ]; then echo "PASS $1 -> '$got'"; else echo "FAIL $1: expected '$2', got '$got'"; fail=1; fi; }
setprefs() { # strict stories (release build is not debuggable, so write prefs as root)
  $A shell am force-stop app.reelblock
  local xml="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"block_reels\" value=\"true\" /><boolean name=\"strict\" value=\"$1\" /><boolean name=\"block_stories\" value=\"$2\" /></map>"
  local d=/data/data/app.reelblock
  echo "$xml" | $A shell "mkdir -p $d/shared_prefs && cat > $PREFS && chown -R \$(stat -c %u:%g $d) $d/shared_prefs && restorecon -R $d"
  $A shell settings put secure enabled_accessibility_services none
  $A shell settings put secure enabled_accessibility_services app.reelblock/.ReelBlockService
  sleep 2
}
start() { $A shell am force-stop com.instagram.android; $A shell input keyevent KEYCODE_HOME; sleep 5; $A shell am start -n com.instagram.android/mock.ig.Main >/dev/null; sleep 3; }
startprefs() { # value of start_messages
  $A shell am force-stop app.reelblock
  $A shell "sed -i 's#</map>#<boolean name=\"start_messages\" value=\"$1\" /></map>#' $PREFS"
  $A shell settings put secure enabled_accessibility_services none
  $A shell settings put secure enabled_accessibility_services app.reelblock/.ReelBlockService
  sleep 2
}

echo "== default: Messages as base page, block Reels tab and home scrolling, allow one shared reel and stories"
setprefs false false
start; expect "Instagram opens on Messages" "DM SCREEN"
tap feed_tab; sleep 4; expect "Home with a reel in the feed is left alone" "HOME FEED"
$A shell input swipe 900 300 200 300 200; sleep 2
if dump | grep -q 'text="story 0"'; then echo "FAIL stories row did not scroll"; fail=1; else echo "PASS stories row scrolls sideways"; fi
expect "sideways scroll does not leave Home" "HOME FEED"
$A shell input swipe 540 900 540 1700 200; sleep 2; expect "scrolling up at the top is ignored" "HOME FEED"
swipe_up; sleep 2; expect "home feed scroll goes to Messages" "DM SCREEN"
tap feed_tab; sleep 2; expect "feed was not reloaded" "HOME FEED"
tap open_story; sleep 3; expect "story stays open" "STORY VIEWER"
$A shell input keyevent KEYCODE_BACK; sleep 3; expect "closing a story stays on Home" "HOME FEED"
tap clips_tab; sleep 2; expect "Reels tab goes to Messages" "DM SCREEN"
swipe_up; sleep 1; tap direct_tab; sleep 1; expect "scrolling messages is not blocked" "DM SCREEN"
tap open_shared_reel; sleep 3; expect "shared reel plays" "SHARED REEL 1"
swipe_up; sleep 2; expect "swiping to next reel closes viewer" "DM SCREEN"

echo "== start on Messages switched off"
startprefs false
start; expect "Instagram opens on Home" "HOME FEED"

echo "== strict + stories blocked"
setprefs true true
start
tap direct_tab; sleep 1; tap open_shared_reel; sleep 3; expect "shared reel is closed" "DM SCREEN"
tap feed_tab; sleep 1; tap open_story; sleep 3; expect "story is closed" "HOME FEED"

stats=$($A shell cat /data/data/app.reelblock/shared_prefs/stats.xml)
for cat in 0 1 2 3; do
  if echo "$stats" | grep -q "$(date +%F)|$cat\" value=\"[1-9]"; then echo "PASS stats recorded for category $cat"; else echo "FAIL no stats for category $cat"; fail=1; fi
done

setprefs false false
exit $fail
