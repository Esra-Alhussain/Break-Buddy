#!/usr/bin/env bash
# Copies the natural-voice recordings made on the phone (debug build) into the app's assets,
# so they ship with the app. Run from the project folder with the phone connected:
#   bash tools/pull_voice.sh
set -e
ADB="${ADB:-/c/Android/Sdk/platform-tools/adb.exe}"
PKG=com.example.breakbuddy
OUT=app/src/main/assets/voice
mkdir -p "$OUT"
INDEX=$("$ADB" exec-out run-as $PKG cat files/voice/index.txt 2>/dev/null || true)
if [ -z "$INDEX" ]; then echo "No recordings on the phone yet."; exit 0; fi
touch "$OUT/lines.txt"
printf '%s\n' "$INDEX" | tr -d '\r' | while IFS=$'\t' read -r name text; do
  [ -z "$name" ] && continue
  "$ADB" exec-out run-as $PKG cat "files/voice/$name" > "$OUT/$name"
  grep -q "^$name" "$OUT/lines.txt" || printf '%s\t%s\n' "$name" "$text" >> "$OUT/lines.txt"
  echo "Copied: $text"
done
