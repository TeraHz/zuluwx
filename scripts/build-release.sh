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

# Automatically load signing credentials in-memory from macOS agent-vault.keychain-db when not provided via env
KEYCHAIN_PATH="$HOME/Library/Keychains/agent-vault.keychain-db"
DEFAULT_KEYSTORE="$HOME/.config/zuluwx/zuluwx-release.keystore"

if [ -z "${ZULUWX_KEYSTORE_PASSWORD:-}" ] && [ "$(uname -s)" = "Darwin" ] && [ -f "$KEYCHAIN_PATH" ]; then
  IS_UNLOCKED="$(swift -e '
    import Foundation
    import Security
    var kc: SecKeychain?
    let path = ("~/Library/Keychains/agent-vault.keychain-db" as NSString).expandingTildeInPath
    if SecKeychainOpen(path, &kc) == errSecSuccess, let kc = kc {
        var status: SecKeychainStatus = 0
        if SecKeychainGetStatus(kc, &status) == errSecSuccess &&
           (status & SecKeychainStatus(kSecUnlockStateStatus)) != 0 {
            print("true")
        }
    }
  ' 2>/dev/null || true)"

  if [ "$IS_UNLOCKED" != "true" ]; then
    echo "Error: ~/Library/Keychains/agent-vault.keychain-db is locked." >&2
    echo "Unlock it first with: security unlock-keychain ~/Library/Keychains/agent-vault.keychain-db" >&2
    exit 1
  fi

  export ZULUWX_KEYSTORE_FILE="${ZULUWX_KEYSTORE_FILE:-$DEFAULT_KEYSTORE}"
  export ZULUWX_KEY_ALIAS="$(security find-generic-password -s zuluwx_key_alias -a zuluwx -w "$KEYCHAIN_PATH")"
  export ZULUWX_KEYSTORE_PASSWORD="$(security find-generic-password -s zuluwx_keystore_password -a zuluwx -w "$KEYCHAIN_PATH")"
  export ZULUWX_KEY_PASSWORD="$ZULUWX_KEYSTORE_PASSWORD"
  echo "Loaded signing credentials in-memory from agent-vault.keychain-db"
fi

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

unset ZULUWX_KEYSTORE_PASSWORD ZULUWX_KEY_PASSWORD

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
