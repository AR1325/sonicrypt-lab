#!/usr/bin/env sh
# Small project-local Gradle bootstrapper. It downloads Gradle only if not cached.
set -eu
VERSION="9.8.1"
EXPECTED_SHA256="dce76f55f8e251a3a1f130eb120f30b3d271de2b76c9b0729d316b5a1b6dc01f"
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/sonicrypt-bootstrap"
DIST="$BASE/gradle-$VERSION"
ZIP="$BASE/gradle-$VERSION-bin.zip"
if [ ! -x "$DIST/bin/gradle" ]; then
  mkdir -p "$BASE"
  if [ ! -f "$ZIP" ]; then
    if command -v curl >/dev/null 2>&1; then
      curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ZIP"
    elif command -v wget >/dev/null 2>&1; then
      wget "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -O "$ZIP"
    else
      echo "Necesitas curl o wget para descargar Gradle $VERSION." >&2
      exit 1
    fi
  fi
  if command -v sha256sum >/dev/null 2>&1; then
    printf '%s  %s\n' "$EXPECTED_SHA256" "$ZIP" | sha256sum -c - >/dev/null || { rm -f "$ZIP"; echo "La verificación SHA-256 de Gradle falló." >&2; exit 1; }
  elif command -v shasum >/dev/null 2>&1; then
    ACTUAL_SHA256=$(shasum -a 256 "$ZIP" | awk '{print $1}')
    [ "$ACTUAL_SHA256" = "$EXPECTED_SHA256" ] || { rm -f "$ZIP"; echo "La verificación SHA-256 de Gradle falló." >&2; exit 1; }
  else
    echo "Necesitas sha256sum o shasum para verificar la descarga de Gradle." >&2
    exit 1
  fi
  command -v unzip >/dev/null 2>&1 || { echo "Necesitas unzip." >&2; exit 1; }
  unzip -q -o "$ZIP" -d "$BASE"
fi
exec "$DIST/bin/gradle" "$@"
