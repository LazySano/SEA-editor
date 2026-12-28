<p align="center"><img src="docs/sea-editor.svg" alt="SEA Editor" width="88"></p>
<h1 align="center">SEA Editor</h1>
<p align="center"><strong>Subtitle editing, timing and karaoke on Android</strong><br>Android 8.0+ · ASS / SRT / VTT · libass · Material 3 Expressive</p>
<p align="center">
  <a href="https://github.com/LazySano/SEA-editor/releases/download/v0.26.0-alpha.1/SEA-editor.apk"><strong>Download APK · v0.26.0-alpha.1</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/LazySano/SEA-editor/releases/tag/v0.26.0-alpha.1">Release notes</a> &nbsp; · &nbsp;
  <a href="https://github.com/LazySano/SEA-editor/releases/download/v0.26.0-alpha.1/SHA256SUMS">SHA-256</a> &nbsp; · &nbsp;
  <a href="README.ar.md">العربية</a>
</p>

[What’s new](#new) · [First project](#start) · [Aegisub macros](#lua) · [Editor tools](#workspace) · [Limits](#limits) · [Developers](#develop)

Open a subtitle file or extract a text track from MKV. Edit alongside video, drag cue boundaries on the waveform and preview styled text with libass. Switch between projects without closing the editor.

<p align="center"><a href="docs/screenshots/sea-home.png"><img width="30%" src="docs/screenshots/sea-home.png" alt="Home and recent projects"></a> &nbsp; <a href="docs/screenshots/sea-editor.png"><img width="30%" src="docs/screenshots/sea-editor.png" alt="Arabic timing editor"></a> &nbsp; <a href="docs/screenshots/sea-tools.png"><img width="30%" src="docs/screenshots/sea-tools.png" alt="Editing tools"></a></p>

> **Alpha release.** Keep a copy of your project before running macros or batch edits. Install updates from this fork to stay on the same signing key.

<a id="new"></a>
<a id="whats-new--v0250-alpha1"></a>

<a id="whats-new--v0251-alpha1"></a>

## What’s new · v0.26.0-alpha.1

Open **Settings → Backup and restore** and try a local backup before linking an account.

- **Choose what to save.** Include open projects and the current subtitle, autosaves, fonts, extensions and preferences in a ZIP. Share it with a storage app without signing in through SEA Editor.
- **Restore into separate tabs.** Your active project stays open. Relink videos manually and review matching files before restoring, as they may be replaced.
- **Schedule cloud backups.** Connect Google Drive, Dropbox or WebDAV and choose 6, 12 or 24 hours. Optionally require an unmetered network. Switching accounts turns scheduling off.
- **Adjust display scale** from 70% to 140% in Settings. Release previews hide GitHub formatting tags. Automatic alerts still come only from LazySano.

> ZIP files are unencrypted and exclude videos and cloud credentials. Direct Google or Dropbox sign-in requires a configured client ID or app key. Local restore was tested on the emulator. Live cloud accounts have not been tested.

[Backup and restore guide](docs/CLOUD_BACKUP_GUIDE.md#english) · [Full notes and limitations](docs/releases/v0.26.0-alpha.1.md#english) · [Workspaces](docs/releases/v0.25.0-alpha.1.md#english) · [Aegisub macros](#lua)

<p align="center"><a href="docs/screenshots/sea-settings.png"><img width="30%" src="docs/screenshots/sea-settings.png" alt="Settings"></a> &nbsp; <a href="docs/screenshots/sea-whats-new.png"><img width="30%" src="docs/screenshots/sea-whats-new.png" alt="Interactive release notes"></a> &nbsp; <a href="docs/extensions/images/preview.png"><img width="30%" src="docs/extensions/images/preview.png" alt="libass preview of generated layers"></a></p>

<a id="start"></a>

## First project

1. **Choose a source.** Use Home → Open for a subtitle file, Open an MKV track for embedded text, or New for a blank project.
2. **Load the video.** If dialogue and karaoke share an ASS file, preview the editor track. Choose the embedded track only when you want to view the subtitles already in the video.
3. **Time a cue.** Drag either edge on the waveform, or the middle to move the whole interval. Tap to seek and use Loop to repeat the line.
4. **Review and export.** Run Quality review, inspect any flagged cues and save a copy. Keep ASS for styled signs and karaoke. SRT and VTT cannot preserve every ASS effect.

<a id="lua"></a>

## Aegisub macros

From an ASS project open **Tools → Extensions → Import extension**. No code editing is needed for compatible macros.

| What you have | How to open it |
| --- | --- |
| `.lua` | Select the original UTF-8 file, even if the file manager labels it BIN. |
| `.zip` | Use one entry macro or main.lua with its modules. Import independent macros separately. |
| `.sea.json` | Review the publisher and permissions. API 1 packages still work without conversion. |

<p align="center"><a href="docs/extensions/images/lua-install.png"><img width="30%" src="docs/extensions/images/lua-install.png" alt="Review access"></a> &nbsp; <a href="docs/extensions/images/lua-form.png"><img width="30%" src="docs/extensions/images/lua-form.png" alt="Macro form"></a> &nbsp; <a href="docs/extensions/images/lua-diff.png"><img width="30%" src="docs/extensions/images/lua-diff.png" alt="Preview changes"></a></p>

Start with one selected cue. Run the command, answer its forms and preview again. Inspect changes before applying. One undo restores the batch. For trusted templates enable **Include all ASS comments and templates**. Template code can change comments outside the selected cues.

[Illustrated walkthrough](docs/extensions/STUDIO.md) · [Test cases and source revision](docs/extensions/AUTOMATION.md)

<details>
<summary><strong>Which six upstream macros passed the emulator checks?</strong></summary>

The tests cover specific inputs using the original scripts. They do not guarantee identical output on every project.

| Lua | Tested operation |
| --- | --- |
| strip-tags.lua | Remove override tags |
| cleantags-autoload.lua | Run tag cleanup |
| macro-1-edgeblur.lua | Add edge blur |
| macro-2-mkfullwitdh.lua | Convert Latin letters to fullwidth |
| karaoke-auto-leadin.lua | Adjust a cue start |
| kara-templater.lua | Generate effects from a syllable template |

</details>

<a id="workspace"></a>

## Editor tools

| Task | Tools |
| --- | --- |
| [Projects](docs/releases/v0.21.0-alpha.1.md) | Open subtitles from the current video or a file manager, switch tabs and restore autosaved sessions. |
| [Layout](docs/releases/v0.20.0-alpha.1.md) | Reorder and resize panels. Adjust the divider on wide screens. Choose Arabic, English or system language, light or dark mode and an accent color. |
| [Offline speech](docs/releases/v0.19.0-alpha.1.md) | Choose an audio track and language. Try 30 seconds with multilingual Whisper Tiny before processing the video. Review timing and recognition errors. |
| Translation | Match lines by time, edit RTL text, consult the glossary, reuse translations and preview regular-expression replacements. |
| Styles and MKV | Edit ASS styles, position static lines by touch, import TTF, OTF and TTC fonts and remux tracks with attachments. |
| Review | Check gaps, overlaps, reading speed, missing styles and empty lines. Review notes and status stay on the device. |

<details>
<summary><strong>Updates and notifications</strong></summary>

With alerts enabled, SEA checks LazySano/SEA-editor, including previews, on launch and resume. Successful checks in the same session are at least 15 minutes apart. Allow Android notifications for background checks roughly every six hours. Android may delay checks. Installation is manual. Browsing narutojawad releases does not change the alert source.

</details>

<a id="limits"></a>

## Limits

- **Automation 4 is partially supported.** The isolated Fengari Lua 5.3 environment requires a compatible WebView. LuaJIT, FFI, MoonScript, native modules, unrestricted system access and some desktop APIs and filters are unavailable.
- **Templates.** Use standard ASS V4+. Header access is limited and read-only. Android font measurements and positioning can differ from desktop rendering.
- **Import and execution.** ZIP up to 1 MiB before and after unpacking, up to 12 libraries and a 128 KiB resulting package. Use batches of up to 500 cues, 300 comments and 512 text measurements. Up to 8 sequential Lua forms and 5 seconds per evaluation.
- **Playback.** Media3 handles video and audio. libass previews ASS, including temporary conversions for SRT and VTT. Embedded PGS and VobSub images are unsupported. Font preview limits are 12 MiB each and 24 MiB total. Audio decoding depends on the device. The timing strip remains available without a waveform.

<a id="develop"></a>

## Developers

[API 1 · JavaScript](docs/extensions/README.md) · [API 2 · Studio & Lua](docs/extensions/STUDIO.md) · [Compatibility policy](docs/extensions/COMPATIBILITY.md)

Use API 1 for text, timing and ASS layers. Network requests require explicit approval. Studio API 2 works offline with raw ASS fields, forms and approved inputs such as video frames, OCR, audio peaks and small JSON models.

<details>
<summary><strong>Build and test locally</strong></summary>

Use Linux, JDK 17, Android SDK 36, CMake 3.22.1 and Node.js 18+. Add the test argument to prepare-speech.sh with FFmpeg installed for emulator fixtures.

~~~sh
bash scripts/prepare-speech.sh
node tools/check-api-1.mjs
node tools/check-api-2.mjs
bash gradlew :app:testDebugUnitTest :app:assembleDebug
~~~

[whisper.cpp](https://github.com/ggml-org/whisper.cpp/tree/a8d002cfd879315632a579e73f0148d06959de36) · [Whisper Tiny](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-tiny-q5_1.bin) · [Automation 4 tests](docs/extensions/AUTOMATION.md)

</details>

---

Developed by [LazySano](https://github.com/LazySano) from [Jawad’s original project](https://github.com/narutojawad/SEA-Editor), which credits Antigravity by Google DeepMind. Inspired by Subtitle Edit and Aegisub. See the [Aegisub library credits](docs/extensions/AUTOMATION.md).

[Changelog](CHANGELOG.md) · [All releases](https://github.com/LazySano/SEA-editor/releases) · [Report an issue](https://github.com/LazySano/SEA-editor/issues)
