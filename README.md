# عاداتي | Adaty

**رابط التحميل المباشر الدائم من المستودع (يعمل فوراً بعد المزامنة — الإصدار الحالي `v3.5` Build `25`):**
[تحميل Adaty.apk مباشرة](https://github.com/Kett45/K/raw/main/releases/Adaty.apk)
https://github.com/Kett45/K/raw/main/releases/Adaty.apk

**رابط التحميل من GitHub Releases (الاسم الثابت بدون 404 بعد اكتمال البناء التلقائي):**
[تحميل أحدث إصدار من Releases](https://github.com/Kett45/K/releases/latest/download/Adaty.apk)
https://github.com/Kett45/K/releases/latest/download/Adaty.apk

**صفحة الإصدارات (لمتابعة كل النسخ وملاحظات البناء):**
https://github.com/Kett45/K/releases

## حل تعليق «جارٍ التثبيت» ثم الفشل (أندرويد 12–15)
1. **تأكد من عدم وجود نسخة مخفية بتوقيع مختلف:** افحص **المجلد الآمن (Secure Folder)** أو **ملف العمل (Work Profile)** أو **المرسل المزدوج** واحذف أي نسخة قديمة من «عاداتي» (بدون تفعيل خيار الاحتفاظ ببيانات التطبيق).
2. **تحرير مثبّت الحزم العالق:** افتح **الإعدادات ← التطبيقات ← عرض تطبيقات النظام ← مثبّت الحزم (Package installer) ← التخزين ← مسح الذاكرة المؤقتة**، ثم **أعد تشغيل الهاتف**.
3. **أمان النظام أثناء التثبيت اليدوي:** على هواتف Samsung تحقق مؤقتاً من **الحظر التلقائي (Auto Blocker)** أو إشعار فحص **Google Play Protect**.
4. **تثبيت التوقيع نهائياً:** أضف الأسرار الأربعة أدناه في GitHub ليبقى توقيع كل تحديث مطابقاً ولا يتغيّر أبداً.

## قاعدة البيانات الحالية (جاهزة بالفعل)
- **مشروع Firebase:** `gen-lang-client-0007824663`
- **معرّف التطبيق (`applicationId`):** `com.aistudio.adaty.k9m4vx`
- **بصمة التوقيع المسجلة (`SHA-1`):** `CF:E4:BF:E4:70:65:54:F1:71:AB:C7:7C:B7:21:FE:31:EA:BD:F0:28`

> إذا ظهر داخل التطبيق **`Firebase fehlt`** أو **`Nur Offline-Modus`** فهذا يعني أن نسخة APK المبنية على GitHub لم تجد الأسرار أدناه أثناء البناء.

## إعداد الأسرار في GitHub (لتفعيل تسجيل الدخول والمزامنة في رابط التحميل)

1. صدّر المشروع من AI Studio كملف **ZIP** وفك الضغط عنه على جهازك.
2. افتح إعدادات المستودع على GitHub:
   **Settings → Secrets and variables → Actions → New repository secret**
3. أضف الأسرار الأربعة التالية:

| اسم السر | القيمة |
| --- | --- |
| `GOOGLE_SERVICES_JSON_BASE64` | ناتج تحويل `app/google-services.json` إلى Base64 |
| `KEYSTORE_BASE64` | ناتج تحويل `debug.keystore` (أو مفتاح الإصدار `my-upload-key.jks`) إلى Base64 |
| `STORE_PASSWORD` | `android` (إذا استخدمت `debug.keystore`) أو كلمة مرور مفتاح الإصدار |
| `KEY_PASSWORD` | `android` (إذا استخدمت `debug.keystore`) أو كلمة مرور المفتاح (`key`) |

### أوامر استخراج Base64 محلياً (دون رفع الملفات للمستودع)

على Linux / macOS:
```bash
base64 -w 0 app/google-services.json
base64 -w 0 debug.keystore
```

على Windows PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app/google-services.json"))
[Convert]::ToBase64String([IO.File]::ReadAllBytes("debug.keystore"))
```

### بعد إضافة الأسرار (خطوة مهمة)
اذهب إلى **GitHub → Actions → Build & Publish Adaty APK → Run workflow** لإعادة بناء وتحديث `releases/Adaty.apk` وملف الإصدار الثابت `Adaty.apk` (`v3.5 · 25`) مع تفعيل تسجيل الدخول بحساب Google والمزامنة السحابية.

- **ملاحظة `SHA-1`:** إذا استخدمت مفتاح إصدار جديد (`my-upload-key.jks`) بدلاً من `debug.keystore`، استخرج بصمته بأمر `keytool -list -v -keystore my-upload-key.jks` وأضفها في **Firebase Console → Project Settings → Your apps → Android (`com.aistudio.adaty.k9m4vx`) → Add fingerprint**.

## التحقق من التفعيل
- **داخل التطبيق:** افتح **الإعدادات**؛ ستجد شارة **`v3.5 · 25`** أعلى الصفحة، وداخل بطاقة الحساب ستظهر **`Firebase bereit`** (أو **`Verbunden`** بعد تسجيل الدخول) بدلاً من **`Firebase fehlt`**.
- **في GitHub Actions:** افتح ملخص آخر تشغيل وتأكد أن `Firebase Config` ليست `missing_local_only` وأن `Version` هي **`v3.5 (build 25)`**، ثم حمّل النسخة من رابط **Direct Downloads (No Cache)** في ملخص التشغيل أو من **Releases → Latest**.
