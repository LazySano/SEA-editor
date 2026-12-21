# API 1 · سياسة التوافق

يبقى api ثابتًا عند تحديث التطبيق أو زيادة version للإضافة. نحافظ على أسماء الحقول وأنواعها ووحدات الوقت وترتيب النتائج ودلالات الصلاحيات والدوال والتراجع. يجب أن تبقى الحزم القديمة الصالحة قابلة للتشغيل. أي توسعة داخل الإصدار اختيارية وتحافظ على السلوك السابق. عند الحاجة إلى تغيير كاسر نضيف إصدار واجهة مستقلًا ونبقي المسار السابق خلال الانتقال مع نشر دليل ترحيل وموعد الإيقاف قبل الحذف. لا نمنح صلاحية إضافية تلقائيًا. قد يلزم تعطيل سلوك غير آمن مع توثيق السبب.

## API 2 · Studio

يبقى API 1 مستقلاً. تعتمد حزم Studio على رقم 2 وصلاحيات معلنة. لا يُنقل سكربت قديم تلقائيًا بين الإصدارين. استيراد Lua يجهّز حزمة محلية ويستخدم مسار Automation 4 المحدود. اختبر التسجيل والتشغيل والنماذج والتراجع على نسخة من المشروع، فنجاح التسجيل لا يثبت توافق كل أمر.

API 1 remains independent. Studio packages explicitly opt into API 2 and its permissions. The local Automation 4 importer targets a documented subset. Keep registration and execution tests separate. Test dialogs, selection, permission denial, media and undo. Run `node tools/check-api-2.mjs` alongside the original suite.

## Maintainer checklist

Keep package version independent from api. Preserve valid API 1 inputs, outputs, field types, units, defaults, helpers, permission meanings and transaction semantics. Add optional capabilities only when existing packages retain their behavior. Introduce a separate API for breaking changes, keep both paths during migration and publish migration instructions and retirement dates before removal. Never widen existing grants silently. Document any safety exception.

1. Keep previous fixtures intact. Add regression cases for each change to the [contract suite](../../tools/check-api-1.mjs) and [Android unit tests](../../app/src/test/kotlin/com/subtitleedit/android/extensions/ExtensionTest.kt).
2. Run `node tools/check-api-1.mjs` and `./gradlew :app:testDebugUnitTest`.
3. Verify [sandbox execution, libass rendering, stale previews and undo](../../app/src/androidTest/kotlin/com/subtitleedit/android/ExtensionsUiTest.kt) before drafting through [SEA Android](../../.github/workflows/android.yml).
4. Review changes to the [schema](api-1.schema.json) against deployed packages. Device support, third-party code and external API availability remain independent risks.
