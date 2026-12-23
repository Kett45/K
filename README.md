# عاداتي | Adaty

**أحدث نسخة APK (يُحدَّث تلقائياً بعد نجاح GitHub Actions):**
https://github.com/Kett45/K/raw/main/releases/Adaty.apk

**الإصدار الحالي في الشفرة:** `v2.7` (Build `18`)

## إعداد الأسرار في GitHub (لتفعيل التوقيع الثابت وتسجيل الدخول السحابي)

اذهب إلى مستودع GitHub ثم:
**Settings → Secrets and variables → Actions → New repository secret**

أضف الأسرار التالية:

| اسم السر | المصدر |
| --- | --- |
| `GOOGLE_SERVICES_JSON_BASE64` | ناتج تحويل ملف `app/google-services.json` إلى Base64 |
| `KEYSTORE_BASE64` | ناتج تحويل مفتاح التوقيع (`my-upload-key.jks` أو `debug.keystore`) إلى Base64 |
| `STORE_PASSWORD` | كلمة مرور مفتاح التوقيع |
| `KEY_PASSWORD` | كلمة مرور المفتاح (`key`) داخل ملف التوقيع |

### طريقة تحويل الملفات إلى Base64 محلياً (دون رفعها للمستودع)

على Linux / macOS:
```bash
base64 -w 0 app/google-services.json
base64 -w 0 my-upload-key.jks
```

على Windows PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app/google-services.json"))
[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))
```

### ملاحظة مهمة حول تسجيل الدخول بحساب Google (`SHA-1`)
- إذا استخدمت مفتاح إصدار جديد للمتجر (`KEYSTORE_BASE64`)، استخرج بصمته وأضفها في **Firebase Console → Project Settings → Your apps → Android (`com.aistudio.adaty.k9m4vx`) → Add fingerprint**:
```bash
keytool -list -v -keystore my-upload-key.jks
```
- يطبع GitHub Actions تلقائياً بصمة `SHA1:` وحالة Firebase ورقم الإصدار في ملخص كل بناء داخل تبويب **Actions**.

## التحقق من تحديث النسخة
- **على GitHub:** بعد نجاح تشغيل سير العمل `Build & Publish Adaty APK`، يتحول المؤشر للأخضر ويتم تحديث الملف `releases/Adaty.apk` تلقائياً على فرع `main`، فيقوم الرابط المباشر أعلاه بتنزيل أحدث نسخة.
- **داخل التطبيق:** افتح تبويب **الإعدادات**؛ ستجد الشارة **`v2.7 · 18`** بجوار العنوان مباشرة وفي التذييل السفلي.
