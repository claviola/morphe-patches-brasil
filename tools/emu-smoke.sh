#!/usr/bin/env bash
# emu-smoke.sh — install an app bundle on an emulator and check it does not crash.
#
#   tools/emu-smoke.sh
#
# Env vars:
#   GLOBOTV_APKM     .apkm bundle (required). Splits installed: base + the ABI,
#                  density and language matching EMU_ABI / EMU_LANG / EMU_DPI.
#   EMU_IMAGE        sdkmanager system-image path   default android-tv;x86 @ API 34
#   EMU_AVD          AVD name                        default globotv-smoke
#   EMU_ABI          ABI split to install            default armeabi_v7a
#   EMU_DPI          density split                   default xhdpi
#   EMU_LANG         language split                  default pt
#   EMU_PKG          package to watch                default com.globo.globotv
#   EMU_SECONDS      observation window after launch default 60
#   EMU_LOG_TAGS     extra logcat tags that must appear (space separated)
#   ANDROID_HOME     SDK root with emulator + platform-tools (default from env.sh)
#
# Prints OK/FAIL lines and exits non-zero on any FAIL. Cleans up: kills the
# emulator it started. Does not create or delete AVDs it did not create
# (an existing $EMU_AVD is reused).
set -u

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=env.sh
[ -f "$SCRIPT_DIR/env.sh" ] && . "$SCRIPT_DIR/env.sh"
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"

EMULATOR="$ANDROID_HOME/emulator/emulator"
ADB="$ANDROID_HOME/platform-tools/adb"
[ -x "$ADB" ] || ADB="$(command -v adb || true)"
# Other devices may be attached; always address the emulator itself.
EMU_SERIAL="${EMU_SERIAL:-emulator-5554}"
AVDMANAGER="$(command -v avdmanager || echo "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager")"

EMU_IMAGE="${EMU_IMAGE:-system-images;android-34;android-tv;x86}"
EMU_AVD="${EMU_AVD:-globotv-smoke}"
EMU_ABI="${EMU_ABI:-armeabi_v7a}"
EMU_DPI="${EMU_DPI:-xhdpi}"
EMU_LANG="${EMU_LANG:-pt}"
EMU_PKG="${EMU_PKG:-com.globo.globotv}"
EMU_SECONDS="${EMU_SECONDS:-60}"
EMU_LOG_TAGS="${EMU_LOG_TAGS:-}"
APKM="${GLOBOTV_APKM:?set GLOBOTV_APKM to the .apkm bundle}"

[ -x "$EMULATOR" ] || { echo "FAIL no emulator at $EMULATOR" >&2; exit 1; }
[ -x "$ADB" ] || { echo "FAIL no adb" >&2; exit 1; }

fail() { echo "  FAIL $*"; FAILED=1; }
ok()   { echo "  OK   $*"; }
FAILED=0
EMUPID=""
cleanup() { [ -n "$EMUPID" ] && kill "$EMUPID" 2>/dev/null; }
trap cleanup EXIT

# --- AVD -----------------------------------------------------------------------
if ! "$EMULATOR" -list-avds 2>/dev/null | grep -qx "$EMU_AVD"; then
    echo "== creating AVD $EMU_AVD ($EMU_IMAGE) =="
    echo no | "$AVDMANAGER" create avd -n "$EMU_AVD" -k "$EMU_IMAGE" -d tv_1080p --force >/dev/null 2>&1 \
        || echo no | "$AVDMANAGER" create avd -n "$EMU_AVD" -k "$EMU_IMAGE" --force >/dev/null \
        || { fail "avdmanager create"; exit 1; }
fi

# --- boot ----------------------------------------------------------------------
echo "== booting (headless) =="
"$ADB" start-server >/dev/null 2>&1
"$EMULATOR" -avd "$EMU_AVD" -no-window -no-snapshot -no-audio -gpu swiftshader_indirect \
    >"$TMPDIR/emu-smoke-$$.log" 2>&1 &
EMUPID=$!
for i in $(seq 1 60); do
    [ "$("$ADB" -s "$EMU_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
    sleep 5
done
[ "$("$ADB" -s "$EMU_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] \
    && ok "boot completed" || { fail "emulator did not boot in 5 min"; exit 1; }

# --- install -------------------------------------------------------------------
WORK="$(mktemp -d)"
unzip -o -q "$APKM" -d "$WORK"
splits="base.apk"
[ -f "$WORK/split_config.$EMU_ABI.apk" ] && splits="$splits split_config.$EMU_ABI.apk"
[ -f "$WORK/split_config.$EMU_DPI.apk" ] && splits="$splits split_config.$EMU_DPI.apk"
[ -f "$WORK/split_config.$EMU_LANG.apk" ] && splits="$splits split_config.$EMU_LANG.apk"
echo "== installing: $splits =="
# shellcheck disable=SC2086
if (cd "$WORK" && "$ADB" -s "$EMU_SERIAL" install-multiple -r $splits) >/dev/null 2>&1 \
    && "$ADB" -s "$EMU_SERIAL" shell pm list packages | grep -q "package:$EMU_PKG"; then
    ok "installed $EMU_PKG"
else
    fail "install failed"
fi

# --- launch --------------------------------------------------------------------
echo "== launching (leanback + normal category) =="
"$ADB" -s "$EMU_SERIAL" logcat -c
"$ADB" -s "$EMU_SERIAL" shell monkey -p "$EMU_PKG" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1 \
    || "$ADB" -s "$EMU_SERIAL" shell monkey -p "$EMU_PKG" 1 >/dev/null 2>&1

sleep "$EMU_SECONDS"
"$ADB" -s "$EMU_SERIAL" logcat -d > "$WORK/logcat.txt" 2>/dev/null

# --- checks --------------------------------------------------------------------
"$ADB" -s "$EMU_SERIAL" shell pidof "$EMU_PKG" | grep -q '[0-9]' \
    && ok "process alive after ${EMU_SECONDS}s" || fail "process not running after ${EMU_SECONDS}s"
grep -q "FATAL EXCEPTION.*$EMU_PKG\|FATAL EXCEPTION" "$WORK/logcat.txt" \
    && fail "FATAL EXCEPTION in logcat" || ok "no FATAL EXCEPTION"
if "$ADB" -s "$EMU_SERIAL" shell dumpsys activity activities 2>/dev/null \
    | grep -qE "mResumedActivity.*$EMU_PKG|topResumedActivity=.*$EMU_PKG|ResumedActivity:.*$EMU_PKG"; then
    ok "an activity is resumed"
elif grep -q "Displayed $EMU_PKG" "$WORK/logcat.txt"; then
    ok "an activity was displayed"
else
    echo "  WARN no resumed $EMU_PKG activity (may sit on a splash/login gate)"
fi
for tag in $EMU_LOG_TAGS; do
    grep -q "$tag" "$WORK/logcat.txt" && ok "log tag present: $tag" || fail "log tag absent: $tag"
done

echo "== last app-ish log lines =="
grep -iE "globo|globotv" "$WORK/logcat.txt" | tail -8
cp "$WORK/logcat.txt" "${OUT_DIR:-.}/emu-smoke-logcat.txt" 2>/dev/null || true
rm -rf "$WORK"

[ "$FAILED" = 0 ] && echo "== smoke test PASSED ==" || echo "== smoke test FAILED =="
exit "$FAILED"
