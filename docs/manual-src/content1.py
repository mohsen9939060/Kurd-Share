from lib import *
S = SECTIONS

# ---- 1. What's new ----
S.append(section("whatsnew", "🆕 چه چیزی در این نسخه جدید است", "شروع", "version new changelog todo نسخه جدید کارها",
 "نسخه <b>0.5.0</b> · تاریخ <b>۱۴۰۵/۰۹/۱۹</b> (<bdi dir='ltr'>2026-12-10</bdi>) · مرحله <b>۵</b>: مجوزها و پیدا کردن گوشی‌های نزدیک با Wi‑Fi Direct.",
 """<h3>تغییرات این نسخه</h3>
<ul>
<li><b>صفحه‌ی «گوشی‌های نزدیک»</b> (از کارت جدید صفحه‌ی خانه): گوشی‌هایی را که Kurd-Share را روی همین صفحه باز کرده‌اند پیدا می‌کند و با وضعیتشان (در دسترس، وصل‌شده، ...) نشان می‌دهد.</li>
<li><b>مجوزها با توضیح:</b> اندروید ۱۳ به بالا مجوز «دستگاه‌های نزدیک» و اندروید ۱۲ و قدیمی‌تر مجوز «موقعیت مکانی» (فقط چون اندروید برای Wi‑Fi Direct می‌خواهد؛ برنامه موقعیتت را نمی‌خواند). اگر مجوز را برای همیشه رد کنی، دکمه‌ی «باز کردن تنظیمات برنامه» می‌آید.</li>
<li><b>راهنمای رفع مانع:</b> هر مانع یک کارت جدا با دکمه‌ی رفع دارد: Wi‑Fi Direct ندارد، مجوز نیست، Location خاموش است (فقط اندروید ۱۲ و قدیمی‌تر)، Wi‑Fi خاموش است. با برگشتن از تنظیمات خودکار دوباره بررسی می‌شود.</li>
<li><b>جست‌وجو فقط وقتی صفحه روی صفحه است:</b> با خروج یا رفتن به پس‌زمینه متوقف می‌شود و کانال بسته می‌شود تا باتری هدر نرود.</li>
<li><b>حریم خصوصی:</b> نام و آدرس گوشی‌های دیگر هرگز در لاگ نوشته نمی‌شود؛ فقط تعدادشان.</li>
<li><b>تست جدید:</b> مجوز لازم هر نسخه‌ی اندروید، منطق آمادگی، نگاشت و مرتب‌سازی دستگاه‌ها، و یک تست روی خود <code>AndroidManifest.xml</code> که شرط‌های حساس مجوز را قفل می‌کند.</li>
</ul>
""" + callout("warn", "<b>این مرحله فقط با دو گوشی واقعی قابل تست کامل است.</b> کد را برای اندروید ۷ تا ۱۵ نوشته‌ام ولی هنوز روی هیچ گوشی واقعی اجرا نشده. مدل و نسخه‌ی اندروید هر دو گوشی را همراه نتیجه بگو؛ Wi‑Fi Direct در بعضی برندها رفتار عجیب دارد (بخش «Wi‑Fi Direct و مجوزها»).") + callout("note", "هنوز اتصال، ارسال یا دریافت فایل نیست؛ این مرحله فقط <b>پیدا کردن</b> گوشی‌ها است. اتصال مرحله‌ی ۶ است.") + """
<h3>کارهایی که باید تو انجام بدهی</h3>
""" + checklist("todo-0.5.0", "چک‌لیست نسخه‌ی 0.5.0", [
  "ZIP را با دستورهای rsync بخش «گیت و GitHub» روی پروژه گذاشته و پوش کرده‌ام.",
  "Build APK در Actions سبز شد و همه‌ی تست‌ها گذشتند (اگر نه، لاگ را برای Claude می‌فرستم).",
  "(پیشنهاد جدی) کلید امضا و ۴ Secret را ساخته‌ام تا نسخه‌ی جدید روی قبلی نصب شود.",
  "همان APK را روی <b>هر دو</b> گوشی نصب کرده‌ام.",
  "چک‌لیست دو‌گوشی بخش «تست» را انجام داده‌ام و مدل و نسخه‌ی اندروید هر دو گوشی را به Claude گفته‌ام.",
  "اگر چیزی کار نکرد، گزارش «عیب‌یابی» هر دو گوشی را (کپی گزارش) برای Claude فرستاده‌ام."
]))
)

# ---- 2. Quick start ----
S.append(section("start", "شروع سریع", "شروع", "github apk actions push unzip git ssh",
 "کوتاه‌ترین مسیر از «فایل ZIP» تا «APK نصب‌شده روی گوشی». ساخت روی سرورهای GitHub انجام می‌شود؛ روی لپ‌تاپ فقط <code>git</code> و <code>unzip</code> لازم است.",
 steps([
  ("ریپوی خصوصی بساز", "در GitHub: <em>New repository</em> ← نوع <b>Private</b> ← بدون README و بدون .gitignore (کاملاً خالی)."),
  ("ZIP را باز کن و پوش کن", code("bash", """
mkdir -p ~/Projects && cd ~/Projects      # پوشه‌ی کار را می‌سازد و واردش می‌شود
unzip ~/Downloads/Kurd-Share-v0.5.0.zip   # فایل ZIP را باز می‌کند
cd Kurd-Share                             # وارد پوشه‌ی پروژه می‌شود
git init -b main                          # ریپوی گیت محلی با شاخه‌ی main می‌سازد (فقط بار اول)
git add .                                 # همه‌ی فایل‌ها را برای کامیت آماده می‌کند
git commit -m "feat: themes, language switch, bundled font (v0.5.0)" # یک نسخه‌ی ثبت‌شده می‌سازد
git remote add origin git@github.com:USERNAME/Kurd-Share.git   # آدرس ریپوی خودت را وصل می‌کند
git push -u origin main                   # کد را به GitHub می‌فرستد""")),
  ("ساخت خودکار شروع می‌شود", "در ریپو برو به تب <em>Actions</em> ← <b>Build APK</b>. بار اول حدود ۱۰ تا ۲۰ دقیقه طول می‌کشد (دانلود Gradle و وابستگی‌ها)؛ دفعه‌های بعد با کش سریع‌تر است."),
  ("APK را بگیر", "روی اجرای تمام‌شده (تیک سبز) کلیک کن. پایین صفحه در بخش <em>Artifacts</em> فایل <code>Kurd-Share-0.5.0-arm64-v8a</code> را دانلود کن و از حالت ZIP دربیاور."),
  ("APK مناسب را انتخاب کن", "برای بیشتر گوشی‌های امروزی <b>arm64-v8a</b>. اگر مطمئن نیستی <b>universal</b> را بگیر (جدول بخش «نصب روی گوشی»)."),
  ("نصب کن", "فایل را به گوشی منتقل کن، باز کن و اجازه‌ی «نصب از این منبع» را بده."),
 ]) +
 callout("warn", "<b>اگر ساخت قرمز شد:</b> روی اجرای شکست‌خورده کلیک کن، مرحله‌ی قرمز را باز کن و ۵۰ خط آخرش را کپی کن و برای Claude بفرست. جدول «عیب‌یابی» بیشتر موارد رایج را پوشش می‌دهد.") +
 callout("note", "<b>کلید SSH نداری؟</b> بدون آن <code>git push</code> با <code>Permission denied (publickey)</code> رد می‌شود. دستورهای زیر یک کلید می‌سازند:") +
 code("bash", """
ssh-keygen -t ed25519 -C "you@example.com"   # کلید جدید می‌سازد (Enter بزن تا مسیر پیش‌فرض بماند)
cat ~/.ssh/id_ed25519.pub                    # بخش عمومی کلید را چاپ می‌کند؛ کپی کن
# GitHub ← Settings ← SSH and GPG keys ← New SSH key ← کلید را بچسبان
ssh -T git@github.com                        # اتصال را آزمایش می‌کند (پیام Hi USERNAME یعنی موفق)""")))

# ---- 3. Overview ----
S.append(section("overview", "نمای کلی پروژه", "شروع", "architecture wifi direct معماری",
 "Kurd-Share برای فرستادن فایل و برنامه (APK) بین گوشی‌های اندرویدی با Wi‑Fi Direct ساخته می‌شود؛ بدون اینترنت و بدون سرور.",
 """<div class="flow">
<div class="box"><b>گوشی فرستنده</b>انتخاب فایل یا برنامه</div><div class="arr">←</div>
<div class="box"><b>Wi‑Fi Direct</b>اتصال مستقیم دو گوشی، بدون روتر</div><div class="arr">←</div>
<div class="box"><b>گوشی گیرنده</b>تأیید دستی و ذخیره</div>
</div>
<h3>الان چه چیزی کار می‌کند؟</h3>
<p>نسخه‌ی 0.5.x پوسته‌ی کامل برنامه را دارد و <b>گوشی‌های نزدیک را پیدا می‌کند</b> (Wi‑Fi Direct، با مدیریت مجوزها). اتصال و جفت‌سازی مرحله‌ی ۶ و ارسال فایل مرحله‌ی ۷ است (جدول بخش «نقشه‌ی راه»).</p>
<h3>اصل‌های پروژه</h3>
<ul>
<li><b>آفلاین و خصوصی:</b> داده فقط روی خود دستگاه می‌ماند.</li>
<li><b>همه‌چیز با GitHub Actions ساخته می‌شود:</b> نه Android Studio و نه SDK محلی.</li>
<li><b>هیچ رمزی در ریپو نیست:</b> امضا فقط با GitHub Secrets.</li>
<li><b>هیچ متنی داخل کد نیست:</b> فقط فایل‌های ترجمه‌ی fa / ckb / en. تنها استثنا گزارش عیب‌یابی است که عمداً انگلیسی است تا برای من قابل‌استفاده باشد.</li>
</ul>"""))

# ---- 4. GitHub Actions ----
S.append(section("github", "ساخت با GitHub Actions", "ساخت و نصب", "actions workflow artifact cache build yml quota",
 "فایل <code>.github/workflows/build.yml</code> همه‌ی کار را انجام می‌دهد. هر <code>git push</code> روی شاخه‌ی <code>main</code> یک ساخت جدید راه می‌اندازد.",
 """<h3>این جریان چه می‌کند؟</h3>""" + table(["مرحله", "کار", "دلیل"], [
  ["Checkout", "کد را از ریپو می‌گیرد", "ران‌نر خالی شروع می‌شود"],
  ["Set up JDK 17", "جاوا 17 (Temurin) نصب می‌کند", "Gradle و AGP 8.7 به JDK 17 نیاز دارند"],
  ["Set up Gradle", "Gradle 8.9 را نصب و کش می‌کند", "ساخت‌های بعدی خیلی سریع‌تر می‌شوند؛ نیازی به wrapper نیست"],
  ["Prepare Android SDK", "مجوزها را می‌پذیرد و <code>android-35</code> و build-tools را مطمئن می‌شود", "SDK روی ران‌نر آماده است؛ فقط اطمینان می‌گیرد"],
  ["Read app version", "شماره‌ی نسخه را از <code>app/build.gradle.kts</code> می‌خواند", "نام Artifactها شماره‌ی نسخه دارد"],
  ["Decode keystore", "اگر Secret کلید وجود داشت، آن را می‌سازد", "بدون Secret با کلید debug امضا می‌شود (هشدار زرد)"],
  ["Unit tests and release build", "تست‌های واحد را اجرا و APK نسخه‌ی release را می‌سازد", "با <code>--continue</code>: حتی اگر تست قرمز شود APK ساخته می‌شود"],
  ["Test summary", "تعداد تست‌ها و خطاها را در صفحه‌ی خلاصه می‌نویسد", "گزارش فوری بدون باز کردن لاگ"],
  ["Upload ...", "۵ APK و گزارش تست را Artifact می‌کند", "برای دانلود؛ ۷ روز می‌مانند"],
 ]) + """
<h3>Artifactها</h3>""" + table(["نام", "محتوا"], [
  ["<code>Kurd-Share-0.5.0-universal</code>", "یک APK که روی همه‌ی معماری‌ها اجرا می‌شود"],
  ["<code>Kurd-Share-0.5.0-arm64-v8a</code>", "گوشی‌های ۶۴ بیتی امروزی (بیشتر گوشی‌ها)"],
  ["<code>Kurd-Share-0.5.0-armeabi-v7a</code>", "گوشی‌های ۳۲ بیتی قدیمی"],
  ["<code>Kurd-Share-0.5.0-x86_64</code> و <code>-x86</code>", "شبیه‌ساز و چند دستگاه نادر"],
  ["<code>test-report</code>", "گزارش HTML و XML تست‌ها"],
]) + callout("note", "تا وقتی برنامه کد بومی (<code>.so</code>) ندارد، APKهای هر معماری با <code>universal</code> عملاً یکی‌اند. ساختار از الان آماده است تا اگر بعداً کد بومی اضافه شد، فایل‌ها کوچک‌تر شوند.") + """
<h3>اجرای دستی و محدودیت‌ها</h3>
<ul>
<li><b>اجرای دستی:</b> Actions ← Build APK ← <em>Run workflow</em> (بدون نیاز به push جدید).</li>
<li><b>ساخت مجدد:</b> روی اجرا ← <em>Re-run all jobs</em>.</li>
<li><b>فضای Artifact:</b> پلن رایگان حدود ۵۰۰ مگابایت ذخیره‌سازی دارد. اگر پر شد، Artifactهای قدیمی را از صفحه‌ی اجرا حذف کن.</li>
<li><b>دقیقه‌ی ساخت:</b> ریپوی خصوصی در پلن رایگان حدود ۲۰۰۰ دقیقه در ماه دارد. با کش، هر ساخت چند دقیقه است. پوش‌های پشت‌سرهم را نگه نداری، ساخت قبلی خودکار لغو می‌شود.</li>
</ul>""" + callout("warn", "اگر فایل <code>.github/workflows/*</code> را عوض کردی و <code>git push</code> با ارور <code>workflow scope</code> رد شد، توکن HTTPS تو دسترسی <code>workflow</code> ندارد. با SSH این مشکل نیست.")))

# ---- 5. Signing ----
S.append(section("signing", "امضای APK", "ساخت و نصب", "keystore secret jks امضا base64 signing",
 "هر APK باید امضا شود. بدون کلید خودت، ساخت با کلید debug انجام می‌شود؛ برای استفاده‌ی جدی و آپدیت‌های بعدی کلید خودت را بساز.",
 callout("warn", "<b>چرا کلید خودت لازم است:</b> بدون Secret، هر اجرای GitHub یک کلید debug تازه می‌سازد؛ پس هر نسخه امضای متفاوتی دارد و روی نسخه‌ی قبلی نصب نمی‌شود (باید هر بار اول پاکش کنی). با کلید خودت همه‌ی نسخه‌ها یک امضا دارند و روی هم نصب می‌شوند. وقتی کلیدت را ساختی، نسخه‌ی قبلی را یک‌بار پاک کن.") +
 steps([
  ("JDK را فقط برای keytool نصب کن", code("bash", """
sudo apt update                            # فهرست بسته‌ها را به‌روز می‌کند
sudo apt install openjdk-17-jre-headless   # فقط keytool را می‌آورد (نه Android Studio، نه SDK)""")),
  ("کلید را بساز", "اسکریپت پروژه کلید را <b>بیرون از ریپو</b> در <code>~/kurdshare-keystore/</code> می‌سازد و رمز را از تو می‌پرسد:" + code("bash", """
cd ~/Projects/Kurd-Share
./scripts/make-keystore.sh   # کلید RSA 4096 با اعتبار ~27 سال می‌سازد و محتوای base64 را آماده می‌کند""")),
  ("چهار Secret را ثبت کن", "در GitHub: <em>Settings ← Secrets and variables ← Actions ← New repository secret</em>." + table(["نام Secret", "مقدار"], [
      ["<code>KEYSTORE_BASE64</code>", "محتوای فایل <code>~/kurdshare-keystore/KEYSTORE_BASE64.txt</code>"],
      ["<code>KEYSTORE_PASSWORD</code>", "رمزی که هنگام ساخت وارد کردی"],
      ["<code>KEY_ALIAS</code>", "نام مستعار کلید (پیش‌فرض <code>kurdshare</code>)"],
      ["<code>KEY_PASSWORD</code>", "همان رمز"]]) + code("bash", """
wl-copy < ~/kurdshare-keystore/KEYSTORE_BASE64.txt                        # در Wayland (پیش‌فرض Ubuntu جدید): کپی در کلیپ‌بورد
xclip -selection clipboard < ~/kurdshare-keystore/KEYSTORE_BASE64.txt     # در X11
# اگر هیچ‌کدام نصب نیست: sudo apt install wl-clipboard   یا   sudo apt install xclip""")),
  ("یک ساخت جدید بزن", "در Actions باید پیام <em>Release keystore found</em> دیده شود، نه هشدار زرد <em>DEBUG key</em>."),
  ("امضا را بررسی کن", code("bash", """
keytool -printcert -jarfile app-arm64-v8a-release.apk   # اطلاعات گواهی امضا را نشان می‌دهد (Owner باید Kurd-Share باشد)""")),
 ]) + callout("bad", "<b>فایل keystore را گم نکن.</b> اگر گم شود دیگر نمی‌توانی نسخه‌ی جدیدی بسازی که روی نسخه‌ی قبلی نصب شود. آن را در <b>دو</b> جای امن (مثلاً فلش و یک فضای ابری رمزگذاری‌شده) نگه دار و هرگز در ریپو نگذار.") +
 callout("ok", "فایل <code>.gitignore</code> پروژه، <code>*.jks</code> و <code>*.keystore</code> و <code>*.b64</code> را از گیت دور نگه می‌دارد.")))
