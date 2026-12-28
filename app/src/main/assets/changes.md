## العربية

### النسخ الاحتياطي والاستعادة
- افتح الإعدادات ← النسخ الاحتياطي والاستعادة. اختر ما تريد حفظه من خمسة أقسام تشمل المشاريع المفتوحة والترجمة الحالية، والنسخ التلقائية، والخطوط، وإضافات Lua، والتفضيلات والتخطيطات والقاموس.
- احفظ ملف ZIP في مجلد تختاره أو شاركه مع تطبيق تخزين مثل Drive أو OneDrive دون ربط حساب. ملفات الفيديو وبيانات تسجيل الدخول السحابي لا تدخل ضمن النسخة.
- عند الاستعادة تفتح المشاريع في تبويبات جديدة ويبقى مشروعك النشط كما هو. أعد ربط الفيديو يدويًا. تُحفظ نسخة الترجمة المنفردة ضمن النسخ التلقائية.

### التخزين السحابي والجدولة
- اربط Google Drive أو Dropbox عبر المتصفح باستخدام OAuth وPKCE، أو اتصل بخادم WebDAV عبر HTTPS. يعرض التطبيق مسار الحفظ ويوفّر دليلًا للإعداد وخيار استعادة أحدث نسخة.
- جرّب النسخ اليدوي ثم اختر التكرار كل ٦ أو ١٢ أو ٢٤ ساعة. يمكنك قصر الرفع على شبكة غير محدودة. تتوقف الجدولة عند تغيير الحساب وتراعي حالة البطارية والاتصال.
- صُحّح رابط العودة من تسجيل الدخول إلى Google وتنسيق رفع الملفات إلى Drive. لكل عملية ملف مؤقت مستقل، ويتجنب التطبيق رفع نسخة فارغة فوق النسخة السابقة.

### حجم الواجهة والتحديثات
- اضبط مقياس العرض من ٧٠٪ إلى ١٤٠٪ دون تغيير إعدادات الجهاز. يحترم التطبيق حجم خط النظام ويطبّق المقياس مرة واحدة. يمكن تمرير خيارات القياس والجدولة على الشاشات الصغيرة.
- تظهر ملاحظات التحديث داخل التطبيق دون وسوم تنسيق GitHub. تظل التنبيهات التلقائية خاصة بمستودع LazySano، ويظل تصفّح إصدارات المصدر الأصلي يدويًا.

### قبل الاستعادة
- ملفات ZIP غير مشفّرة. اختر نسخة موثوقة واحفظ عملك قبل التأكيد، فقد تُستبدل الخطوط والإضافات والإعدادات المطابقة. يفحص التطبيق مسارات الملفات وأحجامها قبل الاستعادة. الحد ٤٠٩٦ ملفًا و٢٥٦ ميبيبايت بعد فك الضغط.
- الربط المباشر يتطلب معرّف عميل Google متوافقًا مع توقيع النسخة أو مفتاح تطبيق Dropbox. اختُبرت الاستعادة المحلية على المحاكي، ولم يُختبر الرفع والاسترجاع بحسابات سحابية حقيقية.

## English

### Backup and restore
- Open Settings → Backup and restore. Choose from five categories covering open projects and the current subtitle, autosaves, fonts, Lua extensions, and preferences including layouts and glossary entries.
- Save a ZIP to a folder you choose or share it with a storage app such as Drive or OneDrive without linking an account. Videos and cloud sign-in credentials are excluded.
- Restored projects open in new tabs while your active project stays selected. Relink videos manually. The standalone subtitle copy goes into autosaves.

### Cloud storage and scheduling
- Connect Google Drive or Dropbox through browser-based OAuth with PKCE, or use WebDAV over HTTPS. View the destination, follow the setup guide and restore the latest backup.
- Try a manual backup, then schedule uploads every 6, 12 or 24 hours. Optionally require an unmetered network. Scheduling stops when you switch accounts and respects battery and connectivity constraints.
- Fixed Google sign-in redirects and Drive multipart uploads. Separate temporary files prevent backup jobs from interfering with each other. Empty backups no longer overwrite the previous upload.

### Display and updates
- Adjust display scale from 70% to 140% without changing device settings. Scaling respects system font size and applies once. Scroll through scale and scheduling options on small screens.
- Release previews hide GitHub formatting tags. Automatic alerts remain exclusive to LazySano releases. Browsing upstream releases stays manual.

### Before restoring
- ZIP archives are unencrypted. Save your work and confirm only trusted backups. Matching fonts, extensions and preferences may be replaced. The app checks paths and sizes before restoring up to 4,096 entries and 256 MiB of expanded data.
- Direct sign-in requires a compatible Google OAuth client or a Dropbox app key. Local restore was tested on the emulator. Cloud uploads and restores have not been verified with live accounts.
