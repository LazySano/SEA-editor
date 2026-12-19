# Subtitle Editor for Android (SEA Editor)

> **Alpha Notice:** This tool is currently in **alpha** (`v0.17.0`) and under active development. It may contain bugs or incomplete features—please keep backups of important subtitle and video files.

A native Kotlin + Jetpack Compose Android subtitle editor inspired by **Subtitle Edit** and **Aegisub**.

## Preview

| Editor & Live Video Preview | Styles Manager | MKV Muxer (Tracks + Fonts) |
| :---: | :---: | :---: |
| ![Editor and Video Preview](docs/screenshots/editor-preview.png) | ![Styles Manager](docs/screenshots/styles-manager.png) | ![MKV Muxer](docs/screenshots/mkv-muxer.png) |

## Features
- **Formats**: Open, edit, and export `.ass`, `.srt`, and `.vtt` (defaults to `.ass`).
- **Aegisub-Style Styles Manager**: Multiple named `[V4+ Styles]` per script, per-line style assignment, and an **HSV/RGB/Hex** color picker.
- **Video Preview (Media3 ExoPlayer)**:
  - Live styled subtitle preview (alignment, scaled font size & margins, outline stroke, shadow, opaque box, and ASS override tags like `{\an8}`, `{\b1}`, `{\i1}`, `{\c&H...&}`, `{\pos(x,y)}`).
  - **Play Current Line** (auto-stops at cue end), frame step (`-1f`/`+1f`), playback speed (`25%`–`200%`), **Set Start** / **Set End**, and toggleable built-in MKV subtitles.
- **MKV Tools (Pure Kotlin)**:
  - Extract text subtitle tracks (`S_TEXT/UTF8`, `S_TEXT/ASS`, `S_TEXT/WEBVTT`) from `.mkv`.
  - Remux `.mkv` with Audio & Subtitle track management (keep/remove, reorder, Default/Forced, Lang/Name) and attached fonts.
- **App-Local Fonts Folder**: Import `.ttf` / `.otf` / `.ttc` fonts directly into the app's `fonts/` folder.
- **Translation Mode & RTL**: Side-by-side original + translation editing, RTL toggle & auto-detection.
- **Batch Convert & Editor Tools**: 23 batch/line tools (`Remove formatting tags`, `Fix common errors`, `Fix RTL`, `Split long lines`, `Change frame rate`, etc.) with `All` / `Selected` / `From #N onward` scope.
- **Autosave**: Automatic `<name>_autosave.<ext>` backups to `Documents/SubtitleEdit/`.

## Contributors
- **Jawad** ([@narutojawad](https://github.com/narutojawad)) — Creator & Maintainer with **Antigravity** (Google Deepmind AI) — Co-developer & Implementation Contributor
- SEA editor An application built upon the previous foundation, but with new features By **LazySano** ([@LazySano](https://github.com/LazySano))

