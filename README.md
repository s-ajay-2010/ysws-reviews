# YSWS Queue

Android tracker for your Hack Club YSWS review queues (Ari, URI, Thesis, cont.d, Terra, Shipmas), ported from the desktop `ysws-reviews` script.

- **Reviews**: pending count per program, split by stage. Tap a card to open the site.
- **Logins**: sign in to each site in-app once; scraping reuses those cookies (Terra: its localStorage token).
- **Pings**: pick which programs notify you when their queue changes (or only grows), and how often to check (15m–3h).

## Releases
GitHub Actions builds the APK on every push to `main` (or a `v*` tag) and publishes it as a release.

Releases are signed with the fixed key in `signing/release.jks` (this repo is private), so each new APK installs over the old one and keeps your logins.
To use your own key instead, set the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` secrets (or run `scripts/setup-signing.sh`).
