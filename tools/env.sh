#!/usr/bin/env bash
# env.sh — source this to get the pinned tool locations.
#   source tools/env.sh
# Exports JAVA_HOME, ANDROID_HOME, MORPHE_CLI_JAR and MORPHE_MPP defaults.
# Override TOOLS_DIR to use a different install root (see tools/bootstrap.sh).

TOOLS_DIR="${TOOLS_DIR:-$HOME/.local/share/morphe-tools}"

: "${JAVA_HOME:=$TOOLS_DIR/jdk}"
# Temurin's macOS tarball nests the JDK one level deeper:
[ -x "$JAVA_HOME/Contents/Home/bin/java" ] && JAVA_HOME="$JAVA_HOME/Contents/Home"
: "${ANDROID_HOME:=$TOOLS_DIR/android-sdk}"
export JAVA_HOME ANDROID_HOME

MORPHE_CLI_JAR="${MORPHE_CLI_JAR:-$(ls "$TOOLS_DIR"/morphe-cli/morphe-desktop-*-all.jar 2>/dev/null | sort -V | tail -1)}"
MORPHE_MPP="${MORPHE_MPP:-$(ls -t patches/build/libs/patches-*.mpp 2>/dev/null | head -1)}"
