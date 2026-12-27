# SEA Editor changelog

[English guide](README.md) · [الدليل بالعربية](README.ar.md) · [Downloads](https://github.com/narutojawad/SEA-Editor/releases)

## v1.0.0-beta.7
- **In-App Cloud Sync & Automatic Backups:** Added in-app OAuth 2.0 + PKCE login for **Google Drive** and **Dropbox**, plus **WebDAV** support (`CloudSyncManager.kt`), and background scheduled backups via `WorkManager` (`CloudBackupWorker.kt`) with `6h` / `12h` / `24h` intervals and Wi-Fi only option.
- **Full App Data & Customizable Backup Contents:** Added `BackupOptions` (**Customize backup contents**) so users can choose which categories to back up across cloud and manual local `.zip` exports: open projects & active subtitle, autosaves, imported fonts, external Lua scripts & extensions (`sea-extensions/`), and all user settings/glossary/tag/layout preferences.
- **Direct Share & Local Export + Setup Guides:** Added direct **Upload to Drive / Dropbox (.zip)** share sheet export, **Save Backup to Local Storage (.zip)**, exact cloud save path display (`My Drive/SEA-Editor-Backup.zip`, `Apps/SEA Editor Backup/SEA-Editor-Backup.zip`), and in-app + [docs/CLOUD_BACKUP_GUIDE.md](docs/CLOUD_BACKUP_GUIDE.md) OAuth 2.0 + PKCE setup guides.

## v1.0.0-beta.6
- **Cloud Backup & Restore (`.zip`):** Added 1-tap **Backup to Drive / File (.zip)** and **Restore from Backup (.zip)** in **Settings** (`CloudBackupManager.kt`) to export/import autosaves, fonts, and settings directly via Google Drive, OneDrive, or local storage.
- Merged **LazySano/SEA-editor** (`v0.25.0-alpha.1` & `v0.25.1-alpha.1`):
  - **Craft Desks:** Independent desks for visual typesetting (`VisualDesk`), timing (`TimeDesk`), karaoke (`SongDesk`), styling, and Lua (`DevDesk`) with `TimeEntry` frame/timestamp editing and ICU delimiter escaping.
  - **In-App Release Prompt:** Added `ReleasePrompt()` checking `narutojawad/SEA-Editor` on resume alongside background release alerts.
- **Display Scale (DPI):** Added UI scale slider (`70%`–`140%`) and presets (`75%`, `85%`, `100%`, `115%`, `130%`) in **Settings** (`Theme.kt`, `SeaHub.kt`).

## [v0.25.1-alpha.1](docs/releases/v0.25.1-alpha.1.md)

- تراجع مجمّع، تحرير الوقت والإطارات، وتنبيهات التحديث داخل التطبيق.
- Grouped undo, time and frame entry, and in-app SEA release prompts.

## [v0.25.0-alpha.1](docs/releases/v0.25.0-alpha.1.md)

- خمس مساحات عمل مستقلة وأدوات للمحاكاة والكاريوكي والطيف وتوقيت الإطارات والأنماط والخطوط وLua.
- Five independent workspaces with typesetting, karaoke, spectrum, frame timing, styling, font and Lua tools.

## [v0.24.0-alpha.1](docs/releases/v0.24.0-alpha.1.md)

- توسيع دعم سكربتات Aegisub والكاريوكي، واستيراد ZIP، وقياس النصوص والنماذج المتتابعة، وبطاقات تفاعلية للتغييرات والقيود.
- Expanded Aegisub and karaoke support, ZIP import, Android text metrics, sequential dialogs and interactive release notes.
- [حالات الاختبار وحدود التوافق · Compatibility tests](docs/extensions/AUTOMATION.md)

## [v0.23.0-alpha.1](docs/releases/v0.23.0-alpha.1.md)

- تنبيهات التحديث لمستودعنا فقط، وألوان مخصّصة، وتحديث أيقونات المحرّر وتسميات القنوات.
- Fork-only update notifications, custom themes, editor icons and revised update channel labels.

## [v0.22.0-alpha.1](docs/releases/v0.22.0-alpha.1.md)

- منظومة الإضافات ومعاينة الطبقات وفحوص توافق API 1.
- استيراد ماكرو Lua ودعم Studio API 2 وإصلاح قراءة الموجة الصوتية عند بداية AAC السالبة.
- Extension framework, layer preview and API 1 compatibility checks.
- Lua macro import, Studio API 2 and negative AAC preroll handling.

## [v0.21.0-alpha.1](docs/releases/v0.21.0-alpha.1.md)

### العربية

- من قائمة المحرّر اختر «فتح ترجمة الفيديو الحالي» لعرض المسارات النصية المدعومة وفتح أحدها بتوقيته، مع إبقاء الفيديو مرتبطًا بالتبويب. يدعم ذلك ملفات MKV ومسارات النص الموقّت في MP4 عندما يتيحها أندرويد. النص المحروق على الصورة لا يظهر كمسار.
- افتح ملفات ASS وSRT وVTT من مدير الملفات عبر «فتح باستخدام» ثم SEA Editor. اختر «دائمًا» إذا أتاح أندرويد الخيار. يمكن فتح ملفات ASS حتى إذا صنّفها مدير الملفات كملفات BIN. إذا لم يظهر الملف اختر «فتح ترجمة · كل الملفات» من قائمة المحرّر.
- افتح عدة مشاريع وتنقّل بين التبويبات. يحتفظ كل تبويب بتعديلاته وموضعه وسجل التراجع أثناء العمل. فتح الملف نفسه من الرابط نفسه يعيدك إلى تبويبه.
- تُحفظ الجلسة تلقائيًا في مساحة التطبيق الخاصة. عند تشغيل جديد، اختر استعادة المشاريع أو البدء من جديد. تشمل الاستعادة التعديلات غير المصدّرة والسطر المحدد والفيديوهات التي ما زال الوصول إليها متاحًا. صدّر الملفات للاحتفاظ بنسخة دائمة قبل مسح بيانات التطبيق أو حذفه.

### English

- Choose Open subtitles from current video in the editor menu. Select a supported text track to open its timed cues with the same video. This works for MKV and for MP4 timed text when exposed by Android. Burned-in captions are not separate tracks.
- Open ASS, SRT and VTT files from a file manager with Open with → SEA Editor. Choose Always if Android offers it. ASS files reported as BIN are now selectable. If a provider still hides them, choose Open subtitle · all files in the editor menu.
- Switch between multiple projects with independent edits, playheads and in-session undo histories. Reopening the same URI activates its existing tab.
- The app saves a private local session automatically. On a fresh launch, restore unsaved edits, selected lines and accessible video links or start fresh. Export permanent copies before clearing app data or uninstalling.

## [v0.20.0-alpha.1](docs/releases/v0.20.0-alpha.1.md)

### العربية

- افتح قائمة المحرّر واختر «تخصيص التخطيط». اسحب لوحة الفيديو أو الموجة الصوتية أو الحوارات أو محرّر النص أو شريط الأدوات إلى موضعها الجديد. يوضّح الخط الملوّن مكان الإدراج.
- حدّد لوحة واضبط ارتفاعها من الشريط السفلي. على الشاشات الواسعة يمكنك ترتيب اللوحات في عمودين وسحب الفاصل لتغيير عرضهما.
- فعّل «إظهار الموجة» لمعاينتها مع الفيديو والنص عند اختيار سطر. إذا ضاقت المساحة يمكنك تمرير العمود للوصول إلى باقي اللوحات.
- اضغط «تطبيق» لحفظ التخطيط على الجهاز. للشاشات الضيقة والواسعة إعدادات منفصلة. يعيد «استعادة الافتراضي» تخطيط المقاس الحالي فقط، دون تغيير ملفات الترجمة.

### English

- Choose Customize layout in the editor menu. Drag video, waveform, dialogue, text editor and toolbar panels. A highlighted line marks the insertion point.
- Select a panel and adjust its height with the bottom slider. On wide screens, use two columns and drag the divider to change their widths.
- Enable Show waveform to see timing alongside the video and text with a cue selected. Scroll a column to reach panels that do not fit.
- Apply saves your layout locally. Compact and wide windows keep separate settings. Restore default resets only the current size without changing subtitle files.

## [v0.19.0-alpha.1](docs/releases/v0.19.0-alpha.1.md)

### العربية

- افتح فيديو ثم اختر «تفريغ صوت الفيديو» من قائمة المحرّر. حدّد مسار الصوت ولغة الكلام أو استخدم الاكتشاف التلقائي.
- فرّغ الفيديو كاملًا أو جرّب 30 ثانية من موضع التشغيل. راجع المعاينة وافتح النتيجة كملف جديد ثم احفظها بصيغة ASS أو SRT أو VTT.
- يعمل Whisper Tiny محليًا دون إرسال الصوت. النموذج المضمّن يزيد حجم التنزيل بنحو 32 ميغابايت. قد يستغرق التفريغ وقتًا طويلًا. أبقِ النافذة مفتوحة وراجع النص والتوقيت، خصوصًا مع الموسيقى وتداخل الأصوات.
- التفريغ بلغة المتحدث. لا يترجم بين اللغات ولا يقرأ النص المحروق على الصورة. لاستخراج مسار ترجمة نصي موجود بتوقيته الأصلي استخدم «استخراج من MKV».

### English

- Open a video and choose Transcribe video audio from the editor menu. Pick an audio track and spoken language or use automatic detection.
- Process the whole video or try 30 seconds from the playhead. Preview the result, open it as a new subtitle file and save as ASS, SRT or VTT.
- Whisper Tiny runs locally without uploading audio. The bundled model adds about 32 MB. Processing can take time. Keep the dialog open and review text and timing, especially with music or overlapping voices.
- Transcription keeps the spoken language. It does not translate or read burned-in captions. Use Extract from MKV for an existing text track with its original timing.

## [v0.18.0-alpha.1](docs/releases/v0.18.0-alpha.1.md)

### العربية

- أرفق خطوط TTF بملف ASS واستخرجها، وعدّل خصائص الملف ودقته. يضبط تغيير الدقة أحجام الخطوط والهوامش ووسوم الموضع والحركة وحجم الخط.
- أخفِ وسوم ASS من قائمة السطور دون حذفها، وحاذِ السطور المحددة مع موضع الفيديو. مدّد أوقات العرض وأغلق الفجوات القصيرة مع الحفاظ على السطور المتداخلة.
- اسحب شريط الفيديو أو انقر على جانبيه للتنقل بمقدار 42 مللي ثانية. يبقى المحرّر ظاهرًا عند فتح لوحة المفاتيح بالوضع الأفقي.
- افتح الفيديوهات الأخيرة واعرف الفيديو المرتبط بكل مشروع. تُحفظ نسخ الخطوط والتحديثات والنسخ الاحتياطية في Downloads/SEA-Editor عند توفر صلاحية الكتابة، مع احترام مجلد النسخ المخصص.
- يحتفظ SEA Editor بواجهته العربية ونظام تحديثاته وتحذير التثبيت من المصدر الآخر. شكرًا لـ @narutojawad على أدوات الإصدار 0.18.0 وإصلاحاته.

### English

- Attach and extract TTF fonts in ASS files, edit script properties and resample resolution. Resampling scales font sizes, margins and position, movement and font-size tags.
- Hide ASS tags in the cue list without deleting them. Align selected lines with playback, extend timings and close small gaps while preserving overlapping lines.
- Scrub the video slider or tap either side to seek by 42 ms. The editor stays visible when the keyboard opens in landscape.
- Reopen recent videos and see linked video names. Copies of fonts, updates and automatic backups go to Downloads/SEA-Editor when writable. Custom backup folders remain supported.
- SEA Editor retains its Arabic interface, update source defaults and compatibility warning. Thanks to @narutojawad for the upstream 0.18.0 tools and fixes.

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
