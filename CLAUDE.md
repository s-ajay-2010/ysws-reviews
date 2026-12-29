# YSWS Queue (Android)

Android review-queue tracker for Hack Club YSWS programs, ported from the desktop `ysws-reviews` script
(`~/.local/bin/ysws-reviews` + Caelestia's `ReviewsTab.qml`). Kotlin + Jetpack Compose, minSdk 26, targetSdk 35.

## Layout
- `app/src/main/java/dev/ysws/queue/`
  - `Scrapers.kt` — the Ari scraper (the only site in this public repo; the full multi-site, hard-coded version lives in the
    private `s-ajay-2010/ysws-reviews-private`). No address is in the code: the user enters it in Settings → Sites;
    `Store.siteUrl` keeps it. Blank = skipped. Cookies come from the in-app WebView (`CookieManager`).
  - `Store.kt` — SharedPreferences: cached rows, pings, per-program intervals, hidden YSWS, widget picks, auto-update.
  - `RefreshWorker.kt` — WorkManager: 15-min periodic safety net + self-chaining one-off "tick" for intervals < 15 min;
    only fetches sites that are due; posts change notifications.
  - `MainActivity.kt` / `Theme.kt` — Caelestia-style UI: the desktop shell's scheme (`CaelestiaScheme`, from
    `~/.local/state/caelestia/scheme.json`) or Material You (Settings → Appearance), Rubik, the shell's rounding/spacing/motion
    (`Tokens`), queue cards like the desktop `ReviewsTab.qml`. Tabs: Reviews, Logins, Settings
    (Settings → Notifications / Homepage / Updates sub-pages).
  - `QueueWidget.kt` — three widgets: Programs (`QueueWidget`), Sites (`SitesWidget`), One YSWS (`SingleWidget`, picked in
    `WidgetConfigActivity.kt`); rows come from the `WidgetRows` RemoteViewsService.
  - `Updater.kt` — self-update via PackageInstaller from `releases/latest` of this repo (needs the repo to be public).
- `.github/workflows/release.yml` — builds every push to `main` and every PR. A push to `main` publishes release `v<version.txt>`
  if that tag doesn't exist yet; otherwise it only builds. Fails if the signing secrets are missing.
- `version.txt` — the app's version name. Bump it to ship, by the owner's rule:
  a good but small feature → `1.x+1.0`; a bug fix, a UI/UX tweak (e.g. restyling widgets) or other minor addition →
  `1.x.y+1`; a major leap → `x+1.0.0`.
- `CHANGELOG.md` — release notes, one `## <version>` section per release, written for the user (what changed, not how).
  CI publishes that section as the GitHub release notes and refuses to release a version without one. versionCode is minutes since 2020-01-01 at build time, so the
  newest build (public or private) always installs over the other.
  `Updater` compares release tags to the installed version name, so tags must stay `vMAJOR.MINOR.PATCH`.

## Build locally
Needs JDK 17+ and the Android SDK (platform 35). On Arch: `sudo pacman -S jdk17-openjdk` and install the SDK
(e.g. `android-sdk-cmdline-tools-latest` from AUR, then `sdkmanager "platforms;android-35" "build-tools;35.0.0"`).
Set `sdk.dir` in `local.properties`, then:
`P=$(cat ~/.config/ysws-queue/release.jks.password); KEYSTORE_FILE=~/.config/ysws-queue/release.jks KEYSTORE_PASSWORD=$P KEY_ALIAS=release KEY_PASSWORD=$P ./gradlew assembleRelease`
(The signing key is no longer in the repo; its only copy is `~/.config/ysws-queue/`, plus the Actions secrets.)

## Repo history (2026-12-29)
This repo was recreated from scrubbed history: the signing key and the site addresses are in no commit here.
The old repo is `s-ajay-2010/ysws-reviews-private` (still holds the key and addresses in old objects and releases: keep it private
or delete it). New installs, and installs updating to this version, need the site URLs entered once in Settings → Sites.

Keep the same signing key, or every install needs an uninstall (and logins are lost).
