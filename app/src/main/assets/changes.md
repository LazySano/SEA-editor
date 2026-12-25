## العربية

### سكربتات Aegisub والكاريوكي
- توسّع دعم Automation 4 Lua. جرّب أمرًا على نسخة من مشروع ASS، وراجع الفروقات قبل التطبيق. يمكنك التراجع عن الدفعة بخطوة واحدة.
- تدعم المنظومة الآن مكتبات karaskel وutils وcleantags ووظائف إضافية للألوان وUnicode وتوقيت مقاطع الكاريوكي وقياس النص على أندرويد.
- أصبح بإمكان الماكرو معرفة السطر النشط ودقة المشروع وقراءة بعض خصائص ترويسة السكربت. يمكن تشغيل بعض مرشحات التصدير البسيطة التي لا تتطلب إعدادات.

### الاستيراد وتشغيل القوالب
- من المحرّر افتح الأدوات ثم الإضافات ثم استيراد إضافة. اختر ملف .lua أو ZIP يحتوي على سكربت رئيسي واحد أو main.lua ومكتباته. تُقرأ الملفات في الذاكرة دون فكّها إلى التخزين.
- إذا كان مشروعك موثوقًا، فعّل «تضمين كل تعليقات ASS والقوالب» لتشغيل قوالب الكاريوكي. قد تنفّذ القوالب شيفرة وتعدّل تعليقات خارج التحديد. راجع سطور التأثيرات والأنماط قبل الحفظ.
- تدعم أوامر Lua حتى 8 نوافذ متتابعة. بعد كل إجابة اضغط معاينة مجددًا. أصبحت ملاحظات الإصدار نفسها بطاقات تفاعلية متاحة دون اتصال.

### ما اختبرناه
- نجحت 6 سكربتات أصلية في حالات اختبار محددة على محاكي أندرويد، تشمل إزالة الوسوم وتنظيفها، وتمويه الحواف، وتحويل الحروف إلى عرض كامل، وضبط بداية الكاريوكي وتوليد التأثيرات من قالب.
- اختبرنا أيضًا تحميل مكتبة من مجلد فرعي وقياس مقاطع عربية وتعديل تعليق مع الحفاظ على الأصل. ملفات الاختبار غير مرفقة بالتطبيق. لا تحتاج إضافات SEA السابقة إلى تحويل.

### القيود الحالية
- التوافق جزئي. يستخدم التطبيق Fengari مع Lua 5.3. لا يدعم LuaJIT أو FFI أو MoonScript أو المكتبات الثنائية أو الوصول الحر للنظام أو كل وظائف Aegisub ومرشحات التصدير.
- قد تختلف الخطوط والمواضع عن سطح المكتب. يلزم WebView يدعم العزل. استخدم ترويسة ASS ‏V4+ قياسية. معلومات الترويسة المتاحة محدودة وللقراءة فقط.
- حد ZIP قبل الفك وبعده 1 MiB و12 مكتبة مع السكربت الرئيسي. حد الحزمة الناتجة 128 KiB. قسّم العمل إلى دفعات لا تتجاوز 500 سطر و300 تعليق و512 قياسًا للنص. مهلة كل تقييم 5 ثوانٍ.

[دليل الاستخدام بالصور](https://github.com/narutojawad/SEA-Editor/blob/main/docs/extensions/STUDIO.ar.md)

## English

### Aegisub macros and karaoke
- Expanded Automation 4 Lua support. Try a command on an ASS project copy, review the changes and undo the batch in one step.
- The runtime now includes karaskel, utils and cleantags, with additional color and Unicode helpers, karaoke syllable timing and Android text measurement.
- Macros can access the active line, project resolution and selected script header fields. Some standalone export filters without configuration can run as commands.

### Import and run templates
- In the editor, open Tools → Extensions → Import extension. Pick a .lua file or a ZIP with one entry script or main.lua and its libraries. Archives are read in memory without extracting to storage.
- For trusted projects only, enable “Include all ASS comments and templates”. Templates can execute code and change comments outside your selection. Review effect lines and styles before saving.
- Lua commands can display up to 8 successive dialogs. Preview again after each answer. The new interactive release notes also work offline.

### What we tested
- Six original macros passed specific Android emulator cases covering tag removal, tag cleanup, edge blur, fullwidth conversion, karaoke lead-in timing and template effects.
- Tests also covered nested modules, Arabic text metrics and comment editing without changing the original. Test macros are not bundled. Existing SEA extensions need no conversion.

### Current limitations
- Compatibility is partial. SEA uses Fengari with Lua 5.3. LuaJIT, FFI, MoonScript, native libraries, unrestricted system access and parts of the Aegisub API and export filter system are unsupported.
- Fonts and placement may differ from desktop results. A WebView supporting isolation and a standard ASS V4+ header are required. Only selected read-only header fields are exposed.
- ZIP limit 1 MiB before and after extraction, with up to 12 libraries plus the entry script. Resulting package limit 128 KiB. Work in batches of up to 500 cues, 300 comments and 512 text measurements. Each evaluation has a 5-second timeout.

[Illustrated guide](https://github.com/narutojawad/SEA-Editor/blob/main/docs/extensions/STUDIO.md)
