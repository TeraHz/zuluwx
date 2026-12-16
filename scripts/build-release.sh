#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$ROOT_DIR"

export DO_NOT_TRACK=1

echo "=== ZuluWx Production Release Build & Audit ==="

VERSION_NAME="$(grep '^VERSION_NAME=' version.properties | cut -d'=' -f2 | tr -d '[:space:]')"
VERSION_CODE="$(grep '^VERSION_CODE=' version.properties | cut -d'=' -f2 | tr -d '[:space:]')"

if [ -z "$VERSION_NAME" ] || [ -z "$VERSION_CODE" ]; then
  echo "Error: Could not read VERSION_NAME / VERSION_CODE from version.properties" >&2
  exit 1
fi
echo "Release Version: v${VERSION_NAME} (versionCode ${VERSION_CODE})"

if [ "${SKIP_PREBUILD_TESTS:-0}" != "1" ]; then
  echo "1. Running 3-timezone JUnit 5 + Robolectric test gate (UTC, America/Los_Angeles, Asia/Tokyo)..."
  for TZ_NAME in UTC America/Los_Angeles Asia/Tokyo; do
    echo "   -> TZ=${TZ_NAME}"
    TZ="$TZ_NAME" ./gradlew --no-scan :core:parser:test testDebugUnitTest "-Duser.timezone=${TZ_NAME}"
  done

  echo "2. Running Android lintRelease gate..."
  ./gradlew --no-scan lintRelease
fi

echo "3. Building signed release App Bundle (.aab) and universal APK (.apk)..."
./gradlew --no-daemon --no-scan bundleRelease assembleRelease

RAW_AAB="app/build/outputs/bundle/release/app-release.aab"
RAW_APK="app/build/outputs/apk/release/app-release.apk"

if [ ! -f "$RAW_AAB" ] || [ ! -f "$RAW_APK" ]; then
  echo "Error: Expected release outputs missing ($RAW_AAB / $RAW_APK)" >&2
  exit 1
fi

echo "4. Running apksigner + apkanalyzer zero-telemetry APK audit..."
./scripts/audit-apk.sh "$RAW_APK"

mkdir -p release-dist
OUT_AAB="release-dist/zuluwx-v${VERSION_NAME}.aab"
OUT_APK="release-dist/zuluwx-v${VERSION_NAME}-android.apk"
cp "$RAW_AAB" "$OUT_AAB"
cp "$RAW_APK" "$OUT_APK"

(
  cd release-dist
  shasum -a 256 "zuluwx-v${VERSION_NAME}-android.apk" "zuluwx-v${VERSION_NAME}.aab" > SHA256SUMS.txt
  cat SHA256SUMS.txt
)

echo "✓ Signed release artifacts ready in release-dist/"
