## العربية

- استورد إضافات JavaScript محليًا، وراجع الصلاحيات واختر نطاق العمل قبل المعاينة. طبّق التغييرات دفعة واحدة وتراجع بخطوة.
- تتيح واجهة API 1 تعديل النص والتوقيت وإنشاء طبقات ASS متحركة ومعاينتها عبر libass. تتطلب طلبات الشبكة موافقة منفصلة قبل الإرسال.
- استورد ماكرو Aegisub بصيغة ‎.lua من الإضافات، واختر المكتبات المطلوبة عند تعذّر التسجيل. التوافق جزئي مع Automation 4. فك ضغط ZIP أولًا وجرّب على نسخة من مشروع ASS. [الشرح المصوّر](https://github.com/LazySano/SEA-editor/blob/main/docs/extensions/STUDIO.ar.md)
- يدعم Studio API 2 تحرير وسوم ASS والأنماط، ونماذج إدخال مخصصة، وعينات فيديو وصوت بإذن المستخدم، وقراءة النص الياباني واللاتيني من الصورة، وتتبع الحركة البسيط، وتشغيل نماذج JSON صغيرة محليًا.
- إصلاح توقف قراءة الموجة الصوتية عندما يبدأ مسار AAC بطابع زمني سالب.
- يتطلب التشغيل جهازًا يدعم عزل JavaScript. لا توجد إضافات مثبّتة مسبقًا. [دليل المطوّر](https://github.com/LazySano/SEA-editor/blob/main/docs/extensions/README.ar.md)

## English

- Import JavaScript extensions locally, review permissions, select a scope and preview edits. Apply and undo a batch in one step.
- API 1 supports text edits, timing changes and animated ASS layers with libass preview. Network requests require separate approval before sending.
- Import Aegisub .lua macros from Extensions and supply missing libraries if registration fails. Automation 4 compatibility is partial. Unzip archives first and try a copy of an ASS project. [Illustrated guide](https://github.com/LazySano/SEA-editor/blob/main/docs/extensions/STUDIO.md)
- Studio API 2 supports ASS tags and styles, custom input forms, consent-based video and audio samples, Japanese and Latin OCR, basic motion tracking and small local JSON models.
- Fixed waveform decoding stopping at negative AAC preroll timestamps.
- Execution requires supported JavaScript isolation. No extensions are bundled. [Developer guide](https://github.com/LazySano/SEA-editor/blob/main/docs/extensions/README.md)
