# Cliento | کلاینتو

**Cliento (کلاینتو)** یک اپلیکیشن بومی اندروید (Kotlin + Jetpack Compose + Material 3) برای مدیریت شخصی مشتریان (CRM) است که **۱۰۰٪ آفلاین** کار می‌کند.

---

## ویژگی‌های کلیدی

- **کاملاً آفلاین و بدون مجوز حساس**: بدون `INTERNET`، بدون `SEND_SMS`، بدون `READ_CONTACTS` و بدون دسترسی گسترده به حافظه.
- **سازگار با سپر امنیتی گوگل (Play Protect Friendly)**: کمترین سطح دسترسی، بدون کد داینامیک، امضای استاندارد APK (پشتیبانی از v1/v2/v3).
- **زبان پیش‌فرض فارسی (RTL)** + پشتیبانی کامل از **انگلیسی (LTR)** با تغییر آنی در تنظیمات.
- **پوسته (Theme)**: مطابق سیستم (پیش‌فرض)، روشن، تاریک.
- **واحد پولی**: تومان (پیش‌فرض) و ریال — قابل انتخاب در تنظیمات.
- **مدیریت کامل مشتریان**: افزودن، ویرایش، حذف نرم (بازیافت)، بازیابی، حذف دائمی، جلوگیری از شماره تکراری، نرمال‌سازی ارقام فارسی/عربی و شماره‌های ایران (`+98`, `0098`, `98`, `9xx`).
- **جستجو و فیلتر پیشرفته روی SQLite/Room**: با `Paging 3` و ایندکس‌های دیتابیس (بدون بارگذاری کل جدول در حافظه).
- **دو حالت نمایش**: کارت مدرن (Modern Cards) و لیست فشرده (Compact List) با ذخیره ترجیح کاربر.
- **گروه‌ها و برچسب‌ها**: گروه‌های خودکار + گروه‌های سفارشی + برچسب‌های رنگی + عملیات گروهی.
- **پیامک ایمن و شفاف**: فقط از طریق `ACTION_SENDTO` و برنامه پیامک پیش‌فرض گوشی؛ بدون ارسال مخفی و بدون گزارش دروغین تحویل پیام.
- **ابزارهای داده**: ورود و خروج اکسل (`.xlsx`) با موتور سبک و بدون وابستگی سنگین + پیش‌نمایش و مدیریت تکراری‌ها + پشتیبان‌گیری و بازیابی کامل JSON با اعتبارسنجی `SHA-256`.
- **تاریخچه عملیات**: ثبت و جستجوی زمان‌دار تمامی تغییرات.
- **داشبورد آماری**: کل مشتریان، خریداری شده، خریداری نشده، مجموع خرید، نرخ تبدیل، آمار گروه‌ها و عملیات اخیر.

---

## ساخت APK از طریق GitHub Actions (بدون نیاز به Android Studio)

1. به تب **Actions** در مخزن گیت‌هاب بروید.
2. آخرین اجرای موفق **Cliento Android CI** را باز کنید.
3. از بخش **Artifacts** فایل‌های زیر را دانلود کنید:
   - `Cliento-debug-apk`
   - `Cliento-release-apk`
   - `Cliento-reports` (نتایج تست واحد و Lint)
4. فایل `.apk` را روی گوشی اندرویدی خود نصب کنید.

### انتشار نسخه جدید (Versioned Release)

```bash
git tag v1.0.0
git push origin v1.0.0
```

پس از push تگ، GitHub Actions به صورت خودکار APKها را می‌سازد و یک Release جدید منتشر می‌کند.

### امضای اختصاصی Release APK (اختیاری ولی پیشنهادی)

برای حذف کامل هشدارهای امضای تستی در Google Play Protect، این ۴ Secret را در تنظیمات مخزن (`Settings → Secrets and variables → Actions`) اضافه کنید:

- `CLIENTO_KEYSTORE_BASE64`: محتوای فایل `.jks` تبدیل‌شده به Base64
- `CLIENTO_KEYSTORE_PASSWORD`: رمز Keystore
- `CLIENTO_KEY_ALIAS`: نام Alias
- `CLIENTO_KEY_PASSWORD`: رمز Key

---

## ساختار پروژه

```text
ClientoApp/
├── .github/workflows/android-ci.yml
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/
│       │   └── java/com/cliento/crm/
│       │       ├── core/util/        # DigitUtils, PhoneNormalizer, CurrencyFormatter, DateUtils, CustomerValidator
│       │       ├── data/local/       # Room Entities, DAOs, Relations, QueryBuilder, Database
│       │       ├── data/io/          # XlsxCodec, CustomerExcelMapper, BackupCodec
│       │       ├── data/preferences/ # DataStore Preferences
│       │       ├── data/repository/  # ClientoRepository
│       │       └── ui/               # Theme, i18n (FA/EN), ViewModel, Nav, 5 Screens + Editor/Detail/History
│       └── test/java/com/cliento/crm/ # Unit tests
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```
