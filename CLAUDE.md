# YSWS Queue (Android)

Android review-queue tracker for Hack Club YSWS programs, styled after the Caelestia desktop shell.
Kotlin + Jetpack Compose, minSdk 26, targetSdk 35. Public, open-source repo.

## Never commit
Site addresses, cookies, tokens, signing keys or their passwords, personal paths or email addresses. Site addresses are
entered by the user in the app (Settings → Sites) and stay on the device. Signing keys live only in Actions secrets and
with the maintainer.

## Layout
- `app/src/main/java/dev/ysws/queue/`
  - `Scrapers.kt` — the Ari scraper. No address is in the code: the user enters it in Settings → Sites;
    `Store.siteUrl` keeps it. Blank = skipped. Cookies come from the in-app WebView (`CookieManager`).
  - `Store.kt` — SharedPreferences: cached rows, site URLs, pings, per-program intervals, hidden YSWS, widget picks,
    palette, auto-update.
  - `RefreshWorker.kt` — WorkManager: 15-min periodic safety net + self-chaining one-off "tick" for intervals < 15 min;
    only fetches sites that are due; posts change notifications.
  - `MainActivity.kt` / `Theme.kt` — Caelestia-style UI: the shell's Material 3 scheme (`CaelestiaScheme`) or Material You
    (Settings → Appearance), Rubik, the shell's rounding/spacing/motion (`Tokens`). Tabs: Reviews, Logins, Settings
    (Settings → Sites / Appearance / Notifications / Homepage / Updates sub-pages).
  - `QueueWidget.kt` — three widgets: Programs (`QueueWidget`), Sites (`SitesWidget`), One YSWS (`SingleWidget`, picked in
    `WidgetConfigActivity.kt`); rows come from the `WidgetRows` RemoteViewsService. `WidgetColors` applies the palette.
  - `Updater.kt` — self-update via PackageInstaller from `releases/latest` of this repo.
- `.github/workflows/release.yml` — builds every push to `main` and every PR. A push to `main` publishes release
  `v<version.txt>` if that tag doesn't exist yet; otherwise it only builds. Pushes fail without the signing secrets;
  PRs without them (forks) build unsigned.
- `version.txt` — the app's version name. Bump it to ship, by the owner's rule:
  a good but small feature → `1.x+1.0`; a bug fix, a UI/UX tweak (e.g. restyling widgets) or other minor addition →
  `1.x.y+1`; a major leap → `x+1.0.0`. `Updater` compares release tags to the installed version name, so tags must stay
  `vMAJOR.MINOR.PATCH`. versionCode is minutes since 2020-01-01 at build time, so a newer build always installs over an older one.
- `CHANGELOG.md` — release notes, one `## <version>` section per release, written for the user (what changed, not how).
  CI publishes that section as the GitHub release notes and refuses to release a version without one.
- `scripts/setup-signing.sh` — puts a keystore into a repo's Actions secrets.
- `app/src/test/.../ScreenshotTest.kt` + `.github/workflows/screenshots.yml` — Paparazzi renders of the real screens with
  sample data, for the README (`docs/screenshots/`). Run the "README screenshots" workflow, download its artifact, copy in.

## Build locally
See README.md. Debug: `./gradlew assembleDebug`. Release: set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`, then `./gradlew assembleRelease`. Keep the same release key, or every install needs an uninstall
(and logins are lost).
