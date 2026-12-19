# Subtitle Editor for Android

> **Alpha Notice:** This tool is currently in **alpha** (`v0.17.0`) and under active development. It may contain bugs or incomplete features—please keep backups of important subtitle and video files.

A native Kotlin + Jetpack Compose Android subtitle editor inspired by **Subtitle Edit** and **Aegisub**.

## Preview

| Editor & Live Video Preview | Styles Manager | MKV Muxer (Tracks + Fonts) |
| :---: | :---: | :---: |
| ![Editor and Video Preview](docs/screenshots/editor-preview.png) | ![Styles Manager](docs/screenshots/styles-manager.png) | ![MKV Muxer](docs/screenshots/mkv-muxer.png) |

## Features
- **Formats**: Open, edit, and export `.ass`, `.srt`, and `.vtt` (defaults to `.ass`, preserving dialogue layers, speaker names, margins, effects, and karaoke tags).
- **Native `libass` Video Preview (Media3 ExoPlayer)**:
  - Hardware/native `libass` rendering for ASS dialogue, karaoke, embedded MKV ASS tracks, and attached fonts (with fallback basic preview).
  - **Play Current Line** (auto-stops at cue end), **Loop** playback, frame step (`-1f`/`+1f`), playback speed (`25%`–`200%`), **Set Start** / **Set End**, ASS positioning, and toggleable built-in MKV subtitles.
  - **Audio Timing Waveform** for visual timing adjustments.
- **Aegisub-Style Styles Manager**: Multiple named `[V4+ Styles]` per script, per-line style assignment, and an **HSV/RGB/Hex** color picker.
- **MKV Tools (Pure Kotlin)**:
  - Extract text subtitle tracks (`S_TEXT/UTF8`, `S_TEXT/ASS`, `S_TEXT/WEBVTT`) from `.mkv`.
  - Remux `.mkv` with **Audio & Subtitle** track management (keep/remove, reorder, Default/Forced flags, Lang/Name, Select/Deselect All) and attached fonts.
- **App-Local Fonts Folder**: Import `.ttf` / `.otf` / `.ttc` fonts directly into the app's `fonts/` folder.
- **Translation, Quality & Cleanup Tools**:
  - Side-by-side **Translation Mode**, **RTL** writing toggle & auto-detection, **Arabic cleanup**, **Review notes**, and **Glossary**.
  - **Quality Check** (timing errors, overlaps, blank/repeated lines, CPS, line length, missing styles).
  - **Batch Convert** & **Editor `Tools ▾`** (23 operations with `All` / `Selected` / `From #N onward` scope).
- **Autosave & Multi-Source Updater**:
  - Automatic `<name>_autosave.<ext>` backups to `Documents/SubtitleEdit/`.
  - In-app **Check for Updates** supporting both **Official (`narutojawad/subtitle-editor-for-android`)** and **SEA-editor Fork (`LazySano/SEA-editor`)** releases.

## Contributors
- **Jawad** ([@narutojawad](https://github.com/narutojawad)) — Creator & Maintainer
- **Antigravity** (Google Deepmind AI) — Co-developer & Implementation Contributor
- **LazySano** ([@LazySano](https://github.com/LazySano)) — Contributor (`libass` preview, audio timing waveform, cue looping, quality check, review notes, glossary, Arabic localization, and Material 3 Expressive UI)
