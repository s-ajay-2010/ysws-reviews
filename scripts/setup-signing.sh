#!/usr/bin/env bash
# One-time: create a release keystore and store it as GitHub Actions secrets for stable APK signing.
# Needs: keytool (any JDK), gh (logged in: gh auth login). Run from anywhere.
set -euo pipefail
REPO="${1:-s-ajay-2010/ysws-reviews}"
KS="${KS:-$HOME/.config/ysws-queue/release.jks}"
ALIAS=release

mkdir -p "$(dirname "$KS")"
if [ -f "$KS" ]; then
  echo "Using existing $KS"
  read -rsp "Its password: " PASS; echo
else
  PASS="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"
  keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias "$ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=YSWS Queue" >/dev/null
  printf '%s\n' "$PASS" > "$KS.password"; chmod 600 "$KS" "$KS.password"
  echo "Created $KS (password in $KS.password). Back both up: lose them and updates need a reinstall."
fi

base64 < "$KS" | tr -d '\n' | gh secret set KEYSTORE_BASE64 -R "$REPO"
printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD -R "$REPO"
printf '%s' "$PASS" | gh secret set KEY_PASSWORD -R "$REPO"
printf '%s' "$ALIAS" | gh secret set KEY_ALIAS -R "$REPO"
echo "Secrets set on $REPO. Push to main (or: gh workflow run release.yml -R $REPO) to build a stably signed APK."
