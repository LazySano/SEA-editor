<p align="center"><img src="docs/sea-editor.svg" alt="SEA Editor" width="88"></p>
<h1 align="center">SEA Editor</h1>
<p align="center"><strong>تحرير الترجمة وضبط التوقيت والكاريوكي على أندرويد</strong><br>Android 8.0+ · ASS / SRT / VTT · libass · Material 3 Expressive</p>
<p align="center">
  <a href="https://github.com/LazySano/SEA-editor/releases/download/v0.26.0-alpha.1/SEA-editor.apk"><strong>تحميل التطبيق · v0.26.0-alpha.1</strong></a> &nbsp; · &nbsp;
  <a href="https://github.com/LazySano/SEA-editor/releases/tag/v0.26.0-alpha.1">تفاصيل الإصدار</a> &nbsp; · &nbsp;
  <a href="https://github.com/LazySano/SEA-editor/releases/download/v0.26.0-alpha.1/SHA256SUMS">SHA-256</a> &nbsp; · &nbsp;
  <a href="README.md">English</a>
</p>

<div dir="rtl">

[الجديد](#new) · [أول مشروع](#start) · [سكربتات Aegisub](#lua) · [أدوات التحرير](#workspace) · [القيود](#limits) · [للمطوّرين](#develop)

افتح ملف ترجمة أو استخرج مسارًا نصيًا من MKV. حرّر الحوار بجانب الفيديو، واسحب حدود السطر على الموجة الصوتية، وعاين تنسيق الترجمة عبر libass. تنقّل بين مشاريعك دون إغلاق المحرّر.

<p align="center"><a href="docs/screenshots/sea-arabic.png"><img width="30%" src="docs/screenshots/sea-arabic.png" alt="الرئيسية والمشاريع الأخيرة"></a> &nbsp; <a href="docs/screenshots/sea-editor.png"><img width="30%" src="docs/screenshots/sea-editor.png" alt="محرّر التوقيت"></a> &nbsp; <a href="docs/screenshots/sea-tools.png"><img width="30%" src="docs/screenshots/sea-tools.png" alt="أدوات التحرير"></a></p>

> **إصدار تجريبي.** احتفظ بنسخة من مشروعك قبل تشغيل السكربتات أو التعديل الجماعي. ثبّت التحديثات من هذا المستودع للحفاظ على توقيع التطبيق.

<a id="new"></a>
<a id="whats-new--v0250-alpha1"></a>

<a id="whats-new--v0251-alpha1"></a>

## الجديد · v0.26.0-alpha.1

افتح **الإعدادات ← النسخ الاحتياطي والاستعادة** وجرّب حفظ نسخة محلية قبل ربط أي حساب.

- **اختر محتويات النسخة.** احفظ المشاريع المفتوحة والترجمة الحالية والنسخ التلقائية والخطوط والإضافات والتفضيلات في ملف ZIP. يمكنك مشاركته مع تطبيق تخزين دون تسجيل دخول داخل SEA Editor.
- **استعد عملك في تبويبات منفصلة.** يبقى المشروع النشط مفتوحًا. أعد ربط الفيديو يدويًا، وراجع الملفات المطابقة قبل الاستعادة لأنها قد تُستبدل.
- **جدوِل النسخ السحابي.** اربط Google Drive أو Dropbox أو WebDAV واختر كل ٦ أو ١٢ أو ٢٤ ساعة. يمكنك حصر الرفع بشبكة غير محدودة. تتوقف الجدولة عند تغيير الحساب.
- **اضبط مقياس العرض** بين ٧٠٪ و١٤٠٪ من الإعدادات. تعرض نافذة التحديث النص دون وسوم تنسيق GitHub، وتبقى تنبيهاتك مرتبطة بمستودع LazySano.

> ملفات ZIP غير مشفّرة ولا تتضمن الفيديو أو بيانات الدخول السحابي. يتطلب الربط المباشر مع Google أو Dropbox إعداد معرّف عميل أو مفتاح تطبيق. اختُبرت الاستعادة المحلية على المحاكي، ولم تُختبر حسابات سحابية حقيقية.

[دليل النسخ والاستعادة](docs/CLOUD_BACKUP_GUIDE.md) · [جميع التغييرات والقيود](docs/releases/v0.26.0-alpha.1.md) · [مساحات العمل](docs/releases/v0.25.0-alpha.1.md) · [سكربتات Aegisub](#lua)

<p align="center"><a href="docs/screenshots/sea-settings.png"><img width="30%" src="docs/screenshots/sea-settings.png" alt="الإعدادات"></a> &nbsp; <a href="docs/screenshots/sea-whats-new.png"><img width="30%" src="docs/screenshots/sea-whats-new.png" alt="بطاقات الجديد في هذا الإصدار"></a> &nbsp; <a href="docs/extensions/images/preview.png"><img width="30%" src="docs/extensions/images/preview.png" alt="معاينة طبقات libass"></a></p>

<a id="start"></a>

## أول مشروع

1. **اختر المصدر.** من الرئيسية اختر «فتح ملف» لترجمة خارجية، أو «فتح مسار من MKV» لاستخراج ترجمة مدمجة، أو «جديد» لبدء مشروع فارغ.
2. **حمّل الفيديو.** إذا اجتمع الحوار والكاريوكي في ملف ASS واحد، عاين مسار المحرّر. اختر المسار المدمج عندما تريد مشاهدة ترجمة الفيديو الأصلية.
3. **اضبط التوقيت.** اسحب طرف السطر على الموجة لتغيير البداية أو النهاية، أو اسحب الوسط لنقله كاملًا. المس الموجة للانتقال وفعّل التكرار لمراجعة السطر.
4. **راجع وصدّر.** افتح مراجعة الجودة، وتحقّق من السطور المحدّدة واحفظ نسخة. اختر ASS للحفاظ على تنسيق اللوحات والكاريوكي لأن SRT وVTT لا يحفظان كل تأثيراته.

<a id="lua"></a>

## سكربتات Aegisub

من مشروع ASS افتح **الأدوات ← الإضافات ← استيراد إضافة**. يمكنك تشغيل السكربتات المتوافقة دون تعديل الكود.

| الملف المتوفر | طريقة استخدامه |
| --- | --- |
| `.lua` | اختر الملف النصي الأصلي بترميز UTF-8 حتى لو عرض مدير الملفات نوعه BIN. |
| `.zip` | اختر أرشيفًا فيه سكربت رئيسي واحد أو main.lua مع مكتباته. استورد الأوامر المستقلة كلًا على حدة. |
| `.sea.json` | راجع مصدر الحزمة والصلاحيات. تعمل حزم API 1 السابقة دون تحويل. |

<p align="center"><a href="docs/extensions/images/lua-install.png"><img width="30%" src="docs/extensions/images/lua-install.png" alt="مراجعة الصلاحيات"></a> &nbsp; <a href="docs/extensions/images/lua-form.png"><img width="30%" src="docs/extensions/images/lua-form.png" alt="نموذج الإدخال"></a> &nbsp; <a href="docs/extensions/images/lua-diff.png"><img width="30%" src="docs/extensions/images/lua-diff.png" alt="معاينة الفروقات"></a></p>

ابدأ بسطر واحد. شغّل الأمر وأجب عن النماذج ثم اضغط معاينة مجددًا. راجع التغييرات قبل تطبيقها وتراجع عنها بخطوة واحدة. للمشاريع الموثوقة فقط فعّل **تضمين كل تعليقات ASS والقوالب**. قد تنفّذ القوالب شيفرة تغيّر تعليقات خارج التحديد.

[دليل الاستيراد المصوّر](docs/extensions/STUDIO.ar.md) · [الاختبارات ونسخة المصدر](docs/extensions/AUTOMATION.md)

<details>
<summary><strong>ما السكربتات الستة التي نجحت في فحص المحاكي؟</strong></summary>

استُخدمت الملفات الأصلية مع مدخلات محددة. نجاح الاختبار لا يضمن تطابق النتائج في كل مشروع.

| Lua | العملية المختبرة |
| --- | --- |
| strip-tags.lua | إزالة وسوم التنسيق |
| cleantags-autoload.lua | تشغيل تنظيف الوسوم |
| macro-1-edgeblur.lua | تمويه الحواف |
| macro-2-mkfullwitdh.lua | تحويل الحروف اللاتينية إلى عرض كامل |
| karaoke-auto-leadin.lua | تقديم بداية سطر الكاريوكي |
| kara-templater.lua | توليد تأثيرات من قالب مقاطع |

</details>

<a id="workspace"></a>

## أدوات التحرير

| المهمة | الأدوات |
| --- | --- |
| [المشاريع](docs/releases/v0.21.0-alpha.1.md) | افتح ترجمة الفيديو الحالي أو ملفًا من مدير الملفات، وتنقّل بين التبويبات واستعد الجلسات المحفوظة تلقائيًا. |
| [تخصيص التخطيط](docs/releases/v0.20.0-alpha.1.md) | اسحب اللوحات وغيّر أحجامها واضبط الفاصل على الشاشات الواسعة. اختر العربية أو الإنجليزية أو لغة النظام، والمظهر الفاتح أو الداكن ولون الواجهة. |
| [تفريغ الصوت محليًا](docs/releases/v0.19.0-alpha.1.md) | حدّد مسار الصوت واللغة. جرّب 30 ثانية بنموذج Whisper Tiny متعدد اللغات قبل معالجة الفيديو وراجع أخطاء التعرّف والتوقيت. |
| الترجمة | طابق الحوار حسب التوقيت، وحرّر النص من اليمين إلى اليسار، واستعن بالمسرد والترجمات السابقة وعاين الاستبدال بالتعبيرات النمطية. |
| الأنماط وملفات MKV | حرّر أنماط ASS ومواضع السطور الثابتة باللمس، واستورد خطوط TTF وOTF وTTC وأعد دمج المسارات والمرفقات. |
| المراجعة | افحص الفجوات والتداخل وسرعة القراءة والأنماط المفقودة والسطور الفارغة. تبقى الملاحظات وحالة المراجعة على الجهاز. |

<details>
<summary><strong>التحديثات والإشعارات</strong></summary>

عند تفعيل التنبيهات يفحص التطبيق مستودع LazySano/SEA-editor فقط، بما فيه الإصدارات التجريبية، عند الفتح والعودة بفاصل ١٥ دقيقة على الأقل بعد فحص ناجح في الجلسة نفسها. للسماح بتنبيهات الخلفية كل ٦ ساعات تقريبًا، فعّل إشعارات أندرويد. قد يؤخّر النظام الفحص. التثبيت يدوي وتصفّح إصدارات narutojawad لا يغيّر مصدر التنبيهات.

</details>

<a id="limits"></a>

## القيود

- **التوافق مع Automation 4 جزئي.** يحتاج تشغيل Fengari وLua 5.3 إلى WebView يدعم العزل. لا تتوفر LuaJIT وFFI وMoonScript والمكتبات الثنائية والوصول الحر للنظام وبعض وظائف سطح المكتب ومرشحات التصدير.
- **القوالب.** استخدم ASS بترويسة V4+ قياسية. حقول الترويسة المتاحة محدودة وللقراءة فقط. قد تختلف قياسات الخطوط والمواضع على أندرويد عن سطح المكتب.
- **الاستيراد والتشغيل.** حد ZIP قبل الفك وبعده 1 MiB مع 12 مكتبة كحد أقصى وحزمة ناتجة حتى 128 KiB. استخدم دفعات حتى 500 سطر و300 تعليق و512 قياسًا للنص. يدعم Lua حتى 8 نماذج متتابعة ومهلة 5 ثوانٍ لكل تقييم.
- **التشغيل.** يشغّل Media3 الفيديو والصوت ويعاين libass الترجمة بعد تحويل SRT وVTT مؤقتًا إلى ASS. لا تدعم المعاينة ترجمات الصور PGS وVobSub. حد الخط المرفق 12 MiB وإجمالي الخطوط 24 MiB. يعتمد فك الصوت على الجهاز ويظل شريط التوقيت متاحًا دون الموجة.

<a id="develop"></a>

## للمطوّرين

[API 1 · JavaScript](docs/extensions/README.ar.md) · [API 2 · Studio & Lua](docs/extensions/STUDIO.ar.md) · [سياسة التوافق](docs/extensions/COMPATIBILITY.md)

استخدم API 1 لتعديل النص والتوقيت وتوليد طبقات ASS. يتطلب الإرسال للشبكة موافقة صريحة. يعمل Studio API 2 محليًا مع حقول ASS والنماذج والمدخلات المصرّح بها، مثل إطارات الفيديو والتعرّف على النصوص والموجة الصوتية ونماذج JSON صغيرة.

<details>
<summary><strong>البناء والاختبار محليًا</strong></summary>

استخدم لينكس وJDK 17 وAndroid SDK 36 وCMake 3.22.1 وNode.js 18 أو أحدث. لتجهيز ملفات اختبار المحاكي ثبّت FFmpeg وأضف الوسيط test لأمر prepare-speech.sh.

~~~sh
bash scripts/prepare-speech.sh
node tools/check-api-1.mjs
node tools/check-api-2.mjs
bash gradlew :app:testDebugUnitTest :app:assembleDebug
~~~

[whisper.cpp](https://github.com/ggml-org/whisper.cpp/tree/a8d002cfd879315632a579e73f0148d06959de36) · [Whisper Tiny](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-tiny-q5_1.bin) · [Automation 4 tests](docs/extensions/AUTOMATION.md)

</details>

---

يطوّر [LazySano](https://github.com/LazySano) التطبيق انطلاقًا من [مشروع Jawad الأصلي](https://github.com/narutojawad/SEA-Editor) بمساهمة Antigravity من Google DeepMind في المشروع الأصلي. استُلهم التصميم من Subtitle Edit وAegisub. راجع [مصادر مكتبات Aegisub](docs/extensions/AUTOMATION.md).

[سجل التغييرات](CHANGELOG.md) · [كل الإصدارات](https://github.com/LazySano/SEA-editor/releases) · [الإبلاغ عن مشكلة](https://github.com/LazySano/SEA-editor/issues)

</div>
