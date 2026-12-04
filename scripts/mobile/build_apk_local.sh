#!/usr/bin/env bash
# Build the Android APK on this Mac instead of in EAS's cloud queue.
#
# Same build as `eas build -p android --profile production` (mobile/eas.json): EAS
# fetches the Expo-managed signing key, so the APK is signed exactly like the
# cloud-built ones and installs over them as an update. EAS also raises the
# versionCode as usual. Set the app's version first (COMMANDS.md, "Android app").
#
# Needs, once (COMMANDS.md, "Android app — build locally"):
#   - the Android SDK in ~/Library/Android/sdk with its licences accepted;
#   - a JDK 17 or newer (the JDK 21 the website builds with is fine);
#   - `npx eas-cli login` done on this Mac.
# The first build downloads the NDK and Gradle's dependencies (several GB).
#
# Usage:  scripts/mobile/build_apk_local.sh
# Writes: mobile/out/common-root-<version>.apk, then prints its size and SHA-256.
set -euo pipefail

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "No Android SDK in $ANDROID_HOME — see COMMANDS.md, \"Android app — build locally\"." >&2
  exit 1
fi
if [ ! -d "$ANDROID_HOME/licenses" ]; then
  echo "The Android SDK licences are not accepted yet: run" >&2
  echo "  sdkmanager --sdk_root=\"$ANDROID_HOME\" --licenses" >&2
  exit 1
fi

cd "$(dirname "$0")/../../mobile"
version=$(node -p "require('./app.json').expo.version")
apk="out/common-root-$version.apk"
mkdir -p out
if [ -e "$apk" ]; then
  echo "$apk already exists: set the next version first, or move it aside." >&2
  exit 1
fi

npx eas-cli build -p android --profile production --local --non-interactive --output "$apk"

echo
echo "built:  $apk"
echo "bytes:  $(stat -f %z "$apk")"
echo "sha256: $(shasum -a 256 "$apk" | cut -d' ' -f1)"
