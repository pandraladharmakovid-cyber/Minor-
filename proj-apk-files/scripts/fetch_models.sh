#!/usr/bin/env bash
# Optional recovery only. This project bundle already contains the model.
set -euo pipefail
DEST="$(dirname "$0")/../app/src/main/assets/models/nsfw_model.tflite"
EXPECTED="eb3b446a6a8c1a73998a76011b97cfc67bc01084c63ee195c774e71344a66442"
URL="https://raw.githubusercontent.com/devzwy/TensorflowLite-NSFW-Android/master/app/src/main/assets/nsfw.tflite"
mkdir -p "$(dirname "$DEST")"
TMP=$(mktemp "${DEST}.tmp.XXXXXX")
trap 'rm -f "$TMP"' EXIT
curl -fSL --max-time 180 "$URL" -o "$TMP"
echo "$EXPECTED  $TMP" | sha256sum -c -
mv "$TMP" "$DEST"
echo "Model restored and checksum verified. License and model accuracy still require review."
