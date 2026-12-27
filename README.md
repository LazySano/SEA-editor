<p align="center"><img src="docs/sea-editor.svg" alt="SEA Editor" width="96"></p>
<h1 align="center">SEA Editor</h1>
<p align="center">A native <strong>Kotlin + Jetpack Compose</strong> Android subtitle editor inspired by <strong>Subtitle Edit</strong> and <strong>Aegisub</strong>, featuring native <code>libass</code> rendering, local <strong>Whisper</strong> speech transcription, an audio timing waveform, Aegisub-style tools, MKV extraction/muxing, and bilingual <strong>English / العربية</strong> support.</p>
<p align="center">Android 8.0+ · ASS, SRT &amp; VTT · English &amp; العربية</p>
<p align="center">
  <a href="https://github.com/narutojawad/SEA-Editor/releases"><strong>Download APK (Releases)</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/narutojawad/SEA-Editor/releases/tag/v1.0.0-beta.6">v1.0.0-beta.6</a> &nbsp; · &nbsp;
  <a href="README.ar.md">العربية</a>
</p>

> **Beta Pre-release Notice (`v1.0.0-beta.6`):** Currently in **beta** ahead of the `v1.00` stable release. Keep backups of your original subtitle and video files. [Changelog](CHANGELOG.md)

## Interface Tour

| Home & Recent Projects | Editor, `libass` Preview & Waveform | Arabic UI & RTL Editing |
| :---: | :---: | :---: |
| ![Home Workspace](docs/screenshots/sea-home.png) | ![Editor and Waveform](docs/screenshots/sea-editor.png) | ![Arabic UI](docs/screenshots/sea-arabic.png) |

| Tools Hub | Styles Manager | MKV Track Manager & Fonts | Settings & Updater |
| :---: | :---: | :---: | :---: |
| ![Tools Hub](docs/screenshots/sea-tools.png) | ![Styles Manager](docs/screenshots/styles-manager.png) | ![MKV Muxer](docs/screenshots/mkv-muxer.png) | ![Settings and Updater](docs/screenshots/sea-settings.png) |

The **Material 3 Expressive** interface organizes **Home**, **Editor**, **Tools**, **Library**, and **Settings** into a bottom bar on phones and a navigation rail on tablets, with **Custom Color Themes** (`Ocean`, `Emerald`, `Violet`, `Rose`, `Amber`, or any `Custom` hex/HSV color in Light or Dark mode) and **Display Scale (DPI)** (`70%`–`140%`). To switch languages, open **Settings → App language**.

## How to Subtitle an Episode

1. **Open a script.** Tap **Open** for an external `.ass`/`.srt`/`.vtt` file, **Open an MKV track** to extract built-in subtitles, or **New** to start from scratch. Open multiple scripts in **independent project tabs** with automatic session recovery, or resume from **Recent projects** (which lists both subtitle projects with linked videos and opened videos).
2. **Load the video.** Preview your edited script directly with native `libass` rendering, or toggle **Built-in MKV subtitles** to inspect embedded tracks. You can also **Transcribe video audio** locally using the bundled Whisper model.
3. **Time & typeset.** Scrub the **video time slider** for live preview, or tap the **left / right half of the video** to step `-1` / `+1` frame (`±42 ms`). Drag panel dividers to resize your workspace, and use the **Audio Waveform** trim handles or **Shift** to align selected cue(s) to the current video frame.
4. **Review & export.** Run **Quality check** to catch overlaps, CPS, or missing styles, then save as `.ass` (with `[Fonts]` & style metadata preserved), `.srt`, or `.vtt`.

## Features

| Section | What You Can Do |
| --- | --- |
| **Project Tabs, Recent & Cloud Backup** | Open multiple recoverable project tabs (supporting `Open with` and generic `BIN` providers), reopen subtitle projects or opened videos, access mirrored **Updates**, **Fonts**, and **Auto Backups** in `Downloads/SEA-Editor/`, and customize **Cloud Sync & Auto Backup** (in-app **Google Drive** / **OneDrive** OAuth 2.0 + PKCE, **WebDAV**, or manual local `.zip` — see [Cloud Backup Guide](docs/CLOUD_BACKUP_GUIDE.md)). |
| **`libass` Preview & Adaptive Workspace** | Draggable adaptive panel layout (saved separately for phone & tablet), dedicated **Craft Desks** (Typesetting, Timing, Karaoke, Styling, Lua), live-scrubbing video time slider, one-tap frame stepping (`-1f` / `+1f`), audio timing waveform, **Play Current Line**, **Loop**, speed (`25%`–`200%`), visual sync, and touch `\pos(x,y)` placement. |
| **Local Whisper Speech Transcription** | Transcribe video audio tracks locally without uploading audio using bundled `whisper-tiny`, with a timestamp-preserving 30-second preview. |
| **Aegisub Tools & `[Fonts]`** | Manage `.ttf` `[Fonts]` attachments (UU-encoded in `.ass` and saved/loaded in `Downloads/SEA-Editor/Fonts/`), **Shift Selection to Frame**, **Script Properties**, **Resample Resolution**, **Timing Post-Processor**, and **Toggle ASS Tags (`{\t}`)**. |
| **Extensions & Aegisub Lua Import (`API 1 & 2`)** | Import `.lua` or `.zip` macros (with built-in `karaskel`, `cleantags`, `utils`, `unicode`, and Android font metrics) or build [Extension / Studio packages](docs/extensions/STUDIO.md) to edit text/timing, ASS tags/styles, and approved media/OCR samples ([Automation guide](docs/extensions/AUTOMATION.md) · [Extension guide](docs/extensions/README.md) · [Compatibility](docs/extensions/COMPATIBILITY.md)). |
| **Styles, Themes, DPI & Color Picker** | Create, edit, copy, and delete `[V4+ Styles]` with an advanced color picker (HSV 2D canvas, Brightness, Hex, RGB, Alpha), customize Light/Dark themes with accent presets or any custom color, and adjust **Display scale (DPI)** (`70%`–`140%`) to resize the entire UI. |
| **Translation, RTL & Review** | Side-by-side **Translation Mode**, automatic and manual **RTL** support, Arabic punctuation/spacing cleanup, per-line review notes, glossary, and **Quality Check**. |
| **Batch Convert & MKV Muxer** | Process multiple files/folders with 23 automated tools, extract text tracks from `.mkv`/`MP4`, and mux video + audio + subtitles + fonts with track reordering, language/name editing, and Default/Forced flags. |
| **Updater, Alerts & What's New** | Check for updates inside **Settings** from **Main · Stable (`narutojawad`)** or **Nightly · Alpha (`LazySano/SEA-editor`)**, enable background release alerts, and browse offline interactive What's New cards; downloaded APKs are saved in `Downloads/SEA-Editor/Updates/` so they stay available if you need to uninstall first. |

## Compatibility & Notes

- **Media3 ExoPlayer** handles video/audio playback, **`ass-kt` (`libass`)** renders subtitles (using a temporary ASS conversion when previewing `.srt` or `.vtt`), and **`whisper.cpp`** (`whisper-tiny`) runs local speech transcription.
- Built-in MKV preview and extraction support text tracks (`ASS`/`SSA`, `SRT`, `WebVTT`), not bitmap tracks (`PGS`, `VobSub`).
- ASS `[Fonts]` attachments support `.ttf` fonts.

## Building from Source

```bash
git clone https://github.com/narutojawad/SEA-Editor.git
cd SEA-Editor
./scripts/prepare-speech.sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Contributors

- **Jawad** ([@narutojawad](https://github.com/narutojawad)) — Creator & Maintainer
- **Antigravity** (Google DeepMind AI) — Co-developer & Implementation Contributor
- **LazySano** ([@LazySano](https://github.com/LazySano)) — Contributor (native `libass` preview, audio timing waveform, local Whisper transcription, adaptive draggable workspace, project tabs, quality check, review notes, glossary, Arabic localization, and Material 3 Expressive UI)
