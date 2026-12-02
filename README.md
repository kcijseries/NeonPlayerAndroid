# <img width="334" height="73" alt="NeonPlayer" src="https://github.com/user-attachments/assets/5e936b7c-0a23-48d3-ad33-761800277972" />

### Your music. Your world. Your frequency.

**NeonPlayer for Android** brings the futuristic, cyberpunk-inspired NeonPlayer experience to Android phones, tablets and foldables.

Built as a native Android application with **Kotlin, Jetpack Compose and AndroidX Media3**, NeonPlayer combines an immersive neon interface with music library browsing, advanced playback, synchronized lyrics and Android system integration.

This is the Android edition of the NeonPlayer project. It is a native Android implementation, not the Linux/Windows desktop application repackaged for mobile.

<sub>Android 13+ · Kotlin · Jetpack Compose · AndroidX Media3 · APK</sub>

<a href="https://youtube.com/shorts/BAyd_hUFUiw">
<CENTER><img width="569" height="909" alt="neonapk" src="https://github.com/user-attachments/assets/eb051aaf-eb48-46f0-b7d4-ea0b5eecc51b"  /> </CENTER><BR>
<strong>Click to watch a video preview on YouTube Shorts</strong>
</a>
---

## ☕ Support NeonPlayer

If you enjoy using NeonPlayer and would like to support its development, donations are always appreciated!

<p align="center">
  <a href="https://wise.com/pay/me/kevinc3941">
    <img width="270" height="330" alt="Donate via Wise" src="https://github.com/user-attachments/assets/db8d8463-23d9-4b9e-9ee6-fe184bc7eb60" />
  </a>
  <br/>
  <strong>Scan to donate or click the QR code to pay via Wise.</strong>
  <br/><br/>
  <a href="https://wise.com/pay/me/kevinc3941">
    <img src="https://img.shields.io/badge/Donate%20via-Wise-9FE870?style=for-the-badge&logo=wise&logoColor=163300" alt="Donate via Wise"/>
  </a>
</p>

---

## ✨ Features

### 🎨 Futuristic Interface

- Cyberpunk-inspired visual design.
- Neon cyan, magenta and purple visual accents.
- Artwork-focused music browsing.
- Dedicated Now Playing interface.
- Animated, real-time FFT spectrum visualization.
- Full-screen visualizer; the screen stays on while it is displayed.
- Custom typography and bundled interface font.
- Adaptive layouts for phones, tablets, landscape screens and foldables.

### 🎵 Music Library Management

Browse your Android music collection through familiar categories:

- **Folders** – Browse music by folder.
- **Artists** – Explore music organized by artist.
- **Albums** – Browse albums and their artwork.
- **Genres** – Browse music by genre.
- **Playlists** – Create and manage playlists.
- **Favorites** – Keep track of favorite tracks.
- **Recently Added** – Find music recently added to your library.
- **Search** – Search your music library.
- **Grid and List Views** – Choose how music is displayed.

The Android edition reads the device's music library through **MediaStore**. It does not use the desktop edition's manual folder-scanning and library-cache system.

### 🔊 Advanced Audio Playback

NeonPlayer is designed to provide smooth playback and practical control over your music:

- **Gapless Playback** – Native gapless playback when crossfade is off.
- **Crossfade** – Blend consecutive tracks with an overlapping equal-power fade.
- **Playback Queue** – Play next, add tracks, move tracks to the top, remove tracks and drag to reorder.
- **Save Queue as Playlist** – Save the current queue as a playlist.
- **Shuffle and Repeat** – Control playback order.
- **Seek Controls** – Navigate through individual tracks.
- **Volume Control** – Adjust the media volume in the app.
- **Session Restoration** – Resume the previous playback session.
- **Sleep Timer** – Set a playback timer, including an end-of-track option.

Crossfade settings: Off, 2, 4, 6, 8 or 10 seconds. When crossfade is off, NeonPlayer uses native gapless playback.

### 🎚️ Audio Processing

- **ReplayGain** – Track and album gain using supported ID3 TXXX, Vorbis and MP4 tags, with peak limiting.
- **System Equalizer** – Use the Android system equalizer with available presets.

Actual audio processing support can depend on the Android device, audio effects exposed by the system and the metadata available in the music files.

### 📊 Audio Visualization

Bring your music to life with real-time audio analysis:

- Real-time FFT spectrum visualization.
- Animated spectrum display in the player.
- Full-screen visualizer mode.

### 📝 Synchronized Lyrics

NeonPlayer supports timed and plain-text lyrics:

- **LRC Support** – Display time-synchronized `.lrc` lyrics.
- **Tap to Seek** – Tap a timed lyric line to seek to that position in the track.
- **Imported Lyrics** – Import a lyrics file for an individual track.
- **Lyrics Folder** – Choose a lyrics folder in Settings.
- **Automatic Matching** – Match lyric files by track filename or `Artist - Title.lrc`.
- **Embedded Lyrics** – Read lyrics embedded in supported audio-file tags.
- **Plain Text Lyrics** – Display lyrics that do not contain timestamps.

Lyrics availability depends on the file, its tags and the metadata exposed by Media3.

### 📱 Android Integration

NeonPlayer includes features that connect the player to the Android experience:

- **Now Playing Widget** – Album cover, track title, previous, play/pause and next controls; 4×1 and 4×2 layouts.
- **Quick Shuffle Widget** – Start a shuffle of the full library or favorites.
- **Recent Albums Widget** – Browse recently added albums and tap an album to play it.
- **App Shortcuts** – Long-press the app icon for Shuffle All, Shuffle Favorites and Resume.
- **Quick Settings Tile** – Play or pause from Android Quick Settings.
- **Android Auto / Bluetooth Car Kits** – Browse Albums, Artists, Playlists, Favorites and Recently Added through supported media browser interfaces.
- **Themed Icon** – Monochrome themed icon support on Android 13 and newer.

### 🌍 Multilingual Interface

NeonPlayer includes ten interface languages:

| Language | Native Name |
|---|---|
| English | English |
| German | Deutsch |
| Japanese | 日本語 |
| French | Français |
| Spanish | Español |
| Italian | Italiano |
| Korean | 한국어 |
| Russian | Русский |
| Polish | Polski |
| Simplified Chinese | 简体中文 |

### 📐 Phones, Tablets & Foldables

The interface adapts to available screen space:

- **Phones** – Header, bottom navigation and mini-player bar.
- **Tablets and wider screens** – Sidebar navigation and framed content.
- **Wide Now Playing layout** – Cover art alongside the queue and lyrics.
- **Foldables** – Tabletop layout when a device is half-open with a horizontal hinge.

---

## 📥 Download & Install

NeonPlayer Android APKs are built automatically using GitHub Actions.

### Download the latest successful build

1. Open the [NeonPlayer Android Actions page](https://github.com/kcijseries/NeonPlayerAndroid/actions).
2. Select the latest successful **Build APK** workflow run.
3. Scroll to the **Artifacts** section.
4. Download `NeonPlayer-apk` and extract the ZIP file.
5. Choose `app-release.apk` for normal installation, or `app-debug.apk` for debugging.
6. Transfer the APK to your Android device and open it to install.

Android may ask you to allow your file manager or browser to install unknown apps. Enable that permission for the app you used to open the APK, then retry the installation.

**Minimum requirement: Android 13 (API 33) or newer.**

> The current release build is signed with the project's debug keystore so it can be installed for testing. It is not signed with a permanent publishing key and should not be treated as a Play Store release.

---

## 🤖 Building from Source

### Requirements

- Android Studio (Ladybug or newer) or a compatible local Android build environment.
- JDK 17.
- Android SDK 34.
- Gradle 8.9 for the command-line workflow.

### 1. Clone the repository

```bash
git clone https://github.com/kcijseries/NeonPlayerAndroid.git
```

### 2. Enter the project directory

```bash
cd NeonPlayerAndroid
```

### 3. Build the APKs

With Gradle 8.9 and the Android SDK configured:

```bash
gradle assembleRelease assembleDebug --no-daemon
```

The APK files are generated here:

```text
app/build/outputs/apk/release/app-release.apk
app/build/outputs/apk/debug/app-debug.apk
```

The repository's GitHub Actions workflow performs this build automatically when changes are pushed to `main` or `master`. It can also be started manually from the **Actions** tab using **Build APK**.

### GitHub Actions artifacts

Each successful workflow run uploads an artifact named `NeonPlayer-apk`, containing the release and debug APKs.

---

## ⚠️ Known Limits & Notes

- The Android edition uses MediaStore rather than the desktop edition's manual library folder scanning and cache rebuild system.
- Gamepad support from the desktop edition is not ported to this Android version.
- The desktop edition's custom background-image feature is not ported.
- Material You dynamic colours are not used; the neon palette is part of the app's visual identity.
- Android Auto browse items currently do not provide album artwork because car apps cannot directly read the app's MediaStore artwork URIs.
- ReplayGain and embedded lyrics depend on the tags and metadata that Media3 exposes. Opus `R128_*` gain tags are not currently read.
- Crossfade uses a second short-lived player for the outgoing track. Gapless playback is used when crossfade is off, when a track is shorter than three times the fade duration, with repeat-one, or with the sleep timer's end-of-track option.
- On an empty music library, tapping a playback widget may briefly show an error rather than doing nothing.
- The bundled `neurofont.otf` (Neuromax) is not licensed under the SIL Open Font License. Check its FontSpace licence before redistributing the APK publicly.
- For public distribution, replace the debug signing configuration with your own protected release keystore.

---

## 🧩 Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin | Application code |
| Jetpack Compose | Native Android user interface |
| AndroidX Media3 / ExoPlayer | Audio playback and media sessions |
| AndroidX Glance | Home-screen widgets |
| AndroidX Window | Foldable and window-layout support |
| Android SDK 34 | Android platform build target |
| Gradle 8.9 | Build automation |

---

## 📁 Project Structure

| File / Directory | Description |
|---|---|
| `app/src/main/java/app/neonplayer/` | Main Android application source |
| `data/` | Music library and preferences |
| `playback/` | Playback service, audio controls and media integration |
| `lyrics/` | Lyrics loading and parsing |
| `ui/` | Compose screens, player interface and dialogs |
| `widget/` | Android home-screen widgets |
| `app/src/main/res/` | App resources, translations, icons and layouts |
| `tools/` | Translation and string-generation tools |
| `.github/workflows/build-apk.yml` | Automated GitHub Actions APK build |

---

## 🙏 Credits & Acknowledgements

NeonPlayer Android is built with the following open-source technologies:

- [Kotlin](https://kotlinlang.org/)
- [Jetpack Compose](https://developer.android.com/compose)
- [AndroidX Media3](https://developer.android.com/media/media3)
- [AndroidX Glance](https://developer.android.com/develop/ui/compose/glance)
- [AndroidX Window](https://developer.android.com/jetpack/androidx/releases/window)

The Android edition continues the NeonPlayer visual identity and project direction. The desktop edition for Linux and Windows remains in the [original NeonPlayer repository](https://github.com/kcijseries/NeonPlayer).

### Font

The Android project includes **Neuromax** by UICreative. It is not licensed under the SIL Open Font License; review the applicable FontSpace licence before redistributing builds containing the font.

---

## 🐛 Bug Reports & Feature Requests

Found a bug or have an idea for improving NeonPlayer Android?

Please use the [GitHub Issues](https://github.com/kcijseries/NeonPlayerAndroid/issues) section of this repository.

When reporting a bug, please include:

- Your Android device model.
- Android version.
- NeonPlayer version.
- Steps to reproduce the problem.
- Relevant error messages or logs.
- Screenshots where applicable.

---

## 📜 License

The project license is currently to be determined.

Third-party libraries and bundled resources remain subject to their respective licences. See the relevant project and resource documentation for details.

---

## 💜 About NeonPlayer

NeonPlayer was created with one goal in mind:

**Make listening to your music collection feel like an experience.**

Combining futuristic visual design, a powerful playback engine and practical music-library features, NeonPlayer brings a distinctive cyberpunk atmosphere to everyday music listening—now on Android.

Forget the ordinary.

**Enter the Neon.**
