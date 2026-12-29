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
  - `Updater.kt` — self-update from `releases/latest` of this repo via PackageInstaller (needs the repo to be public).
- `.github/workflows/release.yml` — builds on every push to `main`, tags `v1.0.<run_number>` (= versionCode), publishes the APK.

## Build locally
Needs JDK 17+ and the Android SDK (platform 35). On Arch: `sudo pacman -S jdk17-openjdk` and install the SDK
(e.g. `android-sdk-cmdline-tools-latest` from AUR, then `sdkmanager "platforms;android-35" "build-tools;35.0.0"`).
Set `sdk.dir` in `local.properties`, then:
`KEYSTORE_FILE=signing/release.jks KEYSTORE_PASSWORD=ysws-queue KEY_ALIAS=release KEY_PASSWORD=ysws-queue ./gradlew assembleRelease`

## Open work (as of v1.0.15)
Making the repo public so the app can update itself:
1. Run `./scripts/setup-signing.sh` (copies the existing key into Actions secrets, backs it up to `~/.config/ysws-queue/`). Not done yet.
2. Then delete `signing/release.jks` from the repo AND its whole history (e.g. `git filter-repo --path signing/release.jks --invert-paths`),
   force-push, and change the workflow's no-secrets fallback to fail instead of using the committed key.
3. Only then make the repo public. Never make it public while the key is in history.

Keep the same signing key, or every install needs an uninstall (and logins are lost).
