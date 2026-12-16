#!/usr/bin/env bash
set -euo pipefail

# Syncs ZuluWx release signing secrets from Vaultwarden ("ZuluWx Android Release Signing",
# authenticated via bw_master_password in ~/Library/Keychains/agent-vault.keychain-db)
# directly into GitHub Actions repository secrets for TeraHz/zuluwx using `gh` CLI.

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"

REPO="${1:-TeraHz/zuluwx}"
KEYCHAIN_PATH="$HOME/Library/Keychains/agent-vault.keychain-db"
VAULT_ITEM_NAME="ZuluWx Android Release Signing"

cleanup() {
  unset BW_PASS BW_SESSION ITEM_JSON STORE_PW KEY_PW B64 ALIAS
  if command -v bw >/dev/null 2>&1; then
    bw lock </dev/null >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) not installed. Install with: brew install gh && gh auth login" >&2
  exit 1
fi
if ! command -v bw >/dev/null 2>&1; then
  echo "Error: Bitwarden CLI (bw) not installed. Install with: brew install bitwarden-cli" >&2
  exit 1
fi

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

export BW_PASS="$(security find-generic-password -s bw_master_password -a dev@geodar.com -w "$KEYCHAIN_PATH")"
export BW_SESSION="$(bw unlock --passwordenv BW_PASS --raw </dev/null)"
unset BW_PASS

ITEM_JSON="$(bw get item "$VAULT_ITEM_NAME" --session "$BW_SESSION" </dev/null)"
bw lock </dev/null >/dev/null 2>&1 || true
unset BW_SESSION

ALIAS="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEY_ALIAS"))')"
STORE_PW="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEYSTORE_PASSWORD"))')"
KEY_PW="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEY_PASSWORD"))')"
B64="$(ITEM_JSON="$ITEM_JSON" python3 -c 'import json,os; d=json.loads(os.environ["ITEM_JSON"]); print(next(f["value"] for f in d["fields"] if f["name"]=="ZULUWX_KEYSTORE_BASE64").strip())')"
unset ITEM_JSON

printf '%s' "$B64" | gh secret set ZULUWX_KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$STORE_PW" | gh secret set ZULUWX_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set ZULUWX_KEY_ALIAS --repo "$REPO"
printf '%s' "$KEY_PW" | gh secret set ZULUWX_KEY_PASSWORD --repo "$REPO"

unset STORE_PW KEY_PW B64 ALIAS
echo "✓ Synced ZULUWX_KEYSTORE_* Actions secrets from Vaultwarden to $REPO."
