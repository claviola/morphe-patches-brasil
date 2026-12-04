#!/usr/bin/env bash
# bootstrap.sh — install every pinned tool this repo needs under one directory.
#
# Installs into ${TOOLS_DIR:-$HOME/.local/share/morphe-tools}:
#   jdk/            Temurin JDK 21.0.13.1+2
#   android-sdk/    cmdline-tools 22.0 (15859902) + build-tools;37.0.0 + platforms;android-36
#   apktool/        apktool 3.0.3 (jar + wrapper)
#   jadx/           jadx 1.5.7
#   morphe-cli/     morphe-desktop 2.6.3 all-jar
#
# Every download is verified against the pinned checksum below (SHA-256, or
# SHA-1 where only SHA-1 is published — Google's repository metadata).
# Nothing is installed outside TOOLS_DIR; no system package manager is used.
#
# Usage: tools/bootstrap.sh [--check]
#   --check  verify versions/checksums of an existing install, install nothing.

set -euo pipefail

TOOLS_DIR="${TOOLS_DIR:-$HOME/.local/share/morphe-tools}"
CHECK_ONLY=0
[ "${1:-}" = "--check" ] && CHECK_ONLY=1

# --- pinned tools -------------------------------------------------------------
JDK_VERSION="21.0.13.1+2"
JDK_URL_MAC="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_mac_hotspot_21.0.13.1_2.tar.gz"
JDK_SHA256_MAC="1b5eff1741bb83d32e2e19aade71452bb42e40f047c01d3e178d438304c9a26d"
JDK_URL_LINUX="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"
JDK_SHA256_LINUX="bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e"

CMDTOOLS_BUILD="15859902"   # cmdline-tools 22.0
CMDTOOLS_URL_MAC="https://dl.google.com/android/repository/commandlinetools-mac_x86_64-${CMDTOOLS_BUILD}_latest.zip"
CMDTOOLS_SHA1_MAC="1a79e61677b99cb0ce622792713cbea7ff2dc5de"
CMDTOOLS_URL_LINUX="https://dl.google.com/android/repository/commandlinetools-linux-${CMDTOOLS_BUILD}_latest.zip"
CMDTOOLS_SHA1_LINUX="040d3996a65543d22ec4bf73e4c37aa37a8d4af4"
SDK_PACKAGES=("build-tools;37.0.0" "platforms;android-36")

APKTOOL_VERSION="3.0.3"
APKTOOL_URL="https://github.com/iBotPeaches/Apktool/releases/download/v${APKTOOL_VERSION}/apktool_${APKTOOL_VERSION}.jar"
APKTOOL_SHA256="dbf930b076c6b9be08d57c449cacefc3bdd6b71ebd59b3066fc0e1f5b14f9423"

JADX_VERSION="1.5.7"
JADX_URL="https://github.com/skylot/jadx/releases/download/v${JADX_VERSION}/jadx-${JADX_VERSION}.zip"
JADX_SHA256="1755e4242ade71a077438723689f404079592ec7764a3a0572f98fef94ebcbf3"

MORPHE_CLI_VERSION="2.6.3"
MORPHE_CLI_URL="https://github.com/MorpheApp/morphe-desktop/releases/download/v${MORPHE_CLI_VERSION}/morphe-desktop-${MORPHE_CLI_VERSION}-all.jar"
MORPHE_CLI_SHA256="21f8c7a3f92a809d1d0f1927e6cd132eb3c0b5cc044341f55a3892ae90254628"
# -----------------------------------------------------------------------------

case "$(uname -s)" in
    Darwin) OS=mac ;;
    Linux)  OS=linux ;;
    *) echo "bootstrap: unsupported OS $(uname -s) (macOS and x86_64 Linux only)" >&2; exit 1 ;;
esac

die() { echo "bootstrap: $*" >&2; exit 1; }

sha() { # sha <algo> <file>
    case "$1" in
        sha256) shasum -a 256 "$2" | awk '{print $1}' ;;
        sha1)   shasum -a 1   "$2" | awk '{print $1}' ;;
    esac
}

fetch() { # fetch <url> <dest> <algo> <expected>
    local url="$1" dest="$2" algo="$3" expected="$4"
    if [ -f "$dest" ] && [ "$(sha "$algo" "$dest")" = "$expected" ]; then
        echo "  cached $(basename "$dest")"
        return
    fi
    [ "$CHECK_ONLY" = 1 ] && die "missing or wrong checksum: $dest (run without --check)"
    echo "  downloading $(basename "$dest")"
    mkdir -p "$(dirname "$dest")"
    curl -fL --retry 3 -o "$dest" "$url"
    local actual
    actual="$(sha "$algo" "$dest")"
    [ "$actual" = "$expected" ] || die "checksum mismatch for $url: got $actual, want $expected"
}

[ "$CHECK_ONLY" = 0 ] && mkdir -p "$TOOLS_DIR"
echo "Tools dir: $TOOLS_DIR"

# --- JDK 21 -------------------------------------------------------------------
echo "== JDK $JDK_VERSION =="
if [ "$OS" = mac ]; then jdk_url=$JDK_URL_MAC; jdk_sum=$JDK_SHA256_MAC
else jdk_url=$JDK_URL_LINUX; jdk_sum=$JDK_SHA256_LINUX; fi
fetch "$jdk_url" "$TOOLS_DIR/downloads/jdk.tar.gz" sha256 "$jdk_sum"
if [ ! -d "$TOOLS_DIR/jdk" ] && [ "$CHECK_ONLY" = 0 ]; then
    mkdir -p "$TOOLS_DIR/jdk"
    tar xzf "$TOOLS_DIR/downloads/jdk.tar.gz" -C "$TOOLS_DIR/jdk" --strip-components 1
fi
JAVA_HOME="$TOOLS_DIR/jdk"
[ -x "$JAVA_HOME/Contents/Home/bin/java" ] && JAVA_HOME="$JAVA_HOME/Contents/Home"   # macOS layout
[ -x "$JAVA_HOME/bin/java" ] || die "no java under $TOOLS_DIR/jdk"
"$JAVA_HOME/bin/java" -version 2>&1 | head -1

# --- Android SDK ---------------------------------------------------------------
echo "== Android cmdline-tools $CMDTOOLS_BUILD + ${SDK_PACKAGES[*]} =="
SDK="$TOOLS_DIR/android-sdk"
if [ "$OS" = mac ]; then ct_url=$CMDTOOLS_URL_MAC; ct_sum=$CMDTOOLS_SHA1_MAC
else ct_url=$CMDTOOLS_URL_LINUX; ct_sum=$CMDTOOLS_SHA1_LINUX; fi
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
    fetch "$ct_url" "$TOOLS_DIR/downloads/cmdline-tools.zip" sha1 "$ct_sum"
    rm -rf "$SDK/cmdline-tools/latest" "$SDK/cmdline-tools/_tmp"
    mkdir -p "$SDK/cmdline-tools/_tmp"
    unzip -q -o "$TOOLS_DIR/downloads/cmdline-tools.zip" -d "$SDK/cmdline-tools/_tmp"
    mv "$SDK/cmdline-tools/_tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
    rm -rf "$SDK/cmdline-tools/_tmp"
fi
SDKM="$SDK/cmdline-tools/latest/bin/sdkmanager"
[ -x "$SDKM" ] || die "sdkmanager not found at $SDKM"
if [ "$CHECK_ONLY" = 0 ]; then
    yes | "$SDKM" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
    "$SDKM" --sdk_root="$SDK" "${SDK_PACKAGES[@]}" >/dev/null
fi
for pkg in "${SDK_PACKAGES[@]}"; do
    dir="${pkg%;*}/${pkg#*;}"
    [ -d "$SDK/$dir" ] || die "SDK package missing: $pkg"
done
echo "  build-tools 37.0.0, platform android-36 present"

# --- apktool -------------------------------------------------------------------
echo "== apktool $APKTOOL_VERSION =="
fetch "$APKTOOL_URL" "$TOOLS_DIR/apktool/apktool.jar" sha256 "$APKTOOL_SHA256"
if [ ! -x "$TOOLS_DIR/apktool/apktool" ] && [ "$CHECK_ONLY" = 0 ]; then
    cat > "$TOOLS_DIR/apktool/apktool" <<EOF
#!/bin/sh
exec "$JAVA_HOME/bin/java" -jar "$TOOLS_DIR/apktool/apktool.jar" "\$@"
EOF
    chmod +x "$TOOLS_DIR/apktool/apktool"
fi

# --- jadx ----------------------------------------------------------------------
echo "== jadx $JADX_VERSION =="
fetch "$JADX_URL" "$TOOLS_DIR/downloads/jadx.zip" sha256 "$JADX_SHA256"
if [ ! -x "$TOOLS_DIR/jadx/bin/jadx" ] && [ "$CHECK_ONLY" = 0 ]; then
    mkdir -p "$TOOLS_DIR/jadx"
    unzip -q -o "$TOOLS_DIR/downloads/jadx.zip" -d "$TOOLS_DIR/jadx"
fi

# --- Morphe CLI -----------------------------------------------------------------
echo "== Morphe CLI $MORPHE_CLI_VERSION =="
fetch "$MORPHE_CLI_URL" "$TOOLS_DIR/morphe-cli/morphe-desktop-${MORPHE_CLI_VERSION}-all.jar" sha256 "$MORPHE_CLI_SHA256"

echo
echo "Done. For tools/dev.sh and the Gradle build, use:"
echo "  export JAVA_HOME=$JAVA_HOME"
echo "  export ANDROID_HOME=$SDK"
