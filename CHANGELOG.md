# Changelog

All notable changes to **Subtitle Editor for Android** (Alpha) are documented in this file.

## v0.17.1
- Fixed Android ICU `PatternSyntaxException` crash in **Quality Check**, **TextTools**, and **Review Notes** (escaped `}` in regexes).

## v0.16
- Added **SEA-editor Fork** (`LazySano/SEA-editor`) as an update source alongside **Official** (`narutojawad/subtitle-editor-for-android`).
- Added release list in **About & Updates** so users can choose which release to download and install.

## v0.15
- Renamed app and project to **Subtitle Editor for Android**.
- Added in-app **Check for Updates** & **Download & Install APK** via GitHub Releases.
- Added **Alpha** notice and bug warning in About & README.

## v0.14
- Added **Play Current Line** (auto-pauses at cue end time), frame step (`-1f`/`+1f`), and playback speed (`25%`–`200%`).
- Added quick ASS tag buttons (`Top`, `Mid`, `Bot`, `Bold`, `Italic`) in the cue editor.

## v0.13
- Added long-press multi-select on cue cards (`Select All` / `Done`).
- Added **Apply to** scope selector (`All lines`, `Selected line(s)`, `From #N onward`) for editor tools.

## v0.12
- Added **`Tools ▾`** dropdown in the editor toolbar with all 23 Batch Convert operations.

## v0.11
- Added MKV **Audio Track** management (keep/disable, reorder, Default/Forced flags, Lang/Name).
- Added **Select All / Deselect All** buttons for Audio and Subtitles in the MKV Muxer.

## v0.10
- Added MKV **Subtitle Track** manager (keep/remove, reorder, Default/Forced, Lang/Name).

## v0.9
- Added **About** section with live app version and changelog history.
- Added **Unsaved Changes** confirmation dialog when switching subtitle files.

## v0.8
- Added **Autosave** (`<name>_autosave.<ext>` on every change) saved to `Documents/SubtitleEdit/` with one-tap restore in Settings.

## v0.6
- Fixed `.txt` extension being appended when saving `.ass`, `.srt`, or `.vtt` files.

## v0.5
- Defaulted new and sample subtitle files to `.ass` format.

## v0.4
- Added advanced **HSV / RGB / Hex** color picker in ASS Styles.

## v0.3
- Fixed Android ICU regex crash when saving/exporting.

## v0.2
- Fixed Storage Access Framework save crash (`openOutputStream`).

## v0.1
- Initial versioned alpha release (SRT/VTT/ASS editor, Aegisub Styles Manager, MKV extract/mux, app-private fonts folder, RTL writing, Batch Convert).
