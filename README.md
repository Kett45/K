# عاداتي | Adaty

**أحدث نسخة APK (يُحدَّث تلقائياً بعد نجاح GitHub Actions):**
https://github.com/Kett45/K/raw/main/releases/Adaty.apk

**الإصدار الحالي في الشفرة:** `v2.7` (Build `18`)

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
اذهب إلى **GitHub → Actions → Build & Publish Adaty APK → Run workflow** لإعادة بناء `releases/Adaty.apk` مع تفعيل تسجيل الدخول بحساب Google والمزامنة السحابية.

- **ملاحظة `SHA-1`:** إذا استخدمت مفتاح إصدار جديد (`my-upload-key.jks`) بدلاً من `debug.keystore`، استخرج بصمته بأمر `keytool -list -v -keystore my-upload-key.jks` وأضفها في **Firebase Console → Project Settings → Your apps → Android (`com.aistudio.adaty.k9m4vx`) → Add fingerprint**.

## التحقق من التفعيل
- **داخل التطبيق:** افتح **الإعدادات**؛ ستجد شارة **`v2.7 · 18`** أعلى الصفحة، وداخل بطاقة الحساب ستظهر **`Firebase bereit`** (أو **`Verbunden`** بعد تسجيل الدخول) بدلاً من **`Firebase fehlt`**.
- **في GitHub Actions:** افتح ملخص آخر تشغيل وتأكد أن `Firebase Config` ليست `missing_local_only`.
