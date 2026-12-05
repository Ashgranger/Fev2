#!/usr/bin/env bash
set -euo pipefail

# One-command helper for GitHub Codespaces to create fevro-browser-release.apk
# in the project root so you can right-click -> Download directly.

echo "==> Checking Java & Android SDK..."
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
export ANDROID_HOME="$SDK_ROOT"
export ANDROID_SDK_ROOT="$SDK_ROOT"

if [ ! -x "$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "==> Installing Android command-line tools into $SDK_ROOT..."
  mkdir -p "$SDK_ROOT/cmdline-tools"
  curl -fsSL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o /tmp/cmdline-tools.zip
  rm -rf /tmp/cmdline-tools-extract
  unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-tools-extract
  mv /tmp/cmdline-tools-extract/cmdline-tools "$SDK_ROOT/cmdline-tools/latest"
fi

SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
set +o pipefail
yes | "$SDKMANAGER" --sdk_root="$SDK_ROOT" --licenses >/dev/null 2>&1 || true
set -o pipefail
"$SDKMANAGER" --sdk_root="$SDK_ROOT" "platform-tools" "platforms;android-36" "build-tools;36.0.0" || true
"$SDKMANAGER" --sdk_root="$SDK_ROOT" "platforms;android-36.1" || true
"$SDKMANAGER" --sdk_root="$SDK_ROOT" "build-tools;36.1.0" || true

GRADLE_BIN="$(command -v gradle || true)"
if [ -z "$GRADLE_BIN" ]; then
  if [ ! -x "$HOME/.local/gradle-9.3.1/bin/gradle" ]; then
    echo "==> Downloading Gradle 9.3.1..."
    mkdir -p "$HOME/.local"
    curl -fsSL https://services.gradle.org/distributions/gradle-9.3.1-bin.zip -o /tmp/gradle-9.3.1.zip
    unzip -q -o /tmp/gradle-9.3.1.zip -d "$HOME/.local"
  fi
  GRADLE_BIN="$HOME/.local/gradle-9.3.1/bin/gradle"
fi

touch .env
if [ -f debug.keystore.base64 ] && [ ! -f debug.keystore ]; then
  base64 -d debug.keystore.base64 > debug.keystore
fi

KEYSTORE_PATH="${KEYSTORE_PATH:-$(pwd)/my-upload-key.jks}"
if [ -f "$KEYSTORE_PATH" ]; then
  if [ -z "${STORE_PASSWORD:-}" ] || [ -z "${KEY_PASSWORD:-}" ]; then
    echo "ERROR: Found existing keystore at $KEYSTORE_PATH."
    echo "Set STORE_PASSWORD and KEY_PASSWORD environment variables to sign updates with the same key."
    exit 1
  fi
  echo "==> Reusing existing release keystore at $KEYSTORE_PATH"
else
  if [ -z "${STORE_PASSWORD:-}" ] || [ -z "${KEY_PASSWORD:-}" ]; then
    echo "ERROR: No keystore found at $KEYSTORE_PATH."
    echo "Provide your existing keystore via KEYSTORE_PATH, or set STORE_PASSWORD and KEY_PASSWORD to generate a permanent one once and back it up."
    exit 1
  fi
  echo "==> Creating persistent release keystore at $KEYSTORE_PATH (BACK THIS FILE UP — required for all future updates!)"
  keytool -genkeypair -v \
    -keystore "$KEYSTORE_PATH" \
    -storetype PKCS12 \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -alias upload \
    -storepass "$STORE_PASSWORD" \
    -keypass "$KEY_PASSWORD" \
    -dname "CN=Fevro Browser, OU=Mobile, O=Fevro, C=US"
fi

echo "==> Building Fevro Browser Release APK..."
KEYSTORE_PATH="$KEYSTORE_PATH" \
STORE_PASSWORD="$STORE_PASSWORD" \
KEY_PASSWORD="$KEY_PASSWORD" \
"$GRADLE_BIN" :app:assembleRelease --no-daemon

cp app/build/outputs/apk/release/app-release.apk ./fevro-browser-release.apk

echo ""
echo "DONE! Right-click 'fevro-browser-release.apk' in the left explorer and click Download."
ls -lh ./fevro-browser-release.apk
