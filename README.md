# Subtitle Editor for Android

> **Alpha Notice:** This app is currently in **alpha** (`v0.18.0`) and under active development. It may contain bugs or incomplete features—always keep backups of your original subtitle and video files.

A native **Kotlin + Jetpack Compose** Android subtitle editor inspired by **Subtitle Edit** and **Aegisub**, featuring native `libass` rendering, an audio timing waveform, Aegisub-style style management, MKV extraction/muxing, and bilingual **English / العربية** support.

📥 **[Download Latest APK](https://github.com/narutojawad/subtitle-editor-for-android/releases/latest)** · 📋 **[Changelog](CHANGELOG.md)**

---

## Previews

### Workspaces & Editor
| Home & Recent Projects | Editor, `libass` Preview & Waveform | Arabic UI & RTL Editing |
| :---: | :---: | :---: |
| ![Home Workspace](docs/screenshots/sea-home.png) | ![Editor and Waveform](docs/screenshots/sea-editor.png) | ![Arabic UI](docs/screenshots/sea-arabic.png) |

### Tools, Styles & MKV Muxing
| Tools Hub | Styles Manager | MKV Track Manager & Fonts | Settings & Updater |
| :---: | :---: | :---: | :---: |
| ![Tools Hub](docs/screenshots/sea-tools.png) | ![Styles Manager](docs/screenshots/styles-manager.png) | ![MKV Muxer](docs/screenshots/mkv-muxer.png) | ![Settings and Updater](docs/screenshots/sea-settings.png) |

---

## Features & How They Work

### 1. Material 3 Workspaces & Bilingual UI
- **5-Tab Navigation**: Switch between **Home** (recent projects & quick start), **Editor**, **Tools**, **Library** (fonts & autosaves), and **Settings**.
- **Recent Projects & Opened Videos**: Home lists both subtitle projects (displaying linked video filenames and restoring the video + playback position) and standalone opened videos, with star-pinning to keep active projects at the top.
- **Bilingual Interface**: Full **English** and **العربية** UI with system/light/dark theme support.
- **Unsaved Changes Protection**: Prompts for confirmation before discarding unsaved edits when opening, creating, or switching files.

### 2. Subtitle Formats & Full ASS Support
- **Formats**: Open, edit, and export **`.ass`** (default), **`.srt`**, and **`.vtt`**.
- **ASS Metadata & `[Fonts]` Preservation**: Keeps dialogue layers, speaker/actor names, margins (`MarginL`/`MarginR`/`MarginV`), effects, karaoke tags, and UU-encoded `.ttf` `[Fonts]` attachments intact across open/save cycles.

### 3. Native `libass` Video Preview & Audio Timing
- **Native `libass` Rendering**: Powered by `ass-kt` (`libass`) alongside Media3 ExoPlayer—renders ASS styles, karaoke tags, embedded MKV ASS tracks, and attached fonts accurately on top of the video.
- **Audio Timing Waveform**: Visualizes audio peaks with draggable trim edges and snap controls so you can align cue start/end times to speech.
- **Video Time Slider & One-Tap Frame Stepping**:
  - **Live-Scrubbing Time Slider**: Scrub smoothly across the video timeline with total duration and live `libass` subtitle updates.
  - **One-Tap Frame Stepping**: Tap the left half of the video preview to step `-1` frame (`-42 ms`), or the right half to step `+1` frame (`+42 ms`).
- **Playback Controls**:
  - **Play Current Line**: Plays from the selected cue's start time and automatically pauses at its end time.
  - **Loop Mode**: Repeats the selected line continuously while you fine-tune its timing.
  - **Frame Step & Speed**: Step `-1f` / `+1f` (`±42 ms`), seek `-1s` / `+1s`, or change playback speed (`25%`–`200%`).
  - **Set Start / Set End / Shift to Frame**: Snap cue timestamps to the current video position, or **Shift** selected cue(s) so the first selected cue aligns to the current video frame while preserving durations and relative spacing.
  - **Built-in MKV Subtitles Toggle**: Show or hide the player's built-in subtitle layer to avoid overlapping with your edited script.
  - **Visual Sync & ASS Positioning**: Linearly sync timings between first/last cues, or position cues visually on the video frame (`\pos(x,y)`).

### 4. Aegisub Tools, Styles Manager & App Fonts
- **Styles Manager**: Create, edit, copy, and delete multiple named `[V4+ Styles]` (`Default`, `Sign`, `Title`, etc.), and assign any style to a specific line or all lines.
- **Attachments & Fonts Manager**: View embedded `.ttf` script attachments (`[Fonts]`), attach `.ttf` files or fonts from App Fonts, save attachments to `Downloads/SEA-Editor/Fonts/`, remove attachments, and see which script style fonts are missing locally.
- **Script Properties & Resample Resolution**: Edit `[Script Info]` (`Title`, `Original Script`, `PlayResX`/`PlayResY`, `WrapStyle`, `ScaledBorderAndShadow`), or proportionally resample style sizes, margins, outlines, shadows, and `\pos`/`\move`/`\fs` tags between resolutions (`720p`/`1080p`/`4K`).
- **Timing Post-Processor & Tag Toggle (`{\t}`)**: Apply lead-in, lead-out, and adjacent gap snapping without creating overlaps, and toggle hiding `{...}` override tags in the cue list for cleaner reading.
- **Advanced Color Picker**: Interactive **HSV 2D canvas + Brightness bar**, **Hex (`#RRGGBB`)**, **Red / Green / Blue (0–255)** inputs, and **Alpha** slider for Primary, Secondary, Outline, and Shadow colors.
- **App-Private & Public Fonts**: Import `.ttf`, `.otf`, and `.ttc` fonts directly into the app's own `fonts/` directory (mirrored to `Downloads/SEA-Editor/Fonts/` for `.ttf`/`.otf`/`.ttc`) so previews and muxed MKVs don't rely on Android system fonts.

### 5. MKV Extraction & Track Manager / Muxer (Pure Kotlin)
- **Extract from MKV**: Extracts text subtitle tracks (`S_TEXT/UTF8` → `.srt`, `S_TEXT/ASS`/`SSA` → `.ass`, `S_TEXT/WEBVTT` → `.vtt`, including zlib-compressed tracks) directly from `.mkv` files with a track picker.
- **Mux MKV (Tracks + Subs + Fonts)**:
  - Manage **both Audio and Subtitle tracks** already inside an `.mkv` (keep/disable, reorder ↑/↓, set **Default** and **Forced** flags, edit **Language** and **Track Name**, plus **Select All / Deselect All** for Audio and Subs).
  - Add your edited subtitle track and attach selected fonts from the app's `fonts/` folder as MKV `Attachments`.

### 6. Translation, RTL, Review & Quality Check
- **Translation Mode**: Load an **Original** reference script alongside your translation, jump to the next untranslated line, and copy original text with one tap.
- **Right-to-Left (RTL) Support**: Dedicated RTL writing toggle plus automatic RTL detection for Arabic/Hebrew text in the editor, cue list, and preview.
- **Arabic Cleanup, Review Notes & Glossary**: Normalize Arabic punctuation/spacing, track per-line review status/notes, and maintain a project glossary.
- **Quality Check**: Scans for timing errors, overlaps, blank/repeated lines, high CPS, long lines (CPL), unbalanced braces, and missing styles—tap any finding to jump straight to that line.

### 7. Batch Convert & 23 Line Tools
- **Batch Convert**: Queue multiple files or scan folders (with subfolder support), choose output format (`.ass`/`.srt`/`.vtt`), encoding (`UTF-8`, `UTF-8 with BOM`, `UTF-16 LE`, `ISO-8859-1`), and apply 23 automated fixes.
- **In-Editor `Tools ▾` & Multi-Select**: Long-press cue cards to multi-select lines and apply any of the 23 tools to **All lines**, **Selected line(s)**, or **From `#N` onward** (with full Undo/Redo).

### 8. Unified `SEA-Editor` Storage, Autosave & Multi-Source Updater
- **`Downloads/SEA-Editor/` Folder**: Automatically mirrors **Updates** (`Downloads/SEA-Editor/Updates/`), **Fonts** (`Downloads/SEA-Editor/Fonts/`), and **Auto Backups** (`Downloads/SEA-Editor/Auto Backups/`) into user-accessible storage so files are easy to locate and downloaded update APKs remain available even if you uninstall first to switch between Official and Fork builds.
- **Autosave**: Automatically writes `<name>_autosave.<ext>` on every edit to `Downloads/SEA-Editor/Auto Backups/` (or a custom folder) with one-tap restore.
- **Multi-Source Updater**: Check for updates inside **Settings** from either **Official (`narutojawad/subtitle-editor-for-android`)** or **SEA-editor Fork (`LazySano/SEA-editor`)**, and choose which release to download and install.

---

## Building from Source
```bash
git clone https://github.com/narutojawad/subtitle-editor-for-android.git
cd subtitle-editor-for-android
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

---

## Contributors
- **Jawad** ([@narutojawad](https://github.com/narutojawad)) — Creator & Maintainer
- **Antigravity** (Google Deepmind AI) — Co-developer & Implementation Contributor
- **LazySano** ([@LazySano](https://github.com/LazySano)) — Contributor (native `libass` preview, audio timing waveform, cue looping, quality check, review notes, glossary, Arabic localization, and Material 3 Expressive UI)
