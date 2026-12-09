#!/usr/bin/env bash
# Creates a release keystore OUTSIDE the repository and prepares the
# values needed for GitHub Secrets. Run it once on your Ubuntu machine.
# Requires keytool: sudo apt install openjdk-17-jre-headless
set -euo pipefail

OUT_DIR="${HOME}/kurdshare-keystore"
KEYSTORE="${OUT_DIR}/kurdshare-release.jks"
B64_FILE="${OUT_DIR}/KEYSTORE_BASE64.txt"

command -v keytool >/dev/null || { echo "keytool not found. Run: sudo apt install openjdk-17-jre-headless"; exit 1; }
[ -e "$KEYSTORE" ] && { echo "Keystore already exists: $KEYSTORE (refusing to overwrite)"; exit 1; }

mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

read -rp "Key alias [kurdshare]: " ALIAS
ALIAS="${ALIAS:-kurdshare}"
read -rsp "Choose a password (min 6 chars): " PASS; echo
read -rsp "Repeat the password: " PASS2; echo
[ "$PASS" = "$PASS2" ] || { echo "Passwords do not match."; exit 1; }

keytool -genkeypair -v -keystore "$KEYSTORE" -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=Kurd-Share, O=Kurd-Share, C=IQ"

base64 -w0 "$KEYSTORE" > "$B64_FILE"
chmod 600 "$KEYSTORE" "$B64_FILE"

echo
echo "Done. Back up ${KEYSTORE} in TWO safe places (if you lose it, you cannot ship updates)."
echo "Now add these 4 repository secrets in GitHub (Settings > Secrets and variables > Actions):"
echo "  KEYSTORE_BASE64   = contents of ${B64_FILE}"
echo "  KEYSTORE_PASSWORD = the password you chose"
echo "  KEY_ALIAS         = ${ALIAS}"
echo "  KEY_PASSWORD      = the same password"
