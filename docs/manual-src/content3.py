from lib import *
S = SECTIONS

S.append(section("structure", "ساختار پروژه", "نگهداری", "files tree map ساختار فایل",
 "هر فایل یک مسئولیت دارد. نقشه‌ی کامل‌تر در <code>docs/PROJECT_STATE.md</code> است.",
 code("tree", """
Kurd-Share/
├─ .github/workflows/build.yml     ساخت خودکار: تست + APK برای هر معماری
├─ scripts/make-keystore.sh        ساخت کلید امضا (بیرون از ریپو)
├─ gradle/libs.versions.toml       نسخه‌ی همه‌ی وابستگی‌ها (یک جا)
├─ settings.gradle.kts, build.gradle.kts, gradle.properties
├─ app/
│  ├─ build.gradle.kts             تنظیم برنامه، ABI، امضا از متغیر محیطی
│  └─ src/
│     ├─ main/
│     │  ├─ AndroidManifest.xml
│     │  ├─ kotlin/app/kurdshare/
│     │  │  ├─ MainActivity.kt                 تنها Activity (AppCompat)
│     │  │  ├─ core/i18n/AppLanguage.kt        زبان‌ها + تعویض زبان + RTL
│     │  │  ├─ KurdShareApplication.kt            شروع لاگ و ثبت کرش
│     │  │  ├─ core/log/                          AppLog، LogFileStore (چرخشی)، LogFormatter
│     │  │  ├─ core/diagnostics/                  CrashReporter، CrashStore، DiagnosticsReport
│     │  │  ├─ core/backup/                       BackupCodec (JSON)، BackupFileIo (SAF)
│     │  │  ├─ core/wifidirect/                   مجوزها، آمادگی، دستگاه‌ها، WifiDirectController، LinkController
│     │  │  ├─ core/pairing/                      HKDF، تبادل کلید، SecureCodec، FrameIO، PairingProtocol (خالص)
│     │  │  ├─ core/transfer/                     پیام‌ها، نام فایل، سرعت، TransferSession (خالص)
│     │  │  ├─ core/appbundle/                    فرمت .kurdapp، اعتبارسنجی، سازگاری (خالص)
│     │  │  ├─ data/files/                        انتخاب فایل (Uri) و ذخیره در Downloads
│     │  │  ├─ data/apps/                         فهرست برنامه‌ها، بسته‌ساز، نصب‌کننده، گیرنده‌ی نتیجه
│     │  │  ├─ nearby/                            NearbyHub، TransferCoordinator، سرویس و اعلان
│     │  │  ├─ data/settings/SettingsRepository.kt   ذخیره‌ی تم (DataStore)
│     │  │  └─ ui/
│     │  │     ├─ KurdShareApp.kt              ریشه: تم، نوار سیستم، زبان، ناوبری
│     │  │     ├─ theme/ColorTokens.kt         رنگ‌های HSL هر ۵ تم (فایل مرکزی)
│     │  │     ├─ theme/AppPalette.kt          مدل پالت + نگاشت به Material 3
│     │  │     ├─ theme/ThemeId.kt             شناسه‌ی ۵ تم
│     │  │     ├─ theme/Typography.kt          فونت Vazirmatn
│     │  │     ├─ theme/KurdShareTheme.kt      تم + جهت صفحه
│     │  │     ├─ navigation/                  Destination، Navigator، AppNavHost
│     │  │     ├─ components/                  ScreenScaffold، Cards، StateViews، UiState، Texts
│     │  │     ├─ home/HomeScreen.kt           خانه
│     │  │     ├─ settings/                    SettingsScreen، BackupScreen، AppearanceCard، ThemePreviewCard، ViewModelها
│     │  │     ├─ discovery/                   DiscoveryScreen، LinkPanel، TransferPanel، ReceivedAppPanel، ViewModel
│     │  │     ├─ apps/AppPickerScreen.kt      انتخاب برنامه برای ارسال
│     │  │     ├─ common/ContextExt.kt         ابزار کوچک مشترک
│     │  │     ├─ diagnostics/DiagnosticsScreen.kt  عیب‌یابی و گزارش
│     │  │     ├─ about/AboutScreen.kt         درباره
│     │  │     └─ dev/StatesPreviewScreen.kt   پیش‌نمایش حالت‌ها (از عیب‌یابی)
│     │  └─ res/
│     │     ├─ values, values-fa, values-ckb   ترجمه‌ها
│     │     ├─ font/                           Vazirmatn (Regular, Bold)
│     │     ├─ xml/locales_config.xml          زبان‌ها برای تنظیمات اندروید ۱۳+
│     │     └─ drawable, mipmap-*              آیکون خورشید ۲۱ زبانه
│     └─ test/                                 تست‌های واحد (ترجمه، کنتراست، زبان، تم)
├─ docs/
│  ├─ PROJECT_STATE.md             حافظه‌ی پروژه (اول از همه این را بخوان)
│  ├─ Manual.html                  همین راهنما (تولیدشده)
│  ├─ manual-src/                  منبع ساخت راهنما
│  └─ licenses/Vazirmatn-OFL.txt
├─ CHANGELOG.md
└─ README.md""") + callout("note", "پوشه‌های <code>ui/…</code> در مرحله‌های بعد زیاد می‌شوند و هر قابلیت پوشه‌ی جدا (مثلاً <code>transfer/</code>، <code>wifidirect/</code>) خواهد داشت.")))

S.append(section("gitflow", "گیت و GitHub برای کارهای تکراری", "نگهداری", "git github workflow rsync tag undo secret گیت",
 "هر نسخه‌ی جدید Claude یک ZIP کامل است. این‌ها روشی تمیز برای گذاشتنش روی ریپوی فعلی‌اند.",
 "<h3>گذاشتن ZIP جدید روی ریپو</h3>" + code("bash", """
cd ~/Projects
rm -rf /tmp/ks && mkdir /tmp/ks                              # پوشه‌ی موقت تمیز
unzip ~/Downloads/Kurd-Share-vX.Y.Z.zip -d /tmp/ks          # ZIP را در پوشه‌ی موقت باز می‌کند
rsync -avn --delete --exclude=.git /tmp/ks/Kurd-Share/ ~/Projects/Kurd-Share/   # فقط نشان می‌دهد چه چیزی عوض می‌شود (-n = بدون اجرا)
rsync -a --delete --exclude=.git /tmp/ks/Kurd-Share/ ~/Projects/Kurd-Share/     # واقعاً همگام می‌کند و فایل‌های حذف‌شده را هم پاک می‌کند
cd Kurd-Share
git status                       # فایل‌های تغییرکرده را نشان می‌دهد
git add .                        # همه را آماده‌ی کامیت می‌کند
git commit -m "vX.Y.Z: توضیح"    # ثبت نسخه
git push                         # ارسال به GitHub""") + callout("warn", "<code>--delete</code> فایل‌هایی را که در ZIP نیستند از پوشه‌ی پروژه پاک می‌کند. به همین دلیل اول یک بار با <code>-n</code> بزن و خروجی را نگاه کن.") +
 "<h3>کارهای پرکاربرد</h3>" + code("bash", """
git log --oneline -10            # ده کامیت آخر را نشان می‌دهد
git diff                         # تغییرات هنوز کامیت‌نشده را نشان می‌دهد
git tag v0.8.0 && git push --tags   # روی نسخه‌ی فعلی برچسب می‌گذارد و می‌فرستد
git reset --soft HEAD~1          # آخرین کامیت (پوش‌نشده) را برمی‌گرداند و تغییرات را نگه می‌دارد
git restore .                    # تغییرات کامیت‌نشده را دور می‌ریزد (برگشت‌ناپذیر!)""") +
 callout("bad", "<b>اگر اشتباهی keystore یا رمز را کامیت کردی:</b> حذف از ریپو کافی نیست؛ در تاریخچه می‌ماند. کلید را باطل‌شده فرض کن: کلید جدید بساز، Secretها را عوض کن و بعد تاریخچه را پاک کن (یا ریپو را از نو بساز).")))

S.append(section("roadmap", "نقشه‌ی راه و تصمیم‌ها", "مرجع", "roadmap steps plan مراحل نقشه",
 "همه‌ی مرحله‌ها؛ هر مرحله مستقل و قابل تست است و در پایانش پروژه سالم می‌ماند.",
 table(["مرحله", "کار", "نسخه", "وضعیت"], [
  ["۱-الف", "اسکلت پروژه، CI، امضا، سه زبان، آیکون", "0.1.0", '<span class="tag ok">انجام شد</span>'],
  ["۱-ب", "راهنمای Manual.html", "0.1.1", '<span class="tag ok">انجام شد</span>'],
  ["۲", "سیستم طراحی: ۵ تم، تعویض زبان داخل برنامه، فونت داخلی", "0.2.0", '<span class="tag ok">انجام شد</span>'],
  ["۳", "ناوبری و صفحه‌های اصلی، حالت‌های خالی/بارگذاری/خطا، دسترس‌پذیری", "0.3.0", '<span class="tag ok">انجام شد</span>'],
  ["۴", "لاگ خطا، ثبت کرش، عیب‌یابی، پشتیبان‌گیری/بازیابی", "0.4.0", '<span class="tag ok">انجام شد</span>'],
  ["۵", "مجوزها و کشف دستگاه با Wi‑Fi Direct", "0.5.0", '<span class="tag ok">انجام شد</span>'],
  ["۶", "اتصال و جفت‌سازی امن (مقایسه‌ی کد، کانال رمزنگاری‌شده)", "0.6.0", '<span class="tag ok">انجام شد</span>'],
  ["۷", "انتقال فایل: انتخاب با SAF، تأیید گیرنده، هش، پیشرفت، سرویس پیش‌زمینه", "0.7.0", '<span class="tag ok">انجام شد (تأییدشده روی گوشی)</span>'],
  ["۸", "ارسال برنامه (APK، چندقسمتی) و نصب با PackageInstaller", "0.8.0", '<span class="tag ok">این نسخه</span>'],
  ["۹", "صف چندفایلی، ادامه‌ی انتقال، تاریخچه", "0.9.0", '<span class="tag">بعدی</span>'],
  ["۱۰", "تست‌های بیشتر در CI و پولیش نهایی", "1.0.0", '<span class="tag">بعدی</span>'],
  ["۱۱", "(اختیاری) حالت جایگزین هات‌اسپات یا دریافت با مرورگر", "1.1.0", '<span class="tag warn">اختیاری</span>'],
 ]) + "<h3>تصمیم‌های مهم و دلیلشان</h3>" + table(["تصمیم", "دلیل"], [
  ["Compose + Material 3، MVVM ساده، بدون Hilt", "وابستگی کمتر؛ تزریق دستی برای این اندازه کافی است"],
  ["minSdk 24 (اندروید ۷)", "پوشش تقریباً همه‌ی گوشی‌های فعال"],
  ["انتقال با سوکت TCP روی Wi‑Fi Direct و کلید مشتق از کد جفت‌سازی", "امنیت بدون سرور یا اینترنت"],
  ["بدون Gradle wrapper jar", "ریپو بدون فایل باینری؛ CI خودش Gradle را نصب می‌کند"],
  ["رنگ‌ها فقط HSL و در یک فایل", "تغییر ظاهر آسان؛ آیکون XML ناچار hex است"],
  ["ترجمه‌ها در منابع اندروید", "تعویض زبان و RTL استاندارد؛ تست خودکار هماهنگی کلیدها"],
  ["تعویض زبان با AppCompat (per-app locales)", "روش استاندارد؛ ذخیره‌ی انتخاب را هم خودش انجام می‌دهد و با تنظیمات اندروید ۱۳+ هماهنگ است"],
  ["تم‌ها با DataStore، زبان با AppCompat", "تم ذخیره‌ی ساده‌ی کلید-مقدار است؛ DataStore ناهمگام و امن است و در مرحله‌ی ۳ برای بقیه‌ی تنظیمات هم استفاده می‌شود"],
  ["فونت Vazirmatn (دو وزن ثابت TTF)", "همه‌ی حروف فارسی و سۆرانی را دارد؛ نسخه‌ی متغیر روی اندروید ۷ کامل پشتیبانی نمی‌شود"],
  ["برنامه‌ی چندقسمتی در یک زیپ .kurdapp و نصب با PackageInstaller", "بیشتر برنامه‌های Play چند APK دارند؛ زیپ، موتور انتقال مرحله‌ی ۷ را بدون تغییر پروتکل به کار می‌گیرد و فایل توضیح داخلش قابل اعتبارسنجی است"],
  ["همه‌ی ورودی‌های بسته باید اعلام و دقیق باشند", "بسته از فرستنده است و غیرقابل اعتماد؛ هیچ نامی مسیر فایل نمی‌شود"],
  ["فهرست برنامه‌ها با queries (لانچر) و بدون QUERY_ALL_PACKAGES", "کمترین دسترسی؛ تست manifest آن را قفل کرده"],
  ["اتصال و انتقال در یک «مرکز» سطح برنامه (NearbyHub) و سرویس پیش‌زمینه", "تا اتصال با بسته‌شدن صفحه یا خاموش‌شدن نمایشگر نمیرد؛ صفحه‌ها فقط نمایشگرند"],
  ["هر انتقال یک فایل، گیرنده هر بار تأیید می‌کند", "ساده و امن؛ صف و چندفایلی در مرحله‌ی ۹"],
  ["SHA‑256 کل فایل + اندازه، و نوشتن موقت (pending/.part)", "فایل ناقص یا خراب هرگز دیده نمی‌شود"],
  ["ذخیره در Downloads/KurdShare با MediaStore (و حالت قدیمی تا اندروید ۹)", "بدون مجوز روی اندروید ۱۰+؛ در صورت نشدن، خود Downloads"],
  ["نوع فایل از پسوند گیرنده، نام پاک‌سازی‌شده", "فرستنده را قابل اعتماد نمی‌دانیم"],
  ["جفت‌سازی با مقایسه‌ی کد (SAS) و نه تایپ‌کردن رمز", "رمزی برای حدس‌زدن نیست و مرد میانی با تفاوت کد لو می‌رود؛ مثل مقایسه‌ی عددی Bluetooth"],
  ["ECDH P‑256 + HKDF + AES‑256‑GCM فقط با کتابخانه‌ی استاندارد", "هیچ الگوریتمی از صفر نوشته نشد جز HKDF که با بردار تست RFC راستی‌آزمایی شده؛ بدون وابستگی خارجی"],
  ["پروتکل خالص جدا از اندروید + اجرای تست روی JDK", "منطق رمزنگاری و پروتکل با سوکت واقعی در CI و حتی بیرون از اندروید تست می‌شود"],
  ["مجوز INTERNET فقط برای سوکت بین دو گوشی", "مجوز عادی است؛ هیچ ارتباطی با اینترنت نداریم و تست manifest فهرست مجوزها را قفل کرده"],
  ["وسط راه‌اندازی اتصال، خروج از صفحه آن را لغو می‌کند", "جفت‌سازی به تأیید انسان نیاز دارد؛ اتصال برقرارشده با سرویس پیش‌زمینه زنده می‌ماند"],
  ["Wi‑Fi Direct پشت یک کنترلر جدا و منطق آمادگی خالص", "اندروید خراب‌کننده‌ترین بخش پروژه است؛ هر چه خالص باشد در CI تست می‌شود و فقط پوشش نازک روی گوشی واقعی می‌ماند"],
  ["حداقل مجوز، با شرط نسخه", "<code>ACCESS_FINE_LOCATION</code> فقط تا API 32 و <code>NEARBY_WIFI_DEVICES</code> با <code>neverForLocation</code>؛ مجوز اینترنت فقط از مرحله‌ی ۶ (سوکت بین دو گوشی) اضافه شد"],
  ["لاگ بدون نام و آدرس دستگاه‌ها", "حریم خصوصی؛ لاگ ممکن است کپی و فرستاده شود"],
  ["لاگ فایلی چرخشی روی گوشی، بدون کتابخانه‌ی خارجی", "ساده، بدون شبکه و تست‌پذیر؛ ۲ فایل حداکثر ۲۵۶KB. نوشتن روی نخ پس‌زمینه است تا برنامه کند نشود"],
  ["گزارش عیب‌یابی عمداً انگلیسی است", "برای چسباندن در چت با Claude؛ بقیه‌ی رابط سه‌زبانه است"],
  ["پشتیبان با JSON نسخه‌دار و SAF", "بدون مجوز ذخیره‌سازی؛ قابل توسعه برای داده‌ی بعدی. org.json فقط برای تست JVM اضافه شد"],
  ["ناوبر ساده‌ی خودمان (بدون navigation-compose)", "فقط ۴ صفحه داریم؛ وابستگی کمتر و تست‌پذیر. اگر پیچیده شد (آرگومان، دیپ‌لینک) عوضش می‌کنیم"],
  ["۵ تم برنامه = ۵ تم راهنما (همان HSL)", "ظاهر یکپارچه؛ کد Kotlin رنگ‌ها از همان داده‌ی راهنما تولید شده"],
 ])))

S.append(section("changelog", "تاریخچه‌ی نسخه‌ها", "مرجع", "changelog version history نسخه تغییرات",
 "قرارداد نام ZIP: <code>Kurd-Share-vX.Y.Z.zip</code> با SemVer. برای ادامه‌ی کار در چت جدید، ZIP آخر را بده؛ <code>docs/PROJECT_STATE.md</code> همه‌چیز را به Claude می‌گوید.",
 table(["نسخه", "تغییر"], [
  ["<code>0.8.0</code>", "ارسال و نصب برنامه: <code>AppCatalog</code> (فهرست)، <code>AppBundler</code> (بسته‌بندی همه‌ی بخش‌ها در .kurdapp)، <code>AppBundle</code> (فرمت و اعتبارسنجی)، <code>AppInstaller</code> (PackageInstaller)، <code>InstallResultReceiver</code>، <code>InstallCoordinator</code>؛ انتخاب برنامه، کارت برنامه‌ی دریافتی و دکمه‌ی نصب؛ مجوز REQUEST_INSTALL_PACKAGES و queries."],
  ["<code>0.7.2</code>", "رفع باگ اتصال: قبل از <code>connect()</code> دیگر جست‌وجو متوقف نمی‌شود (فهرست دستگاه‌ها را پاک می‌کرد و اتصال فوراً با ERROR رد می‌شد)؛ یک تلاش مجدد برای خطای گذرا؛ جست‌وجوی خودکار بعد از پایان اتصال؛ نام ثابت وضعیت‌ها در لاگ و گزارش (R8)."],
  ["<code>0.7.1</code>", "وصله‌ی عیب‌یابی: بخش «Nearby phones» در گزارش، لاگ Readiness و وضعیت دستگاه‌های پیداشده، اصلاح رقابت بسته‌شدن کانال Wi‑Fi Direct، حذف پیام ساختگی «channel disconnected»."],
  ["<code>0.7.0</code>", "ارسال و دریافت فایل: <code>TransferSession</code> (OFFER/ACCEPT/DATA/DONE/RESULT/CANCEL روی کانال رمزنگاری‌شده، ۶۴ کیلوبایت، SHA‑256)، تأیید گیرنده، پیشرفت با سرعت و زمان، لغو از هر دو طرف، ذخیره در Downloads/KurdShare، پاک‌سازی نام فایل، سرویس پیش‌زمینه با اعلان، <code>NearbyHub</code>. مجوزهای سرویس پیش‌زمینه، اعلان و (فقط تا اندروید ۹) حافظه."],
  ["<code>0.6.0</code>", "اتصال Wi‑Fi Direct و جفت‌سازی امن: دکمه‌ی «اتصال»، <code>LinkController</code>، مقایسه‌ی کد ۴ رقمی (ECDH P‑256 + HKDF)، کانال AES‑256‑GCM با شماره‌ی پیام، پنل اتصال با ۷ حالت و ۱۲ خطا، مجوز INTERNET برای سوکت بین دو گوشی. تست‌های رمزنگاری و پروتکل روی سوکت واقعی."],
  ["<code>0.5.0</code>", "صفحه‌ی «گوشی‌های نزدیک» با Wi‑Fi Direct: کنترلر <code>WifiDirectController</code>، مجوز هر نسخه‌ی اندروید، کارت رفع مانع (مجوز، Location، Wi‑Fi، پشتیبانی)، فهرست دستگاه‌ها با وضعیت، مجوزها و ویژگی‌ها در manifest، تست‌های مجوز/آمادگی/دستگاه‌ها/manifest."],
  ["<code>0.4.0</code>", "لاگ فایلی چرخشی (<code>AppLog</code>)، ثبت کرش (<code>CrashReporter</code>)، صفحه‌ی عیب‌یابی با کپی/اشتراک گزارش، پشتیبان‌گیری و بازیابی تم و زبان (JSON نسخه‌دار + انتخاب‌گر فایل)، کلاس <code>KurdShareApplication</code>. «پیش‌نمایش حالت‌ها» زیر عیب‌یابی رفت. تست‌های لاگ، کرش، گزارش و پشتیبان."],
  ["<code>0.3.0</code>", "ناوبری (خانه، تنظیمات، درباره، پیش‌نمایش حالت‌ها) با ناوبر قابل‌ذخیره، اجزای مشترک رابط (ScreenScaffold، کارت‌ها، حالت‌های بارگذاری/خالی/خطا)، صفحه‌ی تنظیمات واقعی، دسترس‌پذیری (heading، liveRegion، ۴۸dp)، تست ناوبر و جاینگهدارها. آیکون‌های core و BuildConfig."],
  ["<code>0.2.0</code>", "سیستم طراحی: ۵ تم HSL (خورشید، آسمان، نعنا، شب آرام، پرچم)، تعویض زبان داخل برنامه (fa / ckb / en / زبان گوشی) با RTL خودکار، فونت داخلی Vazirmatn، ذخیره‌ی تم با DataStore، کارت «ظاهر برنامه»، تست کنتراست و زبان. MainActivity حالا AppCompatActivity است."],
  ["<code>0.1.1</code>", "اضافه‌شدن <code>docs/Manual.html</code> با ۵ تم، جستجو، کپی کد و چک‌لیست. شماره‌ی نسخه 0.1.1. بدون تغییر رفتار برنامه."],
  ["<code>0.1.0</code>", "اسکلت پروژه (Kotlin + Compose)، CI با GitHub Actions (APK هر معماری + universal)، امضا با Secrets، سه زبان، تست هماهنگی ترجمه‌ها، آیکون خورشید ۲۱ زبانه."],
 ])))

S.append(section("cheat", "دستورهای سریع", "مرجع", "cheat sheet commands دستور",
 "همه‌چیز در یک نگاه (Ubuntu / bash).",
 code("bash", """
# --- اولین بار ---
git init -b main                                    # ریپوی محلی می‌سازد
git remote add origin git@github.com:USER/Kurd-Share.git   # ریپوی GitHub را وصل می‌کند
git push -u origin main                             # اولین ارسال

# --- هر نسخه‌ی جدید ---
git status                                          # وضعیت فایل‌ها
git add .                                           # آماده‌ی کامیت
git commit -m "vX.Y.Z: توضیح"                       # ثبت
git push                                            # ارسال و شروع ساخت در Actions

# --- کلید امضا ---
./scripts/make-keystore.sh                          # کلید را بیرون از ریپو می‌سازد
keytool -printcert -jarfile app-arm64-v8a-release.apk   # امضای APK را نشان می‌دهد

# --- بررسی ---
git remote -v                                       # آدرس ریپو را نشان می‌دهد
ls -a                                               # فایل‌های مخفی (.github, .gitignore) را نشان می‌دهد
git log --oneline -10                               # ده کامیت آخر""") +
 '<footer class="end">این راهنما همراه پروژه است (<code>docs/Manual.html</code>) و بدون اینترنت کار می‌کند. در هر مرحله به‌روز می‌شود.</footer>'))
