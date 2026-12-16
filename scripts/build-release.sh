#!/usr/bin/env bash
set -euo pipefail

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$ROOT_DIR"

export DO_NOT_TRACK=1

TMP_KEYSTORE=""
cleanup() {
  unset BW_PASS BW_SESSION ZULUWX_KEYSTORE_PASSWORD ZULUWX_KEY_PASSWORD
  if [ -n "$TMP_KEYSTORE" ] && [ -f "$TMP_KEYSTORE" ]; then
    rm -fP "$TMP_KEYSTORE" 2>/dev/null || rm -f "$TMP_KEYSTORE"
  fi
  if command -v bw >/dev/null 2>&1; then
    bw lock </dev/null >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

echo "=== ZuluWx Production Release Build & Audit ==="

VERSION_NAME="$(grep '^VERSION_NAME=' version.properties | cut -d'=' -f2 | tr -d '[:space:]')"
VERSION_CODE="$(grep '^VERSION_CODE=' version.properties | cut -d'=' -f2 | tr -d '[:space:]')"

if [ -z "$VERSION_NAME" ] || [ -z "$VERSION_CODE" ]; then
  echo "Error: Could not read VERSION_NAME / VERSION_CODE from version.properties" >&2
  exit 1
fi
echo "Release Version: v${VERSION_NAME} (versionCode ${VERSION_CODE})"

# Materialize signing credentials ephemerally from Vaultwarden (authenticated via agent-vault.keychain-db)
KEYCHAIN_PATH="$HOME/Library/Keychains/agent-vault.keychain-db"
VAULT_ITEM_NAME="ZuluWx Android Release Signing"

if [ -z "${ZULUWX_KEYSTORE_PASSWORD:-}" ] && [ "$(uname -s)" = "Darwin" ] && [ -f "$KEYCHAIN_PATH" ] && command -v bw >/dev/null 2>&1; then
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

  umask 077
  TMP_KEYSTORE="$(mktemp "${TMPDIR:-/tmp}/zuluwx-ks.XXXXXX")"

  export BW_PASS="$(security find-generic-password -s bw_master_password -a dev@geodar.com -w "$KEYCHAIN_PATH")"
  export BW_SESSION="$(bw unlock --passwordenv BW_PASS --raw </dev/null)"
  unset BW_PASS

  ITEM_JSON="$(bw get item "$VAULT_ITEM_NAME" --session "$BW_SESSION" </dev/null)"
  bw lock </dev/null >/dev/null 2>&1 || true
  unset BW_SESSION

  export ZULUWX_KEY_ALIAS="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEY_ALIAS"))')"
  export ZULUWX_KEYSTORE_PASSWORD="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEYSTORE_PASSWORD"))')"
  export ZULUWX_KEY_PASSWORD="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEY_PASSWORD"))')"
  ITEM_JSON="$ITEM_JSON" python3 -c 'import base64,json,os,sys; d=json.loads(os.environ["ITEM_JSON"]); b64=next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEYSTORE_BASE64"); open(sys.argv[1],"wb").write(base64.b64decode(b64))' "$TMP_KEYSTORE"
  unset ITEM_JSON

  export ZULUWX_KEYSTORE_FILE="${ZULUWX_KEYSTORE_FILE:-$TMP_KEYSTORE}"
  echo "Loaded ephemeral signing credentials in-memory from Vaultwarden"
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
if [ -n "$TMP_KEYSTORE" ] && [ -f "$TMP_KEYSTORE" ]; then
  rm -fP "$TMP_KEYSTORE" 2>/dev/null || rm -f "$TMP_KEYSTORE"
  TMP_KEYSTORE=""
fi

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
