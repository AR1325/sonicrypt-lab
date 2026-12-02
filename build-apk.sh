#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
cd "$ROOT"
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -s "$APK" ]; then
  echo "ERROR: Gradle terminó, pero no apareció el APK esperado: $APK" >&2
  exit 1
fi
printf '\nAPK listo: %s\n' "$APK"
