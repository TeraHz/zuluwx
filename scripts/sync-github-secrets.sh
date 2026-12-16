#!/usr/bin/env bash
set -euo pipefail

# Syncs ZuluWx release signing secrets from ~/Library/Keychains/agent-vault.keychain-db
# directly into GitHub Actions repository secrets for TeraHz/zuluwx using `gh` CLI.

export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"

REPO="${1:-TeraHz/zuluwx}"
KEYCHAIN_PATH="$HOME/Library/Keychains/agent-vault.keychain-db"
KEYSTORE_PATH="$HOME/.config/zuluwx/zuluwx-release.keystore"

if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) not installed. Install with: brew install gh && gh auth login" >&2
  exit 1
fi

if [ ! -f "$KEYSTORE_PATH" ]; then
  echo "Error: Keystore missing at $KEYSTORE_PATH" >&2
  exit 1
fi

ALIAS="$(security find-generic-password -s zuluwx_key_alias -a zuluwx -w "$KEYCHAIN_PATH")"
STORE_PW="$(security find-generic-password -s zuluwx_keystore_password -a zuluwx -w "$KEYCHAIN_PATH")"
B64="$(base64 < "$KEYSTORE_PATH" | tr -d '\r\n')"

printf '%s' "$B64" | gh secret set ZULUWX_KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$STORE_PW" | gh secret set ZULUWX_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set ZULUWX_KEY_ALIAS --repo "$REPO"
printf '%s' "$STORE_PW" | gh secret set ZULUWX_KEY_PASSWORD --repo "$REPO"

unset STORE_PW B64
echo "✓ Synced ZULUWX_KEYSTORE_* Actions secrets to $REPO."
