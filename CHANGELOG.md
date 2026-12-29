# Changelog

Each release's notes come from its section here (CI publishes `## <version.txt>` as the GitHub release notes).

## 1.3.2
- Widgets get the Caelestia look: the shell's colours, a tinted icon bubble, a round refresh button and rounder rows.
- Counts on widgets are coloured like the app's cards: pink when a queue is clear, the accent colour when work is waiting.
- Widgets follow Settings → Appearance: Caelestia colours, or wallpaper colours on Android 12+.

## 1.3.1
- Fixed: APKs from one build line wouldn't install over the other ("app not installed"). Version codes now come from the
  build time, so the newest build always installs.

## 1.3.0
- New Caelestia look: the desktop shell's colours by default, with wallpaper colours in Settings → Appearance.
- The shell's rounding, spacing and springy motion; rounded icons; a quick squish on tap.
- Queue cards laid out like the desktop Reviews tab: icon bubble, coloured site name, count on the right, outlined stage chips.

## 1.2.0
- Only Ari is offered; its address is entered in Settings → Sites instead of being built into the app.

## 1.1.0
- Version names now follow `version.txt`, and the app updates itself by comparing version names.
