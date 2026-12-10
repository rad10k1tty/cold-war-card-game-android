#!/usr/bin/env bash
# Full build + verification pipeline. Requires JDK 17+ and an Android SDK (ANDROID_HOME or local.properties).
# Usage: ./scripts/build_all.sh            (unit tests, lint, debug + release APK, release AAB, packaging check)
#        WITH_DEVICE=1 ./scripts/build_all.sh   (also runs connectedDebugAndroidTest on an attached emulator/device)
set -euo pipefail
cd "$(dirname "$0")/.."

./gradlew --no-daemon clean \
  :engine:test :app:testDebugUnitTest \
  lint assembleDebug assembleRelease bundleRelease

./gradlew --no-daemon :app:verifyNoCardImages

if [[ "${WITH_DEVICE:-0}" == "1" ]]; then
  ./gradlew --no-daemon connectedDebugAndroidTest
fi

mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk dist/ColdWar-1.0.0-debug.apk
cp app/build/outputs/apk/release/app-release*.apk dist/ColdWar-1.0.0-release.apk
cp app/build/outputs/bundle/release/app-release.aab dist/ColdWar-1.0.0-release.aab

# Manifest identity check (aapt2 from build-tools)
AAPT2=$(ls -d "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -1 || true)
if [[ -n "$AAPT2" ]]; then
  "$AAPT2" dump badging dist/ColdWar-1.0.0-release.apk | grep -E "package:|sdkVersion|targetSdkVersion|application-label:" | tee dist/manifest_check.txt
fi
( cd dist && sha256sum *.apk *.aab > SHA256SUMS.txt )
echo "Artifacts in dist/:"; ls -la dist
