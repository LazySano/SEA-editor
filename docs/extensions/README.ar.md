# تطوير إضافات SEA Editor · API 1

[استيراد Lua وتطوير إضافات Studio · API 2](STUDIO.ar.md)

[English](README.md) · [سياسة التوافق](COMPATIBILITY.md)

## من الاستيراد إلى التراجع

1. افتح نسخة من مشروعك. من الأدوات اختر الإضافات ثم استيراد إضافة وحدّد ملف ‎.sea.json. راجع المعرّف والإصدار والصلاحيات قبل التثبيت. يكتب المطوّر اسم الناشر بنفسه، فتحقق من مصدر الملف.
<p><img width="30%" src="images/menu.png" alt="menu"> <img width="30%" src="images/library.png" alt="library"> <img width="30%" src="images/install.png" alt="install"></p>
2. اضغط تشغيل واختر سطرًا واحدًا في البداية. عدّل القيم ثم اضغط معاينة. في مشروع ASS يعرض libass الطبقات الجديدة وحدها. اسحب شريط الوقت لمراجعة الحركة.
<p><img width="30%" src="images/installed.png" alt="installed"> <img width="30%" src="images/controls.png" alt="controls"> <img width="30%" src="images/preview.png" alt="preview"></p>
3. في اختبار المحاكي المحلي تحرّكت اللوحة يمينًا. أضاف التطبيق سطرين بين 1000 و5000 مللي ثانية مع الاحتفاظ بالحوار. أعاد التراجع السطر الوحيد. يمكنك تعطيل الأداة أو إزالتها من القائمة. الإضافة الظاهرة في الصور خاصة بالاختبار المحلي.
<p><img width="30%" src="images/motion.png" alt="motion"> <img width="30%" src="images/applied.png" alt="applied"> <img width="30%" src="images/undo.png" alt="undo"></p>

## صمّم العقد قبل كتابة الشيفرة

حدّد نتيجة واحدة قابلة للمراجعة وأقل صلاحية تحتاجها. استخدم JavaScript متزامنًا داخل عزل أندرويد. لا تتوفر واجهات DOM أو الملفات أو تحميل حزم Lua. يفشل التشغيل إذا افتقد WebView إمكانات العزل المطلوبة. استخدم نسخة احتياطية واختبر دون شبكة أولًا.

أنشئ manifest.json بالهيكل التالي، واكتب في main.js جسم دالة صارمة يعيد البيانات مباشرة عبر return. للتأكد من مسار التوقيت قبل تعديل القيم جرّب `return cues.map(({startMs,endMs}) => ({startMs,endMs}))`. الناتج مطابق للأصل. شغّل الأوامر من جذر المستودع باستخدام Node.js 18 أو أحدث. تفحص الأداة البنية والصياغة وتكتب ملفًا جديدًا. الأمر الثاني يختبر عقد المنصة. اختبر منطقك داخل التطبيق أيضًا.

~~~json
{
  "api": 1, "id": "org.example.tool", "version": 1,
  "name": "Tool", "nameAr": "أداة", "author": "Your name",
  "description": "Describe the effect and scope",
  "descriptionAr": "حدّد الأثر والنطاق",
  "engine": "timing", "permissions": ["timing.write"],
  "controls": [{"key":"offset","label":"Offset (ms)","labelAr":"الإزاحة (مللي ثانية)","min":-500,"max":500,"initial":0}]
}
~~~

~~~sh
node tools/sea-pack.mjs manifest.json main.js tool-v1.sea.json
node tools/check-api-1.mjs
~~~

[JSON Schema](api-1.schema.json) · [Packager](../../tools/sea-pack.mjs) · [Helpers](../../app/src/main/assets/sea-api-1.js)

~~~js
// API 1 · input shape
project = {api:1, format:"ASS", width:1920, height:1080, styles:["Default"], positionMs:1500}
cues = [{index:7, startMs:1000, endMs:2000, parts:["SEA"], style:"Default", layer:0,
         syllables:[{text:"SEA", startMs:1000, endMs:1200, tag:"k"}]}]
options = {offset:0}
response = null
~~~

| engine | permissions | Output / ناتج توضيحي |
|---|---|---|
| javascript | ["text.write"] | `[["SEA"]]` |
| timing | ["timing.write"] | `[{"startMs":1010,"endMs":2010}]` |
| ass-layers | ["ass.generate"] | `[{"source":7,"layer":1,"x":960,"y":540,"text":"SEA"}]` |

### ASS · [LayerApi.kt](../../app/src/main/kotlin/com/subtitleedit/android/extensions/LayerApi.kt)

| Field / الحقل | Range / المجال |
|---|---|
| x, y, to [x,y], clip [left,top,right,bottom] | −16384…16384 |
| anchor, layer | 1…9 (default 5), 0…999 |
| text / polygon | 1…512 chars / 3…64 × [x,y] (−4096…4096) |
| fade [inMs,outMs] | 0…60000 each, sum ≤ duration |
| color, outlineColor, alpha | #RRGGBB, #RRGGBB, 0…255 |
| size, border, shadow, blur | 1…320, 0…30, 0…30, 0…12 |
| scaleX, scaleY | 1…400 % |
| rotation, endRotation, rotateX, rotateY | ±3600°, ±3600°, ±360°, ±360° |

~~~js
sea.clamp(n, low, high)
sea.lerp(a, b, t)
sea.smooth(t)
sea.bezier(a, b, c, d, t)
sea.rgb(r, g, b)
sea.rotate(x, y, degrees)
sea.slices(cue, count) // [{source, startMs, endMs, t, next}, ...]
~~~

## كيف تستخدم البيانات؟

- استخدم معرّفًا ثابتًا بحروف إنجليزية صغيرة مثل org.example.tool. ارفع version عند كل تحديث. أضف حتى 8 منزلقات بمفاتيح مستقلة وحدود صحيحة بين ‎−16384 و16384 وقيمة initial داخلها. يقرأ السكربت القيمة من options.offset.
- يمثّل index رقم السطر في المشروع بدءًا من 1. قد يختلف عن ترتيبه في المصفوفة مع التحديد وتجاوز الرسوم والأسطر الخالية. الوقت بالمللي ثانية. اقرأ أبعاد المشروع من PlayRes ومقاطع الكاريوكي من syllables، وتوقّع مصفوفة فارغة.
- للنص أعد نفس عدد الأسطر والأجزاء بترتيبها. حافظ على الأجزاء غير الفارغة وتجنّب إدخال الوسوم وفواصل الأسطر. يتولى المحرّر استعادة التنسيق. للتوقيت أعد عنصرًا لكل سطر، من صفر حتى 359999990 بمدة دنيا 10 مللي ثانية في ASS وواحدة في SRT وVTT. يسمح ASS أيضًا باختيار style موجود وlayer.
- لإنشاء لوحة، احسب الإحداثيات نسبة إلى العرض والارتفاع. اربط source برقم السطر، وحدّد layer وx وy وأحد الحقلين text أو polygon. استخدم نصًا عاديًا دون أقواس معقوفة أو شرطة عكسية. اجعل startMs وendMs ضمن السطر الأب أو اتركهما لوراثة توقيته. استخدم to للحركة وclip لمستطيل قصّ صالح. قسّم الزمن عبر slices إلى 1–300 مقطع مدة كل منها 10 مللي ثانية على الأقل. استخدم t وnext للحساب فقط وأعد الحقول المسموحة. الحد 300 طبقة إجمالًا. التشغيل المتكرر قد يضيف نسخًا أخرى.
- حد الحزمة والناتج 128 KiB لكل منهما. قسّم المشاريع إلى دفعات حتى 500 سطر و64 ألف محرف و8192 محرفًا للسطر. تجنّب الحلقات الطويلة، فمهلة التقييم خمس ثوانٍ.

## تكامل خدمة خارجية

أضف network.post آخر عنصر في permissions وحدّد endpoint ثابتًا مثل https://example.org/translate دون منفذ أو استعلام أو بيانات دخول. مرّر request.js وسيطًا أخيرًا بعد اسم ملف الإخراج. يعيد جسم الدالة كائن JSON بالحد الأدنى من النصوص. بعد موافقة المستخدم يرسل المضيف طلب POST واحدًا ويشغّل main.js في عزل جديد مع response. تحقّق من ترتيب النتائج وعددها وارفض الرد الناقص. لا تضع مفتاحًا في الحزمة. يرسل المضيف رمز Bearer الاختياري إلى الخدمة، لذا يجب الوثوق بها. التراجع عن التحرير لا يسحب بيانات أرسلتها.

## قبل نشر إضافتك

اختبر العربية المختلطة بالإنجليزية والوسوم والكاريوكي وحدود المنزلقات وتحديد أسطر متباعدة. جرّب رفض الإرسال وانقطاع الشبكة واستجابة ناقصة. راجع المعاينة ثم التطبيق والتراجع وإعادة فتح نسخة مصدّرة. وثّق الإصدار والأذونات وسياسة البيانات والقيود. عند رفض ملف راجع المخطط والصلاحيات وترتيبها ورقم الإصدار. إذا تغيّر المشروع أعد المعاينة.
