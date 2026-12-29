# YSWS Queue

Android tracker for your Hack Club YSWS review queues (Ari, URI, Thesis, cont.d, Terra, Shipmas), ported from the desktop `ysws-reviews` script.

- **Reviews**: pending count per program, split by stage. Tap a card to open the site.
- **Logins**: sign in to each site in-app once; scraping reuses those cookies (Terra: its localStorage token).
- **Pings**: pick which programs notify you when their queue changes (or only grows), and how often to check (15m–3h).

## Releases
GitHub Actions builds the APK on every push to `main` (or a `v*` tag) and publishes it as a release.

For stable signing (so updates install over the old app), run `scripts/setup-signing.sh` once (needs `gh` and a JDK), or add these repo secrets yourself:
`KEYSTORE_BASE64` (base64 of a .jks), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Without them each build uses a throwaway key and you must uninstall before updating.
