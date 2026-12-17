#!/usr/bin/env bash
# Builds WhatPass from source. No Gradle, no network.
#
# Prerequisites:
#   - JDK 17 (java, keytool; javac unless ECJ below is set)
#   - Android SDK build-tools (aapt2, d8, zipalign, apksigner) and a
#     platform android.jar (API 34 recommended)
# Point the script at them with JAVA_HOME and ANDROID_HOME, or override
# ANDROID_BUILD_TOOLS / ANDROID_JAR / ECJ directly. ECJ (Eclipse compiler
# jar) is optional; without it, javac from the JDK is used.
#
# Signing: if WHATPASS_KEYSTORE and WHATPASS_KEYSTORE_PASS_FILE point to
# the private release keystore and its password file, the APK is signed
# with it as
# WhatPass-v1.0.1.apk. That keystore is intentionally NOT in this
# repository. Without it, the script generates a throwaway debug key in
# out/ and produces WhatPass-v1.0.1-debug.apk instead: installable for
# testing, but it cannot update the official release.
set -euo pipefail
cd "$(dirname "$0")"

# --- Locate the JDK -------------------------------------------------------
if [ -n "${JAVA_HOME:-}" ]; then
  export JAVA_HOME
  PATH="$JAVA_HOME/bin:$PATH"
  export PATH
fi
command -v java >/dev/null 2>&1 || {
  echo "error: java not found. Install JDK 17 and set JAVA_HOME." >&2
  exit 1
}

# --- Locate Android build-tools and android.jar ---------------------------
pick_latest() { # newest subdirectory of $1, if any
  [ -d "$1" ] || return 0
  ls -1 "$1" 2>/dev/null | sort -V | tail -n 1
}
BT="${ANDROID_BUILD_TOOLS:-}"
if [ -z "$BT" ] && [ -n "${ANDROID_HOME:-}" ]; then
  v="$(pick_latest "$ANDROID_HOME/build-tools")"
  [ -n "$v" ] && BT="$ANDROID_HOME/build-tools/$v"
fi
[ -n "$BT" ] && [ -x "$BT/aapt2" ] || {
  echo "error: Android build-tools not found. Install them via the Android" >&2
  echo "SDK and set ANDROID_HOME (or ANDROID_BUILD_TOOLS to the folder" >&2
  echo "containing aapt2, d8, zipalign and apksigner)." >&2
  exit 1
}

ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ] && [ -n "${ANDROID_HOME:-}" ]; then
  v="$(pick_latest "$ANDROID_HOME/platforms")"
  [ -n "$v" ] && ANDROID_JAR="$ANDROID_HOME/platforms/$v/android.jar"
fi
[ -n "$ANDROID_JAR" ] && [ -f "$ANDROID_JAR" ] || {
  echo "error: android.jar not found. Install an Android platform (API 34" >&2
  echo "recommended) and set ANDROID_HOME (or ANDROID_JAR directly)." >&2
  exit 1
}

ECJ="${ECJ:-}"

KEYSTORE="${WHATPASS_KEYSTORE:-}"
KEYSTORE_PASS="${WHATPASS_KEYSTORE_PASS_FILE:-}"
PKG_PATH="src/io/github/johnpaulandersonsinaga/whatpass"

rm -rf out && mkdir -p out/classes

if [ -n "$ECJ" ] && [ -f "$ECJ" ]; then
  java -jar "$ECJ" -source 1.8 -target 1.8 -bootclasspath "$ANDROID_JAR" \
    -d out/classes "$PKG_PATH/MainActivity.java"
else
  command -v javac >/dev/null 2>&1 || {
    echo "error: neither ECJ nor javac found. Install a full JDK 17" >&2
    echo "(not a JRE) or set ECJ to an Eclipse compiler jar." >&2
    exit 1
  }
  javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
    -d out/classes "$PKG_PATH/MainActivity.java"
fi

"$BT/d8" --release --lib "$ANDROID_JAR" --min-api 26 \
  --output out/ out/classes/io/github/johnpaulandersonsinaga/whatpass/*.class

"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/unsigned.apk -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml -A assets \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 3 --version-name 1.0.1 \
  out/res.zip

(cd out && zip -q unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 out/unsigned.apk out/aligned.apk

if [ -f "$KEYSTORE" ] && [ -f "$KEYSTORE_PASS" ]; then
  OUT="WhatPass-v1.0.1.apk"
  "$BT/apksigner" sign --ks "$KEYSTORE" --ks-type PKCS12 --ks-key-alias whatpass-release \
    --ks-pass "file:$KEYSTORE_PASS" --key-pass "file:$KEYSTORE_PASS" \
    --out "$OUT" out/aligned.apk
else
  OUT="WhatPass-v1.0.1-debug.apk"
  echo "note: release keystore not found, signing with a throwaway debug key."
  echo "      $OUT is for testing only and cannot update the official release."
  command -v keytool >/dev/null 2>&1 || {
    echo "error: keytool not found. Install JDK 17 and set JAVA_HOME." >&2
    exit 1
  }
  keytool -genkeypair -keystore out/debug.keystore -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
  "$BT/apksigner" sign --ks out/debug.keystore --ks-key-alias androiddebugkey \
    --ks-pass pass:android --key-pass pass:android \
    --out "$OUT" out/aligned.apk
fi

"$BT/apksigner" verify --verbose --print-certs "$OUT"
"$BT/aapt2" dump badging "$OUT" | sed -n '1,8p'
ls -lh "$OUT"
