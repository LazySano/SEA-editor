# SEA Editor changelog

[English guide](README.md) · [الدليل بالعربية](README.ar.md) · [Downloads](https://github.com/LazySano/SEA-editor/releases)

## [v0.17.0-alpha.3](docs/releases/v0.17.0-alpha.3.md)

### العربية

- أصلحنا خطأً قد يتسبب في إغلاق التطبيق عند فحص جودة الترجمة أو استخدام أدوات النص أو فتح ملاحظات المراجعة على أندرويد.
- أضفنا اختبارًا على أندرويد للتأكد من تجاهل وسوم ASS عند حساب طول السطر وعدد الكلمات، والحفاظ على وسوم الخط والكاريوكي أثناء تصحيح علامات الترقيم العربية.

### English

- Fixed an Android regex error that could crash Quality Check, Text Tools or Review Notes.
- Added an Android regression test to check that line length and word counts exclude ASS tags and that Arabic punctuation cleanup preserves font and karaoke tags.

## [v0.17.0-alpha.2](docs/releases/v0.17.0-alpha.2.md)

### العربية

- من الإعدادات، اختر مصدر التحديثات وتصفّح آخر عشرة إصدارات وملاحظاتها. يبقى SEA Editor الخيار الافتراضي.
- عند اختيار التطبيق الأصلي يظهر تنبيه لاختلاف الميزات واحتمال تعثّر التحديث، وزر يفتح مستودعه للتثبيت من المصدر.
- التنزيل المباشر من المحرّر متاح لإصدارات SEA Editor الأحدث فقط.

### English

- Choose a source in Settings to browse up to ten recent releases and their notes. SEA Editor remains the default.
- Selecting the original app shows a compatibility warning and a shortcut to its repository for installation.
- In-app downloads are limited to newer SEA Editor releases.

## [v0.17.0-alpha.1](docs/releases/v0.17.0-alpha.1.md)

- Introduced the SEA Editor icon and Material 3 Expressive interface, Arabic and English, and a dedicated settings page with offline release notes and update checks.
- Added recent and pinned projects, a waveform with draggable timing handles, keyframe markers and touch positioning for static ASS lines.
- Added Arabic cleanup, replacement previews, a glossary, local review notes, file statistics and timing-based source matching.

## [v0.16.0-alpha.4](docs/releases/v0.16.0-alpha.4.md)

- Fixed false libass errors during gaps and when seeking between cues.

## [v0.16.0-alpha.3](docs/releases/v0.16.0-alpha.3.md)

- Switched all subtitle previews to libass and prevented duplicate player subtitles.

## [v0.16.0-alpha.2](docs/releases/v0.16.0-alpha.2.md)

- Improved MKV karaoke playback, attached font support and short animation timing. Prevented opening video as subtitle text.

## [v0.16.0-alpha.1](docs/releases/v0.16.0-alpha.1.md)

- Added libass preview, line looping, quality checks and ASS dialogue metadata preservation.

---

## Original project history

## v0.18.0
- **Aegisub Tools & `[Fonts]` Attachments:** Added Attachments & Fonts manager with `.ttf` ASS `[Fonts]` UU-encoding/decoding, Shift Selection to Current Video Frame, Script Properties, Resample Resolution, Timing Post-Processor, and Toggle ASS Tags (`{\t}`).
- **Video Preview Controls:** Added a live-scrubbing video time slider with total duration and one-tap frame stepping (left half = `-1` frame, right half = `+1` frame).
- **Recent Projects & Unified Storage:** Added opened videos and linked video names to Home **Recent projects**, and mirrored Updates, Fonts, and Auto Backups into `Downloads/SEA-Editor/`.

## v0.17.3
- Fixed soft keyboard not opening in landscape mode when editing subtitles with video preview active (kept editor workspace mounted when IME opens).
- Updated README feature guide and tablet preview screenshots.

## v0.17.2
- Merged **LazySano/SEA-editor** (`v0.17.0-alpha.3`) updates: Arabic text tools & `reviewWordCount` tests, ICU brace-escaping, and docs/UI refinements.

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
