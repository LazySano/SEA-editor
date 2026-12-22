# Automation 4 · اختبار التوافق

[العربية](STUDIO.ar.md) · [English](STUDIO.md)

Reference commit [TypesettingTools/Aegisub 40ab764](https://github.com/TypesettingTools/Aegisub/tree/40ab764f720b443eed945b6de6cb471ce433c9f2). Compare the [subtitle interface](https://github.com/TypesettingTools/Aegisub/blob/40ab764f720b443eed945b6de6cb471ce433c9f2/src/auto4_lua_assfile.cpp) and [karaoke parsing](https://github.com/TypesettingTools/Aegisub/blob/40ab764f720b443eed945b6de6cb471ce433c9f2/src/ass_karaoke.cpp) with the [SEA adapter](../../app/src/main/assets/automation.lua).

The bundled [library files](../../app/src/main/assets/automation) include karaskel, karaskel-auto4, utils, utils-auto4, unicode and cleantags from the [upstream include directory](https://github.com/TypesettingTools/Aegisub/tree/40ab764f720b443eed945b6de6cb471ce433c9f2/automation/include). License notices remain in each file. SEA implements its own aegisub.util subset and Android measurement service. No upstream autoload macros are shipped.

## Reproduce the compatibility checks

Use only the trusted pinned revision. Run these from the SEA repository root with Node.js 18+ and Git.

~~~sh
git clone --filter=blob:none --sparse https://github.com/TypesettingTools/Aegisub.git ../aegi-ref
git -C ../aegi-ref sparse-checkout set automation
git -C ../aegi-ref checkout 40ab764f720b443eed945b6de6cb471ce433c9f2
node tools/check-api-1.mjs
node tools/check-api-2.mjs
node tools/check-automation.mjs ../aegi-ref
~~~

| Upstream autoload file | Assertion / ما يفحصه الاختبار |
|---|---|
| strip-tags.lua | Remove overrides · إزالة الوسوم |
| macro-1-edgeblur.lua | Insert edge blur · إضافة وسم التمويه |
| macro-2-mkfullwitdh.lua | Convert Latin characters · تحويل الحروف إلى عرض كامل |
| cleantags-autoload.lua | Execute the macro with a paired filter · تنفيذ الماكرو مع تسجيل المرشح |
| karaoke-auto-leadin.lua | Extend the second cue · تقديم بداية السطر الثاني |
| kara-templater.lua | Expand a syllable template and expression · توليد سطور من قالب مقاطع وتعبير حسابي |

The [Node suite](../../tools/check-automation.mjs) uses actual upstream source with a synthetic document and deterministic mock text metrics. The [Android suite](../../app/src/androidTest/kotlin/com/subtitleedit/android/ExtensionsUiTest.kt) also runs the six macros in the playback workflow using test-only assets. A separate fixture checks ZIP handling, Android text measurement, Arabic syllables, comments and unchanged original content. These tests do not establish pixel parity or full compatibility.

تستخدم اختبارات Node ملفات المصدر الفعلية ووثيقة صغيرة بقياسات تجريبية. يشغّل فحص Android preview الملفات الستة نفسها داخل حزمة الاختبار فقط. يختبر المحاكي أيضًا القياس والنص العربي والأرشيف والتعليقات بمثال مستقل. لا يعني نجاح هذه الحالات أن جميع السكربتات أو الخطوط ستعمل بالنتيجة نفسها.
