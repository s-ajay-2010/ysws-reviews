# YSWS Queue

An Android app that keeps an eye on your Hack Club YSWS review queues. It shows how many projects are waiting for review
in each program, split by review stage, pings you when a queue changes, and puts the counts on your home screen. It's
styled after the [Caelestia](https://github.com/caelestia-dots/shell) desktop shell.

<p align="center">
  <img src="docs/screenshots/reviews.png" width="32%" alt="Reviews tab with sample queues">
  <img src="docs/screenshots/notifications.png" width="32%" alt="Notification settings">
  <img src="docs/screenshots/settings.png" width="32%" alt="Settings">
</p>

<sub>Screens rendered from the app's own UI code with made-up sample queues.</sub>

## What it does

Reviewing for a YSWS program means checking the review site over and over to see whether anything new came in. YSWS
Queue does the checking in the background and tells you.

- **Reviews tab:** one card per program with its pending count, coloured by state: pink when the queue is clear, the
  accent colour when work is waiting, red when the site couldn't be reached. Stage chips show where the projects are
  (for example "Needs review" and "With builders"), and the big number at the top is everything waiting. Tap a card to
  open that program's queue in the app.
- **Notifications:** pick which programs ping you, whether on every change or only when a queue grows, and how often
  each one is checked (every 5 minutes to every 6 hours).
- **Widgets:** three home screen widgets: every program, one row per site, or a single program with its stages.
- **Logins:** you sign in to the review site once inside the app, and it reads your queues with that session. If the
  session expires, the card says so and keeps showing the last numbers, greyed out, until you sign in again.
- **Appearance:** the Caelestia colour scheme, or Material You colours from your wallpaper (Android 12+). Widgets follow it.
- **Updates:** the app installs new releases from this repo by itself. You confirm the first one; after that, Android
  12+ installs them silently.

It currently supports **Ari**. No site address is built into the app: you enter it yourself, and it stays on your phone.

<p align="center">
  <img src="docs/screenshots/reviews-states.png" width="32%" alt="Expired session, unreachable site and a clear queue">
  <img src="docs/screenshots/appearance.png" width="32%" alt="Appearance settings">
</p>

## How to use it

1. **Install:** download the latest `ysws-queue-*.apk` from [Releases](../../releases/latest) and open it on your
   phone (Android 8.0 or newer). Allow installing from your browser or file manager if Android asks.
2. **Add the site:** open **Settings → Sites** and enter the review site's address.
3. **Sign in:** on the **Logins** tab, tap the site and sign in as you normally would. The app keeps that session.
4. **Check your queues:** the **Reviews** tab fills in. Tap the round refresh button to check again at any time.
5. **Get pinged (optional):** in **Settings → Notifications**, turn on the programs you care about and set how often
   they're checked. Allow notifications when Android asks.
6. **Add a widget (optional):** long-press your home screen → Widgets → YSWS Queue.

Your sign-ins and the site address never leave your phone. The app only talks to the site you add, and to GitHub to
check for updates.

## Build it yourself

Needs JDK 17+ and the Android SDK (platform 35, build-tools 35). Put `sdk.dir=/path/to/android-sdk` in
`local.properties`, then:

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. A debug build can't install over a release build (they're signed with
different keys), so uninstall one before installing the other.

**Signed release builds** use a key you provide through environment variables:

```bash
KEYSTORE_FILE=/path/to/release.jks KEYSTORE_PASSWORD=... KEY_ALIAS=release KEY_PASSWORD=... ./gradlew assembleRelease
```

To make a key: `keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000`.
Keep it safe: Android only installs updates signed with the same key.

**Screenshots** in this README come from `app/src/test/java/dev/ysws/queue/ScreenshotTest.kt`:
`./gradlew recordPaparazziDebug` renders them into `app/src/test/snapshots/images/`.

## How it's built

Kotlin and Jetpack Compose, with no backend: everything runs on the phone.

| File | Does |
|---|---|
| `Scrapers.kt` | Reads the review site's pages with the session from the in-app browser |
| `RefreshWorker.kt` | Checks in the background (WorkManager), only the programs that are due, and sends the pings |
| `MainActivity.kt`, `Theme.kt` | The screens, and Caelestia's colours, rounding, spacing and springy motion |
| `QueueWidget.kt` | The three home screen widgets |
| `Updater.kt` | Self-update from this repo's GitHub releases |
| `Store.kt` | Settings, cached counts and the site address, on the phone |

## Releases (for maintainers and forks)

GitHub Actions (`.github/workflows/release.yml`) builds every push to `main` and every pull request. A push to `main`
publishes a release when `version.txt` names a version that hasn't been released yet; the release notes come from that
version's section in `CHANGELOG.md`.

CI signs with the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` repository secrets.
`scripts/setup-signing.sh owner/repo path/to/release.jks` sets them with the GitHub CLI. Pull requests from forks don't
get secrets, so they build an unsigned APK only to check that the change compiles.

## Contributing

Issues and pull requests are welcome. Please keep site addresses, cookies, tokens and keys out of commits and issues.
Version bumps follow: a new feature → minor (`1.x+1.0`); a fix or UI tweak → patch (`1.x.y+1`); a major change → major.
Add a `CHANGELOG.md` entry for anything user-visible.

## License

MIT (see `LICENSE`). The bundled Rubik font is under the SIL Open Font License (`licenses/Rubik-OFL.txt`).
