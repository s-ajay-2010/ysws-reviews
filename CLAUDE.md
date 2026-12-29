# YSWS Queue (Android)

Android review-queue tracker for Hack Club YSWS programs, ported from the desktop `ysws-reviews` script
(`~/.local/bin/ysws-reviews` + Caelestia's `ReviewsTab.qml`). Kotlin + Jetpack Compose, minSdk 26, targetSdk 35.

## Layout
- `app/src/main/java/dev/ysws/queue/`
  - `Scrapers.kt` — per-site scrapers (Ari, URI, Thesis, cont.d, Terra, Shipmas). Cookies come from the in-app WebView
    (`CookieManager`); Terra uses the `terra_auth_token` localStorage value saved by `LoginActivity`.
  - `Store.kt` — SharedPreferences: cached rows, pings, per-program intervals, hidden YSWS, widget picks, auto-update.
  - `RefreshWorker.kt` — WorkManager: 15-min periodic safety net + self-chaining one-off "tick" for intervals < 15 min;
    only fetches sites that are due; posts change notifications.
  - `MainActivity.kt` / `Theme.kt` — Caelestia-style UI (Material You colours, Rubik, grouped rows). Tabs: Reviews, Logins, Settings
    (Settings → Notifications / Homepage / Updates sub-pages).
  - `QueueWidget.kt` — three widgets: Programs (`QueueWidget`), Sites (`SitesWidget`), One YSWS (`SingleWidget`, picked in
    `WidgetConfigActivity.kt`); rows come from the `WidgetRows` RemoteViewsService.
  - `Updater.kt` — self-update via PackageInstaller from `releases/latest` of the public, releases-only repo
    `s-ajay-2010/ysws-queue-releases` (this source repo stays private).
- `.github/workflows/release.yml` — builds on every push to `main`, tags `v1.0.<run_number>` (= versionCode), publishes the APK
  here and (when the `RELEASES_TOKEN` secret is set) to `s-ajay-2010/ysws-queue-releases`. Fails if the signing secrets are missing.

## Build locally
Needs JDK 17+ and the Android SDK (platform 35). On Arch: `sudo pacman -S jdk17-openjdk` and install the SDK
(e.g. `android-sdk-cmdline-tools-latest` from AUR, then `sdkmanager "platforms;android-35" "build-tools;35.0.0"`).
Set `sdk.dir` in `local.properties`, then:
`P=$(cat ~/.config/ysws-queue/release.jks.password); KEYSTORE_FILE=~/.config/ysws-queue/release.jks KEYSTORE_PASSWORD=$P KEY_ALIAS=release KEY_PASSWORD=$P ./gradlew assembleRelease`
(The signing key is no longer in the repo; its only copy is `~/.config/ysws-queue/`, plus the Actions secrets.)

## Self-update setup (as of 2026-12-29)
The source repo stays private (don't make it public). Done: signing key moved to Actions secrets + `~/.config/ysws-queue/`,
purged from history, workflow fallback now fails. Remaining:
1. Create the public repo `s-ajay-2010/ysws-queue-releases` with one commit on `main` (a README); it holds only releases.
2. Create a fine-grained PAT with Contents: read/write on that repo only, and save it as the `RELEASES_TOKEN` Actions secret here.
3. Push to `main`; install that build once by hand (older builds poll the private repo and get 404), after which it updates itself.

Keep the same signing key, or every install needs an uninstall (and logins are lost).
