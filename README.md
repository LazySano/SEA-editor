<p align="center"><img src="docs/sea-editor.svg" alt="Subtitle Editor for Android" width="96"></p>
<h1 align="center">Subtitle Editor for Android</h1>
<p align="center">A native <strong>Kotlin + Jetpack Compose</strong> Android subtitle editor inspired by <strong>Subtitle Edit</strong> and <strong>Aegisub</strong>, featuring native <code>libass</code> rendering, an audio timing waveform, Aegisub-style tools, MKV extraction/muxing, and bilingual <strong>English / العربية</strong> support.</p>
<p align="center">Android 8.0+ · ASS, SRT &amp; VTT · English &amp; العربية</p>
<p align="center">
  <a href="https://github.com/narutojawad/subtitle-editor-for-android/releases/latest"><strong>Download Latest APK</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/narutojawad/subtitle-editor-for-android/releases/tag/v0.18.0">v0.18.0</a> &nbsp; · &nbsp;
  <a href="README.ar.md">العربية</a>
</p>

> **Alpha Notice (`v0.18.0`):** This app is currently in **alpha** and under active development. It may contain bugs or incomplete features—always keep backups of your original subtitle and video files. [Changelog](CHANGELOG.md)

## Interface Tour

| Home & Recent Projects | Editor, `libass` Preview & Waveform | Arabic UI & RTL Editing |
| :---: | :---: | :---: |
| ![Home Workspace](docs/screenshots/sea-home.png) | ![Editor and Waveform](docs/screenshots/sea-editor.png) | ![Arabic UI](docs/screenshots/sea-arabic.png) |

| Tools Hub | Styles Manager | MKV Track Manager & Fonts | Settings & Updater |
| :---: | :---: | :---: | :---: |
| ![Tools Hub](docs/screenshots/sea-tools.png) | ![Styles Manager](docs/screenshots/styles-manager.png) | ![MKV Muxer](docs/screenshots/mkv-muxer.png) | ![Settings and Updater](docs/screenshots/sea-settings.png) |

The **Material 3 Expressive** interface organizes **Home**, **Editor**, **Tools**, **Library**, and **Settings** into a bottom bar on phones and a navigation rail on tablets. To switch languages, open **Settings → App Language**.

## How to Subtitle an Episode

1. **Open a script.** Tap **Open** for an external `.ass`/`.srt`/`.vtt` file, **Open an MKV track** to extract built-in subtitles, or **New** to start from scratch. You can also resume anytime from **Recent projects**, which lists both subtitle projects (with linked video filenames) and opened videos.
2. **Load the video.** Preview your edited script directly with native `libass` rendering, or toggle **Built-in MKV subtitles** to inspect embedded tracks inside the video.
3. **Time & typeset.** Scrub the **video time slider** for live preview, or tap the **left / right half of the video** to step `-1` / `+1` frame (`±42 ms`). Use the **Audio Waveform** trim handles or **Shift** to align selected cue(s) to the current video frame.
4. **Review & export.** Run **Quality review** to catch overlaps, CPS, or missing styles, then save as `.ass` (with `[Fonts]` & style metadata preserved), `.srt`, or `.vtt`.

## Features

| Section | What You Can Do |
| --- | --- |
| **Recent Projects & Unified Storage** | Reopen subtitle projects (restoring linked videos and playback position) or standalone opened videos with star-pinning, and access mirrored **Updates**, **Fonts**, and **Auto Backups** in `Downloads/SEA-Editor/`. |
| **`libass` Preview & Video Timing** | Live-scrubbing video time slider, one-tap frame stepping on the video (left `-1f` / right `+1f`), audio timing waveform, **Play Current Line**, **Loop** mode, playback speed (`25%`–`200%`), visual sync, and touch `\pos(x,y)` placement. |
| **Aegisub Tools & `[Fonts]`** | Manage `.ttf` `[Fonts]` attachments (UU-encoded in `.ass` and saved/loaded in `Downloads/SEA-Editor/Fonts/`), **Shift Selection to Frame**, **Script Properties**, **Resample Resolution**, **Timing Post-Processor**, and **Toggle ASS Tags (`{\t}`)**. |
| **Styles & Color Picker** | Create, edit, copy, and delete `[V4+ Styles]` with an advanced color picker (HSV 2D canvas, Brightness, Hex, RGB, Alpha) and apply styles to one line or all lines. |
| **Translation, RTL & Review** | Side-by-side **Translation Mode**, automatic and manual **RTL** support, Arabic punctuation/spacing cleanup, per-line review notes, glossary, and **Quality Check**. |
| **Batch Convert & MKV Muxer** | Process multiple files/folders with 23 automated tools, extract text tracks from `.mkv`, and mux video + audio + subtitles + fonts with track reordering, language/name editing, and Default/Forced flags. |
| **Multi-Source Updater** | Check for updates inside **Settings** from **Main · Stable (`narutojawad`)** or **Nightly · Alpha (`LazySano/SEA-editor`)**; downloaded APKs are saved in `Downloads/SEA-Editor/Updates/` so they stay available if you need to uninstall first. |

## Compatibility & Notes

- **Media3 ExoPlayer** handles video/audio playback and **`ass-kt` (`libass`)** renders subtitles (using a temporary ASS conversion when previewing `.srt` or `.vtt`).
- Built-in MKV preview and extraction support text tracks (`ASS`/`SSA`, `SRT`, `WebVTT`), not bitmap tracks (`PGS`, `VobSub`).
- ASS `[Fonts]` attachments support `.ttf` fonts.

## Building from Source

```bash
git clone https://github.com/narutojawad/subtitle-editor-for-android.git
cd subtitle-editor-for-android
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## Contributors

- **Jawad** ([@narutojawad](https://github.com/narutojawad)) — Creator & Maintainer
- **Antigravity** (Google DeepMind AI) — Co-developer & Implementation Contributor
- **LazySano** ([@LazySano](https://github.com/LazySano)) — Contributor (native `libass` preview, audio timing waveform, cue looping, quality check, review notes, glossary, Arabic localization, and Material 3 Expressive UI)
