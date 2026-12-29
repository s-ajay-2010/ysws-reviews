#!/usr/bin/env bash
# One-time: put the app's release signing key into GitHub Actions secrets.
# Uses the repo's existing key (signing/release.jks) if it's still there, so updates keep installing over the app.
# Needs: gh (logged in: gh auth login). Run from the repo root.
set -euo pipefail
REPO="${1:-s-ajay-2010/ysws-reviews}"
cd "$(dirname "$0")/.."

if [ -f signing/release.jks ]; then
  KS=signing/release.jks; PASS=ysws-queue; ALIAS=release
  mkdir -p "$HOME/.config/ysws-queue"
  cp "$KS" "$HOME/.config/ysws-queue/release.jks"; printf '%s\n' "$PASS" > "$HOME/.config/ysws-queue/release.jks.password"
  chmod 600 "$HOME/.config/ysws-queue/release.jks"*
  echo "Backed up the key to ~/.config/ysws-queue/ (keep it: it's the only copy once it leaves the repo)."
else
  KS="$HOME/.config/ysws-queue/release.jks"; ALIAS=release
  [ -f "$KS" ] || { echo "No key found in signing/ or $KS"; exit 1; }
  PASS="$(cat "$KS.password")"
fi

base64 < "$KS" | tr -d '\n' | gh secret set KEYSTORE_BASE64 -R "$REPO"
printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD -R "$REPO"
printf '%s' "$PASS" | gh secret set KEY_PASSWORD -R "$REPO"
printf '%s' "$ALIAS" | gh secret set KEY_ALIAS -R "$REPO"
echo "Secrets set on $REPO."
