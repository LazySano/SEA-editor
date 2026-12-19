## العربية

- أصلحنا خطأً قد يتسبب في إغلاق التطبيق عند فحص جودة الترجمة أو استخدام أدوات النص أو فتح ملاحظات المراجعة على أندرويد.
- أضفنا اختبارًا على أندرويد للتأكد من تجاهل وسوم ASS عند حساب طول السطر وعدد الكلمات، والحفاظ على وسوم الخط والكاريوكي أثناء تصحيح علامات الترقيم العربية.

## English

- Fixed an Android regex error that could crash Quality Check, Text Tools or Review Notes.
- Added an Android regression test to check that line length and word counts exclude ASS tags and that Arabic punctuation cleanup preserves font and karaoke tags.
