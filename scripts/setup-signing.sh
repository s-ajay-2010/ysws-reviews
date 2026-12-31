#!/usr/bin/env bash
# Put a release signing key into a repo's GitHub Actions secrets, so CI can sign releases.
# Usage: scripts/setup-signing.sh [owner/repo] [keystore]
#   keystore defaults to ~/.config/ysws-queue/release.jks; its password is read from "<keystore>.password",
#   or asked for if that file doesn't exist. The key alias defaults to "release" (override with KEY_ALIAS=...).
# Needs: gh (logged in: gh auth login).
# To make a new key: keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
set -euo pipefail
REPO="${1:-$(gh repo view --json nameWithOwner -q .nameWithOwner)}"
KS="${2:-$HOME/.config/ysws-queue/release.jks}"
ALIAS="${KEY_ALIAS:-release}"

[ -f "$KS" ] || { echo "No keystore at $KS"; exit 1; }
if [ -f "$KS.password" ]; then PASS="$(cat "$KS.password")"
else read -rsp "Keystore password: " PASS; echo; fi

base64 < "$KS" | tr -d '\n' | gh secret set KEYSTORE_BASE64 -R "$REPO"
printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD -R "$REPO"
printf '%s' "$PASS" | gh secret set KEY_PASSWORD -R "$REPO"
printf '%s' "$ALIAS" | gh secret set KEY_ALIAS -R "$REPO"
echo "Secrets set on $REPO."
