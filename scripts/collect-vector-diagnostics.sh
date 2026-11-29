#!/usr/bin/env bash
set -euo pipefail

APP_ID="com.aistudio.cumlauncher.vkmqrx"
OUT_DIR="${1:-artifacts/vector-diagnostics-$(date +%Y%m%d-%H%M%S)}"

if ! command -v adb >/dev/null 2>&1; then
  echo "adb is required. Install Android Platform Tools and put adb on PATH." >&2
  exit 1
fi

if ! adb get-state >/dev/null 2>&1; then
  echo "No authorized Android device is available through adb." >&2
  echo "Connect the phone, enable USB debugging, authorize this computer, then retry." >&2
  exit 1
fi

mkdir -p "$OUT_DIR"
SERIAL="$(adb get-serialno 2>/dev/null || true)"

{
  echo "Captured: $(date -Iseconds 2>/dev/null || date)"
  echo "ADB serial: $SERIAL"
  echo
  for key in \
    ro.product.manufacturer \
    ro.product.model \
    ro.product.device \
    ro.build.version.release \
    ro.build.version.sdk \
    ro.build.version.security_patch \
    ro.build.display.id \
    ro.build.fingerprint; do
    printf '%s=' "$key"
    adb shell getprop "$key" | tr -d '\r'
  done
} > "$OUT_DIR/device-facts.txt"

adb shell dumpsys package "$APP_ID" > "$OUT_DIR/cum-package.txt" 2>&1 || true
adb shell pm path "$APP_ID" > "$OUT_DIR/cum-apk-paths.txt" 2>&1 || true
adb logcat -b all -d -v threadtime > "$OUT_DIR/logcat-full.txt" 2>&1 || true
grep -Ei 'CuM-Vector|VectorBridgeClient|XposedServiceHelper|XposedService|libxposed|LSPosed|Vector' \
  "$OUT_DIR/logcat-full.txt" > "$OUT_DIR/logcat-vector-filtered.txt" || true

cat > "$OUT_DIR/README.txt" <<EOF
CuM / Vector diagnostic bundle
==============================
Device facts: device-facts.txt
CuM package metadata: cum-package.txt
Installed APK paths: cum-apk-paths.txt
Full logcat: logcat-full.txt
Filtered logcat index: logcat-vector-filtered.txt

The bundle does not include Vector Manager's private database or exported
manager diagnostics. Export those from Vector Manager separately when needed.
Review the files for personal information before sharing them publicly.
EOF

echo "Vector diagnostics saved to: $OUT_DIR"
