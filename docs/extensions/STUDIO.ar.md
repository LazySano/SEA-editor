# من Aegisub إلى SEA Editor

[English](STUDIO.md) · [دليل الإضافات السابقة](README.ar.md)

## تشغيل ملف Lua دون برمجة

1. افتح نسخة من ملف ASS. حدّد سطرًا ثم افتح قائمة الأدوات ← الإضافات ← استيراد إضافة. اختر ملف ‎.lua النصي نفسه من مدير الملفات. لا تغيّر امتداده. إذا كان مضغوطًا فك الضغط أولًا.
2. يفحص التطبيق تسجيل الأوامر في بيئة معزولة ويجهّز حزمة داخلية محلية. لا يغيّر الملف الأصلي. راجع اسم الأمر والصلاحيات. يمكن للتعديل على نمط مشترك تغيير سطور خارج التحديد.

<p><img width="30%" src="images/lua-home.png" alt="lua-home"> <img width="30%" src="images/lua-install.png" alt="lua-install"> <img width="30%" src="images/lua-installed.png" alt="lua-installed"></p>

3. اضغط تثبيت ثم تشغيل. إذا ظهرت عدة أوامر، اختر واحدًا. ابدأ بالمحدّد واضغط معاينة. إذا ظهر نموذج، أدخل القيم واختر زر المتابعة ثم اضغط معاينة مرة أخرى.

<p><img width="30%" src="images/lua-command.png" alt="lua-command"> <img width="30%" src="images/lua-form.png" alt="lua-form"></p>

4. راجع السطور القديمة والجديدة وتعديلات الأنماط. اضغط تطبيق التغييرات ثم جرّب التراجع قبل حفظ نسخة منفصلة. الصور من اختبار محلي، وملف الاختبار غير موزّع.

<p><img width="30%" src="images/lua-diff.png" alt="lua-diff"> <img width="30%" src="images/lua-applied.png" alt="lua-applied"> <img width="30%" src="images/lua-undo.png" alt="lua-undo"></p>


## هل تحتاج إلى تحويل إضافات SEA القديمة؟

تعمل حزم API 1 بمسارها السابق. في تجربة المحاكي ثبّتنا الحزمة القديمة بجانب ماكرو Lua، ثم أعدنا تشغيل معاينة الطبقات عبر libass دون تغيير الحزمة.

<p><img width="30%" src="images/lua-both.png" alt="lua-both"> <img width="30%" src="images/lua-legacy.png" alt="lua-legacy"></p>

## كيف أعرف سبب التعثّر؟

| ما تراه | ماذا تفعل؟ |
|---|---|
| اسم مكتبة ناقصة عند الاستيراد | اضغط إضافة مكتبات Lua واختر كل ملفات المكتبات الموثوقة المطلوبة معًا، دون الملف الرئيسي. يبحث require("foo") عن foo.lua وrequire("a.b") عن a.b.lua. |
| سجل الأمر ثم فشلت المعاينة | بعض السكربتات تطلب مكتبات أثناء التشغيل أو تحتاج دالة من برنامج سطح المكتب. أرسل اسم الدالة ورسالة الخطأ للمطوّر دون مشاركة مشروعك. |
| لم يظهر أمر | يلزم ماكرو يسجّل نفسه عبر aegisub.register_macro. ملفات المكتبات وحدها ومرشحات التصدير ليست أوامر. |
| طلب إصدار أحدث | الاستيراد المتكرر للملف نفسه يحتفظ بالإصدار المثبّت. التعديلات في المصدر تنشئ معرّفًا مستقلًا. |
| نتيجة كبيرة أو غير صالحة | قلّل التحديد وتحقق من ترويسة V4+ القياسية وتوقيت السطور واستخدام UTF-8. |
| توقف العزل | تحقق من تحديث Android System WebView ودعم الجهاز للعزل. |

### حدود نقل السكربتات

المفسّر Fengari ينفّذ Lua 5.3 داخل بيئة معزولة. هذا مسار توافق جزئي مع Automation 4. يدعم تسجيل عدة أوامر والتحقق من التحديد وقراءة الصفوف وتعديلها وإضافة السطور وإدراجها وحذفها ونقطة تراجع واحدة. تتوفر نسخة محدودة من utils وunicode ونافذة إدخال واحدة. لا يُضمن عمل سكربتات LuaJIT وFFI أو المكتبات الثنائية أو MoonScript أو الوصول المباشر للنظام أو قراءة الخطوط وقياس النص في Aegisub. لا تتوفر karaskel كاملة تلقائيًا. يتلقى الماكرو أنماط المشروع والحوار المحدد فقط. لا توجد صفوف معلومات أو تعليقات قابلة للتحرير. video_size يعيد أبعاد المشروع. لا توجد ملفات فيديو أو مسارات جهاز تحت تصرف Lua.

## تطوير أدوات جديدة

احتفظ بإضافات API 1 كما هي. استخدم Studio إذا احتجت الوصول إلى مدخلات أوسع. ضع بيانات الحزمة في manifest.json وجسم الدالة المتزامن في main.js ثم نفّذ أوامر الحزم من جذر المستودع. اسمح فقط بما تحتاجه بعد ass.write. لا يُسمح بالشبكة في هذا المسار. لا تستخدم نسخ بيانات المستخدم في السجلات.

### Studio · API 2

[JSON schema](api-2.schema.json) · [Host](../../app/src/main/kotlin/com/subtitleedit/android/extensions/Studio.kt) · [JavaScript SDK](../../app/src/main/assets/sea-api-2.js)

~~~json
{
  "api": 2, "engine": "studio",
  "id": "org.example.studio", "version": 1,
  "name": "Title", "author": "Publisher",
  "description": "Describe the edits and required inputs",
  "permissions": ["ass.write"]
}
~~~

~~~sh
node tools/sea-pack.mjs manifest.json main.js tool.sea.json
node tools/check-api-1.mjs
node tools/check-api-2.mjs
~~~

~~~js
// Input reference · مرجع المدخلات
input.project     // api, width, height, positionMs, styles, format
input.selection   // [2,3,...]  one-based row indices
input.options     // {key: integer}
input.rows        // style[], dialogue[] in one array
input.media       // approved snapshots only
input.answer      // {button,values} after one form
// Return the complete rows array · أعد جميع الصفوف
return {rows: input.rows}
~~~

| Permission | Input | Shape |
|---|---|---|
| ass.write | input.rows | style + dialogue |
| frames.read | input.media.frames | [frame(t), frame(t+100ms)] |
| ocr.read | input.media.ocr | [Japanese, Latin] |
| audio.read | input.media.peaks | 480 peaks / 2000 ms |
| file.read | input.media.file | UTF-8 |
| model.read | input.media.model | JSON |

~~~js
studio.pixel(frame, x, y)            // [r,g,b]
studio.track(a,b,x,y,8)              // {x,y,error} or null
studio.infer(model, features)        // number[]
// Model layout · بنية النموذج
({layers:[{weights:[[1,2]],bias:[0],activation:"relu"}]})
// Optional first response · نموذج اختياري
({prompt:{fields:[{class:"edit",name:"label",label:"Text",text:""}],buttons:["OK","Cancel"]}})
~~~

| class | Fields |
|---|---|
| dialogue | text, start_time, end_time, style, layer, actor, effect, margin_l, margin_r, margin_t, comment=false |
| style | name, fontname, fontsize, color1…color4, bold, italic, underline, strikeout, scale_x, scale_y, spacing, angle, borderstyle, outline, shadow, align, margin_l, margin_r, margin_t, encoding |

[Automation 4 interface](https://aegisub.org/docs/latest/automation/lua/subtitle_file_interface/) · [SEA adapter](../../app/src/main/assets/automation.lua) · [Fengari 0.1.5](https://github.com/fengari-lua/fengari) · [ML Kit](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)

### ضوابط الاستخدام

- ابدأ من نسخة للصف المطلوب مع الاحتفاظ بكل الحقول. أرقام selection تبدأ من واحد، لذلك اقرأ input.rows[i-1]. تحفظ وسوم ASS كما هي. استخدم فاصل ASS النصي بدلاً من سطر فعلي. اترك توقيتًا موجبًا لا يقل عن 10 مللي ثانية. احتفظ بنمط صالح لكل حوار. الهامش الرأسي من margin_t. النمط يتبع صيغة V4+ القياسية. السطور المعادة تحل محل المحددة بالترتيب وتضاف الزيادة بعد آخر موضع محدد. لا تحذف جميع سطور المشروع.
- الحد 500 سطر مصدر، و300 إضافة، و256 نمطًا و8192 محرفًا للسطر. الحزمة بكل مكتباتها والنتيجة لكل منهما حد 128 KiB. حتى 12 ملف مكتبة. تقييم السكربت خمس ثوانٍ. اختبر على نسخة صغيرة وأعد فتح التصدير في مشغل يدعم libass.
- تُلتقط عينتان قرب موضع الفيديو الحالي بعرض 160 بكسل. إحداثيات البكسلات تبدأ بالصفر. احسب موضع اللوحة في ASS بضرب الإحداثيات في نسبة أبعاد المشروع إلى أبعاد العينة. التتبع يقارن رقعة 5×5 بنطاق بحث حتى 32 بكسل. اختر نقطة تبعد بكسلين عن الحافة وراجع الخطأ. قد تختلف الإطارات الفعلية حسب الترميز. تتوفر قراءة يابانية ولاتينية للصورة وموجة صوتية لثانيتين حسب دعم فك الترميز.
- يختار المستخدم ملف نص أو نموذج JSON بحد 128 KiB لكل ملف، ولا تمنح الإضافة وصولًا شاملًا للتخزين. يدعم الاستدلال المحلي طبقات كثيفة بمصفوفة أوزان لكل مخرج وانحياز ودوال linear وrelu وsigmoid وtanh. لا يدعم تحميل ملفات تشغيل أصلية أو نماذج لغوية كبيرة بهذا المسار.
- للنموذج المخصص أعد prompt أولًا ثم اقرأ input.answer.values عند إعادة التشغيل. القيم نصوص. افحص زر الإلغاء. يدعم حتى 24 عنصرًا و6 أزرار من خلال label وedit وtextbox وintedit وfloatedit وdropdown وcheckbox وcolor وalpha. يحدد التطبيق التخطيط، والألوان حقول نصية. لا تُدخل أسرارًا في النموذج. اختبر رفض الوصول وإلغاء النماذج والتراجع والتوافق مع كل تحديث.
