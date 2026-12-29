# YSWS Queue (Android)

Android review-queue tracker for Hack Club YSWS programs, ported from the desktop `ysws-reviews` script
(`~/.local/bin/ysws-reviews` + Caelestia's `ReviewsTab.qml`). Kotlin + Jetpack Compose, minSdk 26, targetSdk 35.

## Layout
- `app/src/main/java/dev/ysws/queue/`
  - `Scrapers.kt` — per-site scrapers (Ari, URI, Thesis, cont.d, Terra, Shipmas). No site addresses are in the code:
    the user enters each base URL (and Terra's API URL) in Settings → Sites; `Store.siteUrl` keeps them. Blank = skipped. Cookies come from the in-app WebView
    (`CookieManager`); Terra uses the `terra_auth_token` localStorage value saved by `LoginActivity`.
  - `Store.kt` — SharedPreferences: cached rows, pings, per-program intervals, hidden YSWS, widget picks, auto-update.
  - `RefreshWorker.kt` — WorkManager: 15-min periodic safety net + self-chaining one-off "tick" for intervals < 15 min;
    only fetches sites that are due; posts change notifications.
  - `MainActivity.kt` / `Theme.kt` — Caelestia-style UI (Material You colours, Rubik, grouped rows). Tabs: Reviews, Logins, Settings
    (Settings → Notifications / Homepage / Updates sub-pages).
  - `QueueWidget.kt` — three widgets: Programs (`QueueWidget`), Sites (`SitesWidget`), One YSWS (`SingleWidget`, picked in
    `WidgetConfigActivity.kt`); rows come from the `WidgetRows` RemoteViewsService.
  - `Updater.kt` — self-update via PackageInstaller from `releases/latest` of this repo (needs the repo to be public).
- `.github/workflows/release.yml` — builds on every push to `main`, tags `v1.0.<run_number + 100>` (= versionCode; +100 because the repo was recreated), publishes the APK.
  Pull requests only build. Fails if the signing secrets are missing.

## Build locally
Needs JDK 17+ and the Android SDK (platform 35). On Arch: `sudo pacman -S jdk17-openjdk` and install the SDK
(e.g. `android-sdk-cmdline-tools-latest` from AUR, then `sdkmanager "platforms;android-35" "build-tools;35.0.0"`).
Set `sdk.dir` in `local.properties`, then:
`P=$(cat ~/.config/ysws-queue/release.jks.password); KEYSTORE_FILE=~/.config/ysws-queue/release.jks KEYSTORE_PASSWORD=$P KEY_ALIAS=release KEY_PASSWORD=$P ./gradlew assembleRelease`
(The signing key is no longer in the repo; its only copy is `~/.config/ysws-queue/`, plus the Actions secrets.)

## Going public (as of 2026-12-29)
Done: signing key moved to Actions secrets + `~/.config/ysws-queue/`, purged from history; site URLs moved out of the code.
Before making the repo public, older commits still contain the site URLs: rewrite history to scrub them, or accept that.
After that, older installs can self-update once the repo is public; new installs need the URLs entered in Settings → Sites.

Keep the same signing key, or every install needs an uninstall (and logins are lost).
