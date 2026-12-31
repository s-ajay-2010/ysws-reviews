# YSWS Queue

An Android app that tracks your Hack Club YSWS review queues: how many projects are waiting, split by review stage,
with notifications when a queue changes and home screen widgets. It's styled after the
[Caelestia](https://github.com/caelestia-dots/shell) desktop shell.

Currently it supports **Ari**. You enter the site's address in the app; none is built in.

## Features
- **Reviews**: pending count per program, split by stage. Tap a card to open the site.
- **Logins**: sign in once inside the app; the app reads your queues using that session's cookies.
- **Notifications**: choose which programs notify you when their queue changes (or only grows), and how often to check.
- **Widgets**: every program, one row per site, or a single program with its stages.
- **Appearance**: Caelestia colours, or Material You colours from your wallpaper (Android 12+).
- **Updates**: installs new releases from this repo by itself (you confirm the first one).

## Install
Download the latest APK from [Releases](../../releases/latest) and open it on your phone (Android 8.0+).
Then go to Settings → Sites, enter the site's address, and sign in on the Logins tab.

Your sign-ins and site addresses stay on your phone. The app only talks to the sites you add and to GitHub (to check for updates).

## Build
Needs JDK 17+ and the Android SDK (platform 35, build-tools 35). Put `sdk.dir=/path/to/android-sdk` in `local.properties`, then:

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. A debug build can't install over a release build (different signing
key), so uninstall one before installing the other.

### Signed release builds
Release builds are signed with a key you provide through environment variables:

```bash
KEYSTORE_FILE=/path/to/release.jks KEYSTORE_PASSWORD=... KEY_ALIAS=release KEY_PASSWORD=... ./gradlew assembleRelease
```

To make a key: `keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000`.
Keep it safe: Android only installs updates signed with the same key.

## Releases (for maintainers and forks)
GitHub Actions (`.github/workflows/release.yml`) builds every push to `main` and every pull request.
A push to `main` publishes a release when `version.txt` names a version that hasn't been released yet; the release notes
come from that version's section in `CHANGELOG.md`.

CI signs with the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` repository secrets.
`scripts/setup-signing.sh owner/repo path/to/release.jks` sets them with the GitHub CLI.
Pull requests from forks don't get secrets, so they build an unsigned APK only to check that the change compiles.

## Contributing
Issues and pull requests are welcome. Please keep site addresses, cookies, tokens and keys out of commits and issues.
Version bumps follow: a new feature → minor (`1.x+1.0`); a fix or UI tweak → patch (`1.x.y+1`); a major change → major.
Add a `CHANGELOG.md` entry for anything user-visible.

## License
MIT (see `LICENSE`). The bundled Rubik font is under the SIL Open Font License (`licenses/Rubik-OFL.txt`).
