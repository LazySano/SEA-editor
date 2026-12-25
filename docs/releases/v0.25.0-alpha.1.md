## العربية

### مساحات العمل والمحاكاة
- افتح القائمة بجانب شريط الأدوات واختر التحرير أو المحاكاة أو الكاريوكي أو التوقيت أو الترجمة. خصّص ترتيب اللوحات وأحجامها لكل مساحة على الهاتف والشاشة الواسعة بشكل مستقل.
- حرّك نقطة البداية والنهاية ومركز الدوران فوق لقطة الفيديو. اضبط الحجم والميل والدوران على المحاور الثلاثة، وطبّق التغيير على السطور المحددة مع حفظ المسافات بين المواضع الصريحة.
- أنشئ رسمًا أو قناع قص عاديًا أو عكسيًا بمستطيل أو شكل بيضاوي أو منحنى بيزيه أو رسم حر. يدعم لصق مسار SVG واحد بأوامر M L H V C Z.
- سجّل نقاطًا زمنية للحجم واللون والدوران والتسارع وعاين النتيجة بالسحب. يتيح محرّر وسوم ASS تلوين الصياغة واقتراح وسوم وتنسيق جزء محدد ونسخ أول مجموعة وسوم.

### الكاريوكي والتوقيت
- اسحب الحد بين مقطعين فوق الموجة، وافصل النص أو ادمج المقاطع واستمع إليها بالتكرار. تتوفر وسوم k وK وkf وko. لنقل التوقيت اختر سطر المصدر ثم ادمج المقاطع واستبدل النص يدويًا، وسيرث الهدف وقت المصدر.
- اعرض الطيف حتى 4 كيلوهرتز مع التكبير والكسب والتباين والموجة الاختيارية. المس الطيف لتحديد البداية والنهاية.
- استخرج الإطارات المفتاحية وتنقّل بينها وحاذِ الأطراف ضمن مهلة تختارها. تقدير انتقال المشهد محلي وتقريبي. استورد توقيت VFR بصيغتي v1 وv2 وصدّر v2. الفحص يستبدل قوائم الجلسة ويقبل حتى 500 ألف إطار.

### الأنماط والخطوط والسكربتات
- استمع إلى السطر وثبّت الأنماط المفضلة بنجمة وطبّق النمط مع الانتقال التلقائي. اجمع الخطوط في ZIP أو أرفقها بمشروع ASS. مطابقة الأسماء وفحص عيّنة المحارف تقريبيان.
- افتح Lua أو ZIP، عدّل الملف الرئيسي، وافحص الماكرو وراجع سجلّه وزمن التنفيذ. جرّب سلسلة من ثمانية أوامر كحد أقصى قبل التطبيق دفعة واحدة. الحفظ يصدّر الملف الرئيسي فقط.

### حدود النسخة التجريبية
- التوافق جزئي مع Aegisub. تدعم aegisub.re مجموعة محدودة من match وsub بأنماط Lua البسيطة. استخدم صفحة الإضافات للحوارات التفاعلية. لا يوجد دعم MoonScript أو وحدات سطح المكتب الأصلية.
- تعتمد اللقطات والصوت على مفكّكات الجهاز. موجة الكاريوكي للسطور حتى دقيقة. احتفظ بنسخة قبل التعديل وراجع المواضع والوسوم والتوقيت والتراخيص قبل التصدير.

## English

### Workspaces and typesetting
- Choose Editing, Typesetting, Karaoke, Timing or Translation beside the tool strip. Save panel order and sizes separately for each workspace on compact and wide screens.
- Drag start, end and pivot handles over a video still. Adjust scale, shear and rotation on three axes. Apply to selected lines while preserving relative explicit positions.
- Create drawings, clips and inverse clips from rectangles, ellipses, Bézier curves or freehand strokes. Paste one SVG path using M L H V C Z.
- Record timed scale, color and rotation targets with acceleration and scrub the preview. Highlight ASS syntax, use tag suggestions, format a selection and copy the first override block.

### Karaoke and timing
- Drag boundaries over the waveform, split and merge segments, loop audio and select k, K, kf or ko. Map a timed source to a target by grouping segments and manually replacing text. The target inherits source timestamps.
- Inspect frequencies up to 4 kHz with zoom, gain, contrast and optional waveform. Tap the spectrum to place timing boundaries.
- Scan, navigate and snap to keyframes within a chosen tolerance. Nearby scene cut estimates are separate and approximate. Import VFR timecodes v1/v2 and export v2. Scanning replaces session lists and supports up to 500,000 frames.

### Styles, fonts and scripts
- Listen, star favorite styles and advance after assignment. Collect fonts in a ZIP or attach them to ASS. Filename matching and sampled glyph checks are approximate.
- Open Lua or ZIP, edit the main file, check macros and inspect console output and elapsed time. Preview a chain of up to eight steps before applying it in one operation. Saving exports the main file only.

### Alpha limitations
- Aegisub compatibility is partial. aegisub.re provides limited match and sub using simple Lua patterns. Use Extensions for interactive dialogs. MoonScript and native desktop modules are unsupported.
- Video stills and audio depend on device decoders. Karaoke waveforms cover lines up to one minute. Back up projects and check positioning, tags, timing and font licenses before export.
