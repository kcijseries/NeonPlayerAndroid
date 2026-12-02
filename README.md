# NeonPlayer for Android (native rewrite of NeonPlayer 2.1.0)

Kotlin + Jetpack Compose + Media3 + Glance. **minSdk 33 (Android 13+)**, phones, tablets and foldables.

> **Status: written but not yet compiled or run.** It was produced in an environment with no Android SDK or
> network, so expect a few compile errors and visual glitches on the first build. Please send them back.

## Getting an APK

**Option 1 - no installs (GitHub Actions):** push this folder to a new GitHub repo, open *Actions -> Build APK -> Run
workflow*, then download the `NeonPlayer-apk` artifact (`app-release.apk`, signed with the debug key so it installs).

**Option 2 - Android Studio (Ladybug or newer):** *File -> Open* this folder, let it sync, then *Build -> Build
Bundle(s) / APK(s) -> Build APK(s)*. Or on the command line (JDK 17, Android SDK 34 installed):

    gradle assembleRelease      # first time: `gradle wrapper --gradle-version 8.9` if you want ./gradlew
    # -> app/build/outputs/apk/release/app-release.apk

Install: `adb install app-release.apk`, or copy it to the device and open it (allow "install unknown apps").

## Features

**Library & player** - Folders / Artists / Albums / Genres / Playlists / Favorites / Recently Added (read from
MediaStore), grid/list, live search, queue (play next, add, move to top, remove, **drag to reorder**, save as playlist),
shuffle/repeat, sleep timer (incl. end of track), resume last session, 10 languages (reused from `i18n.py`),
UI font size, neon theme with the real-FFT spectrum (tap it for a **full-screen visualizer**, screen stays on).

**Audio** - **Crossfade** (Off/2-10 s, overlapping equal-power fade; Off = native gapless), **ReplayGain**
(track/album, from ID3 TXXX / Vorbis / MP4 tags, peak-limited), system **Equalizer** with presets, in-app
**volume slider** (media stream).

**Lyrics** - time-synced `.lrc` (tap a line to seek) or plain text. Sources, in order: file imported for the track,
a **lyrics folder** you choose in Settings (matched by file name or "Artist - Title.lrc"), lyrics embedded in the
file's tags.

**Everywhere else** - Home-screen **widgets**: *Now playing* (cover, title, prev/play/next; 4x1 and 4x2 sizes),
*Quick shuffle* (library / favorites), *Recent albums* (tap to play). **App shortcuts** (long-press the icon:
Shuffle all, Shuffle favorites, Resume). **Quick Settings tile** (play/pause). **Android Auto / Bluetooth car kits**
browse tree (Albums, Artists, Playlists, Favorites, Recently added). **Themed (monochrome) icon** for Android 13+.

**Screens** - phones (<600 dp): header + bottom navigation + mini bar; tablets/landscape (>=600 dp): sidebar +
framed content, queue dock from 900 dp; Now Playing has side-by-side cover + queue/lyrics on wide screens, and a
**tabletop layout** (media above, controls below) when a foldable is half-open with a horizontal hinge.

## Known limits / things to test on a device

* Widgets start the playback service as a foreground service from a tap; on a device with nothing to play (empty
  library) this can show a brief error instead of doing nothing.
* Android Auto: browse items carry no artwork (car apps cannot read MediaStore URIs). To test sideloaded builds use
  the Desktop Head Unit and enable *Unknown sources* in Android Auto developer settings.
* ReplayGain / embedded lyrics depend on tags Media3 exposes; Opus `R128_*` gain tags are not read.
* Crossfade uses a second short-lived player for the outgoing track; gapless is used when it is off, when the track
  is shorter than 3x the fade, with repeat-one, or with sleep timer "end of track".
* Not ported: gamepad, custom background image, manual library folder / cache rebuild (MediaStore replaces them),
  Material You dynamic colours (the neon palette is the identity of the app).
* `neurofont.otf` (Neuromax) is **not** OFL-licensed (see the original README). Fine for your own build; check
  its FontSpace licence before distributing the APK publicly.
* To regenerate translations after editing `tools/gen_strings.py`: `python3 tools/gen_strings.py`.
* The release build is signed with the debug keystore for convenience. Use your own keystore before publishing.
