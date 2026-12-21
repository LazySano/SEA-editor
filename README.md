<p align="center"><img src="docs/sea-editor.svg" alt="SEA Editor" width="96"></p>
<h1 align="center">SEA Editor</h1>
<p align="center">Edit, translate and time subtitles on Android. Preview styled dialogue and karaoke with libass.</p>
<p align="center"><strong>Android 8.0+</strong> · ASS / SRT / VTT · Arabic &amp; English · Material 3 Expressive</p>
<p align="center">
  <a href="https://github.com/LazySano/SEA-editor/releases/download/v0.21.0-alpha.1/SEA-editor.apk"><strong>Download APK · v0.21.0-alpha.1</strong></a> &nbsp; · &nbsp;
  <a href="README.ar.md"><strong>الدليل بالعربية</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/LazySano/SEA-editor/releases">All releases</a>
</p>

> **Alpha release.** Keep a backup of your original files. [Release notes](docs/releases/v0.21.0-alpha.1.md) · [APK checksum](https://github.com/LazySano/SEA-editor/releases/download/v0.21.0-alpha.1/SHA256SUMS)

## Aegisub macro import · API 2 on main

[Illustrated Lua import and Studio developer guide](docs/extensions/STUDIO.md)

Pick a .lua file in Extensions, review access and try a command on one cue. Automation 4 compatibility is partial. Studio packages can also edit ASS tags and styles and use approved video and audio samples.

<p><img width="30%" src="docs/extensions/images/lua-install.png" alt="lua-install"> <img width="30%" src="docs/extensions/images/lua-form.png" alt="lua-form"> <img width="30%" src="docs/extensions/images/lua-diff.png" alt="lua-diff"></p>

## Extensions · API 1 on main

[Build and install an extension with screenshots](docs/extensions/README.md) · [Compatibility policy](docs/extensions/COMPATIBILITY.md)

Edit text and timing or generate ASS layers with libass preview and one-step undo. Screenshots show a local emulator test.

<p><img width="30%" src="docs/extensions/images/controls.png" alt="controls"> <img width="30%" src="docs/extensions/images/preview.png" alt="preview"> <img width="30%" src="docs/extensions/images/applied.png" alt="applied"></p>

## Inside SEA Editor

| Home | Editor | Tools | Settings |
| :---: | :---: | :---: | :---: |
| ![English home screen with recent projects](docs/screenshots/sea-home.png) | ![Arabic subtitle editor with timing controls](docs/screenshots/sea-editor.png) | ![Translation, timing and review tools](docs/screenshots/sea-tools.png) | ![Arabic language and appearance settings](docs/screenshots/sea-settings.png) |

The new **Material 3 Expressive** interface puts projects, editing, tools, the font and style library, and settings within reach. Use bottom navigation on phones or a side rail on wider screens. Choose Arabic, English or the system language, and light, dark or system appearance.

## Start with an episode

1. **Open a subtitle file** from Home, or choose **Open an MKV track** to extract an embedded text track for editing. Start with **New** to write your own.
2. **Load the video** in the editor. For a separate ASS script, use the editor track. To preview embedded subtitles instead, enable built-in subtitles and select the track.
3. **Select a line** and tap **Waveform**. Drag an edge to adjust its timing, drag the middle to move it, or tap to seek. Use **Loop** and **Play Current Line** to check the result.
4. **Review and save**. Check timing and reading speed under **Tools → Quality review**, then export a copy in ASS, SRT or VTT.

## Features

**Project tabs and session recovery** · Open a subtitle track from the current video or a file from your file manager. Switch between tabs and restore your session on launch. [Project guide](docs/releases/v0.21.0-alpha.1.md)

**Customize layout** · Reorder and resize panels from the editor menu. On wide screens drag the divider to adjust column widths. [Layout guide](docs/releases/v0.20.0-alpha.1.md)

**Offline speech transcription** · Open a video → editor menu → Transcribe video audio. Select a track, language and 30-second preview or full video. [Usage and limitations](docs/releases/v0.19.0-alpha.1.md)

**New in 0.18** · ASS font attachments and script properties, resolution resampling, timing adjustments, tag visibility, video scrubbing and recent videos. [Release details](docs/releases/v0.18.0-alpha.1.md)

| Workspace | What you can do |
| --- | --- |
| **Projects** | Pin recent files, restore autosaves and resume a linked video and line when file access persists. |
| **Timing** | Zoom the audio waveform, snap to nearby changes in audio level, see available keyframes, step through video, change playback speed and sync timings. |
| **ASS preview** | Render styles, layers, karaoke and animation tags with libass. Position static lines by touch and preview supported MKV font attachments. |
| **Translation** | Match source lines by timing, edit right-to-left text, consult a glossary and reuse matching translations from the current document. |
| **Text tools** | Preview regex or whole-word replacements. Remove Arabic diacritics or kashida and convert punctuation. Apply batch tools to selected lines or entire files. |
| **Review** | Track local notes and line status. Check overlaps, gaps, durations, empty lines, reading speed, line length and missing styles. |
| **Library and MKV** | Manage named ASS styles, import TTF, OTF and TTC fonts, extract subtitle tracks and remux audio, subtitles and fonts. |
| **Settings** | Choose language and appearance, adjust autosave and reading-speed warnings, view release notes offline and check for updates. |

### Playback and compatibility

SEA Editor uses **Kotlin**, **Jetpack Compose**, **Media3** for video and audio, and **libass** for all subtitle previews. SRT and VTT use temporary ASS scripts during preview.

- Embedded preview supports text tracks in MKV. Bitmap subtitles such as PGS and VobSub are unsupported.
- Audio decoding depends on the device. The timing strip stays usable when waveform decoding fails. Waveform windows are limited to 60 seconds.
- Attached fonts for preview are limited to 12 MiB per font and 24 MiB total. Review notes and statuses stay on the device.

[Changelog](CHANGELOG.md) · [Report a problem](https://github.com/LazySano/SEA-editor/issues)

## Credits

**[LazySano](https://github.com/LazySano)** develops SEA Editor, a fork of **[Subtitle Editor for Android](https://github.com/narutojawad/subtitle-editor-for-android)** by **[Jawad](https://github.com/narutojawad)**. The original project credits **Antigravity** (Google DeepMind) for co-development and implementation. Inspired by Subtitle Edit and Aegisub.

### Building with speech recognition

Run `bash scripts/prepare-speech.sh` before Gradle on Linux (or pass `test` with FFmpeg installed for the emulator fixture). This fetches pinned [whisper.cpp](https://github.com/ggml-org/whisper.cpp/tree/a8d002cfd879315632a579e73f0148d06959de36) and the checksum-verified [multilingual Tiny model](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-tiny-q5_1.bin). Both MIT notices are bundled in the APK.
