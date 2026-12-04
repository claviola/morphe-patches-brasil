#!/usr/bin/env bash
# dev.sh — single entry point for the development loop.
#
#   tools/dev.sh build            compile the patch bundle (needs a GitHub token
#                                 with read:packages in GITHUB_ACTOR/GITHUB_TOKEN)
#   tools/dev.sh apply            apply all default patches to $GLOBOTV_APKM
#   tools/dev.sh decode           apktool-decode the last apply output
#   tools/dev.sh verify           build + apply + decode + check every site in
#                                 tools/verify-sites.txt; prints OK/FAIL per site
#   tools/dev.sh matrix           produce the signed device builds (tools/matrix.sh)
#
# Everything lands in $OUT_DIR (default ./out, gitignored). Inputs are supplied
# through the environment — nothing is read from or written to the repo:
#
#   TOOLS_DIR         tool install root            default ~/.local/share/morphe-tools
#   JAVA_HOME         JDK 21 (default: $TOOLS_DIR/jdk; macOS Contents/Home handled)
#   ANDROID_HOME      Android SDK                  default $TOOLS_DIR/android-sdk
#   GLOBOTV_APKM      app file to patch            required for apply/verify/matrix
#   MORPHE_MPP        bundle to apply              default patches/build/libs/patches-*.mpp (newest)
#   MORPHE_CLI        morphe-desktop jar           default $TOOLS_DIR/morphe-cli/morphe-desktop-*-all.jar
#   TRUST_CA_CERT     PEM for the traffic-inspection builds   (matrix only)
#   MORPHE_KEYSTORE   signing keystore for device builds      (matrix only)
#   MORPHE_KS_PASS    keystore password            default Morphe
#   MORPHE_KS_ALIAS   keystore alias               default morphe

set -euo pipefail
cd "$(dirname "$0")/.."

TOOLS_DIR="${TOOLS_DIR:-$HOME/.local/share/morphe-tools}"
OUT_DIR="${OUT_DIR:-$PWD/out}"
: "${JAVA_HOME:=$TOOLS_DIR/jdk}"
[ -x "$JAVA_HOME/Contents/Home/bin/java" ] && JAVA_HOME="$JAVA_HOME/Contents/Home"
: "${ANDROID_HOME:=$TOOLS_DIR/android-sdk}"
export JAVA_HOME ANDROID_HOME

die() { echo "dev.sh: $*" >&2; exit 1; }
[ -x "$JAVA_HOME/bin/java" ] || die "no JDK 21 at $JAVA_HOME — run tools/bootstrap.sh"

MPP="${MORPHE_MPP:-$(ls -t patches/build/libs/patches-*.mpp 2>/dev/null | head -1)}"
CLI="${MORPHE_CLI:-$(ls "$TOOLS_DIR"/morphe-cli/morphe-desktop-*-all.jar 2>/dev/null | head -1)}"
APKTOOL_JAR="${APKTOOL_JAR:-$TOOLS_DIR/apktool/apktool.jar}"
RUN_DIR="$OUT_DIR/last"

cmd_build() {
    [ -n "${GITHUB_TOKEN:-}" ] || die "GITHUB_TOKEN (read:packages) not set"
    : "${GITHUB_ACTOR:?set GITHUB_ACTOR to your GitHub username}"
    ./gradlew buildAndroid
}

cmd_apply() {
    [ -f "${GLOBOTV_APKM:-}" ] || die "GLOBOTV_APKM not set or missing"
    [ -f "$MPP" ] || die "bundle not found — run 'tools/dev.sh build' or set MORPHE_MPP"
    [ -f "$CLI" ] || die "Morphe CLI not found — run tools/bootstrap.sh"
    rm -rf "$RUN_DIR"; mkdir -p "$RUN_DIR"
    "$JAVA_HOME/bin/java" -jar "$CLI" patch "$GLOBOTV_APKM" -p "$MPP" --force \
        -t "$RUN_DIR/tmp" -r "$RUN_DIR/result.json" -o "$RUN_DIR/out.apk" \
        | tee "$RUN_DIR/patch.log"
}

cmd_decode() {
    [ -f "$RUN_DIR/out.apk" ] || die "no $RUN_DIR/out.apk — run apply first"
    "$JAVA_HOME/bin/java" -jar "$APKTOOL_JAR" d "$RUN_DIR/out.apk" -o "$RUN_DIR/decoded" -f \
        > "$RUN_DIR/apktool.log" 2>&1
    echo "decoded to $RUN_DIR/decoded"
}

cmd_verify() {
    cmd_build && cmd_apply && cmd_decode
    echo "== verify =="
    local fails=0 total=0
    # tools/verify-sites.txt, one check per line:
    #   LABEL | file glob (relative to decoded/, ** allowed) | regex
    # A regex starting with ! must NOT match (in any matching file); otherwise the
    # regex must match in at least one file matched by the glob. Matching is
    # multi-line (Python re with DOTALL).
    while IFS='|' read -r label glob regex; do
        case "$label" in ''|\#*) continue ;; esac
        label="${label// /}"; glob="${glob## }"; glob="${glob%% }"; regex="${regex## }"
        total=$((total + 1))
        if LABEL_GLOB="$glob" SITE_REGEX="$regex" python3 - "$RUN_DIR/decoded" <<'PY'
import glob, os, re, sys
root = sys.argv[1]
rx = os.environ["SITE_REGEX"]
negate = rx.startswith("!")
if negate:
    rx = rx[1:]
pat = re.compile(rx, re.S)
files = [f for f in glob.glob(os.path.join(root, os.environ["LABEL_GLOB"]), recursive=True) if os.path.isfile(f)]
hits = [f for f in files if pat.search(open(f, encoding="utf8", errors="replace").read())]
sys.exit(0 if (not hits if negate else hits) else 1)
PY
        then
            echo "  OK   $label"
        else
            echo "  FAIL $label"
            fails=$((fails + 1))
        fi
    done < tools/verify-sites.txt
    local warns
    warns=$(grep -c 'WARNING\|not found' "$RUN_DIR/patch.log" || true)
    total=$((total + 1))
    if [ "$warns" = 0 ]; then echo "  OK   zero skipped secondary hooks"
    else echo "  FAIL $warns warnings in patch.log"; fails=$((fails + 1)); fi
    echo "== $((total - fails))/$total checks passed =="
    [ "$fails" = 0 ]
}

cmd_matrix() {
    exec tools/matrix.sh "${@}"
}

case "${1:-}" in
    build)  cmd_build ;;
    apply)  cmd_apply ;;
    decode) cmd_decode ;;
    verify) cmd_verify ;;
    matrix) shift; cmd_matrix "$@" ;;
    *) grep '^#   tools/dev.sh' "$0"; exit 1 ;;
esac
