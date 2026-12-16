#!/usr/bin/env bash
set -euo pipefail

# Audit a compiled ZuluWx APK for v2/v3 signature validity and zero-telemetry merged-manifest invariants.
#
# Usage:
#   ./scripts/audit-apk.sh <path/to/app.apk> [--allow-debug-signature]

APK_PATH="${1:-}"
ALLOW_DEBUG="${2:-}"

if [ -z "$APK_PATH" ] || [ ! -f "$APK_PATH" ]; then
  echo "Usage: ./scripts/audit-apk.sh <path/to/app.apk> [--allow-debug-signature]" >&2
  exit 1
fi

SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK_DIR" ] || [ ! -d "$SDK_DIR" ]; then
  for CANDIDATE in \
    "/opt/homebrew/share/android-commandlinetools" \
    "$HOME/Library/Android/sdk" \
    "/usr/local/lib/android/sdk"; do
    if [ -d "$CANDIDATE" ]; then
      SDK_DIR="$CANDIDATE"
      break
    fi
  done
fi

if [ -z "$SDK_DIR" ] || [ ! -d "$SDK_DIR" ]; then
  echo "Error: Android SDK directory not found (set ANDROID_HOME)." >&2
  exit 1
fi

APKSIGNER="$(find -L "$SDK_DIR/build-tools" -name apksigner 2>/dev/null | sort -V | tail -n 1)"
APKANALYZER="$(find -L "$SDK_DIR/cmdline-tools" -name apkanalyzer 2>/dev/null | sort -V | tail -n 1)"

if [ -z "$APKSIGNER" ]; then
  echo "Error: apksigner not found under $SDK_DIR/build-tools" >&2
  exit 1
fi
if [ -z "$APKANALYZER" ]; then
  echo "Error: apkanalyzer not found under $SDK_DIR/cmdline-tools" >&2
  exit 1
fi

echo "1. Verifying cryptographic APK signature ($APK_PATH)..."
CERT_OUT="$("$APKSIGNER" verify --verbose --print-certs "$APK_PATH")"
echo "$CERT_OUT" | grep -E "Verified using v[23] scheme"

if [ "$ALLOW_DEBUG" != "--allow-debug-signature" ]; then
  if echo "$CERT_OUT" | grep -Fq "CN=Android Debug"; then
    echo "Error: Release APK is signed with an Android Debug certificate!" >&2
    exit 1
  fi
fi

echo "2. Auditing merged AndroidManifest.xml via apkanalyzer..."
MERGED_MANIFEST="$("$APKANALYZER" manifest print "$APK_PATH")"

echo "$MERGED_MANIFEST" | grep -Eq 'allowBackup="false"' || {
  echo "Privacy audit failed: android:allowBackup=\"false\" missing in compiled APK!" >&2
  exit 1
}

FORBIDDEN_ENTRIES=(
  "com.google.android.gms.permission.AD_ID"
  "android.permission.ACCESS_FINE_LOCATION"
  "android.permission.ACCESS_COARSE_LOCATION"
  "android.permission.ACCESS_BACKGROUND_LOCATION"
  "android.permission.READ_CONTACTS"
  "android.permission.READ_EXTERNAL_STORAGE"
  "android.permission.WRITE_EXTERNAL_STORAGE"
  "com.google.android.c2dm.permission.RECEIVE"
  "com.google.firebase.messaging.FirebaseMessagingService"
  "com.google.firebase.provider.FirebaseInitProvider"
  "com.google.android.datatransport.runtime.backends.TransportBackendDiscovery"
  "com.google.android.gms.measurement.AppMeasurementReceiver"
  "io.sentry.android"
)

for FORBIDDEN in "${FORBIDDEN_ENTRIES[@]}"; do
  if echo "$MERGED_MANIFEST" | grep -Fq "$FORBIDDEN"; then
    echo "Privacy audit failed: forbidden permission or component '$FORBIDDEN' detected in compiled APK!" >&2
    exit 1
  fi
done

echo "✓ APK passed signature verification and zero-telemetry merged-manifest audit."
