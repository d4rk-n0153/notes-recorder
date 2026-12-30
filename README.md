# نوت ریکوردر (Note Recorder)

[راهنمای فارسی](#راهنمای-فارسی) · [English guide](#english-guide)

---

<a id="راهنمای-فارسی"></a>

## راهنمای فارسی

اپ اندرویدی تبدیل صدا به متن فارسی، کاملاً آفلاین و روی خود گوشی. ویس ضبط می‌کنی یا فایل صوتی می‌دی، متن فارسی تحویل می‌گیری؛ صدا ذخیره نمی‌شود، فقط متن به‌صورت نوت می‌ماند. بدون اینترنت، بدون حساب کاربری، بدون ارسال صدا به سرور.

### قابلیت‌ها

- ضبط صدا و تبدیل آفلاین به متن فارسی با مدل [TinyASR](https://github.com/dkaraush/tinyasr) (مدل فارسی حدود ۳۵ مگابایت)
- تشخیص گوینده آفلاین (از نسخه ۲٫۰٫۰): وقتی چند نفر حرف می‌زنند متن با برچسب «شخص ۱» و «شخص ۲» جدا می‌شود؛ مدل CAM++ از [3D-Speaker](https://github.com/modelscope/3D-Speaker) با لایسنس Apache-2.0 روی ONNX Runtime اجرا می‌شود و با دکمه «گوینده» بالای صفحه روشن/خاموش می‌شود
- ترجمه با ML Kit گوگل (از نسخه ۲٫۵٫۱): دکمه «🌐 ترجمه» کنار میکروفون؛ با نگه‌داشتن دکمه، زبان مقصد را از فهرست زبان‌های ML Kit انتخاب می‌کنید (مثلاً آلمانی)؛ مدل هر زبان حدود ۳۰ مگابایت بار اول دانلود می‌شود و بعد ترجمه کاملاً آفلاین است. حجم برنامه حدود ۷۹ مگابایت است.
- تبدیل فایل صوتی به متن: فرمت‌های رایج مثل mp3، ‏m4a، ‏aac، ‏ogg/opus و wav؛ فایل‌های بلند تکه‌تکه تبدیل می‌شوند و نمایش پیشرفت و دکمه لغو دارند
- ذخیره نوت داخل اپ: فهرست نوت‌ها، ویرایش و حذف
- ارسال نوت با منوی اشتراک اندروید به اپ نوت گوشی یا مسنجرها، به‌علاوه دکمه کپی
- رابط دوزبانه: فارسی راست‌به‌چپ با فونت وزیرمتن و انگلیسی چپ‌به‌راست، با دکمه تغییر زبان بالای صفحه؛ انتخاب زبان ذخیره می‌ماند
- تم دارک، حداقل اندروید ۸، معماری‌های arm64-v8a و armeabi-v7a

### دانلود و نصب (بدون ساخت از سورس)

فایل نصب آماده را از بخش [Releases](https://github.com/d4rk-n0153/notes-recorder/releases) همین مخزن دانلود کن؛ هر نسخه سه فایل دارد:

- **note-recorder-universal.apk** — هر دو معماری با هم؛ اگر نمی‌دانی گوشی‌ات کدام است، همین را بگیر.
- **note-recorder-arm64-v8a.apk** — فقط گوشی‌های ۶۴بیتی (ARMv8)؛ تقریباً همه گوشی‌های امروزی.
- **note-recorder-armeabi-v7a.apk** — فقط گوشی‌های قدیمی ۳۲بیتی (ARMv7).

اگر هنوز ریلیزی منتشر نشده، از تب [Actions](https://github.com/d4rk-n0153/notes-recorder/actions) آخرین اجرای موفق «Build APK» را باز کن و فایل‌های APK را از بخش Artifacts دانلود کن (دانلود آرتیفکت نیاز به ورود به گیت‌هاب دارد).

### نصب فایل APK

1. فایل APK را روی گوشی باز کن.
2. اگر اندروید هشدار «نصب از منبع ناشناس» داد، اجازه نصب بده.
3. موقع اولین ضبط، اجازه میکروفون را تأیید کن.
4. اولین اجرا چند ثانیه طول می‌کشد چون مدل فارسی لود می‌شود؛ اجراهای بعدی سریع‌ترند.
5. نصب نسخه جدید روی نسخه قبلی بدون حذف انجام می‌شود و نوت‌ها می‌مانند.

### طرز استفاده

- **ضبط صدا:** دکمه دایره‌ای بزرگ وسط صفحه را بزن و حرف بزن؛ دوباره بزن تا ضبط تمام شود. متن فارسی ساخته و به‌صورت نوت ذخیره می‌شود. صدای ضبط‌شده نگه داشته نمی‌شود.
- **تبدیل فایل صوتی:** دکمه «تبدیل فایل صوتی» زیر دکمه ضبط را بزن و فایل را از فایل‌پیکر گوشی انتخاب کن. پیشرفت تبدیل با درصد نشان داده می‌شود و هر وقت خواستی می‌توانی لغوش کنی. متن نهایی مثل نوت‌های ضبطی ذخیره می‌شود.
- **نوت‌ها:** متن‌ها در فهرست پایین صفحه می‌آیند. روی هر نوت می‌توانی ویرایش یا حذف کنی.
- **ارسال و کپی:** دکمه «ارسال / نوت گوشی» منوی اشتراک اندروید را باز می‌کند؛ از آنجا متن را به اپ نوت گوشی، تلگرام، واتس‌اپ یا هر مسنجر دیگری بفرست. دکمه کپی هم متن را در حافظه گوشی می‌گذارد.
- **تغییر زبان:** دکمه بالای صفحه («EN» در حالت فارسی و «فارسی» در حالت انگلیسی) کل رابط را بین فارسی و انگلیسی سوییچ می‌کند و جهت صفحه هم عوض می‌شود. متن خود نوت‌ها دست نمی‌خورد.

### ساخت از سورس

پیش‌نیازها: JDK 17، ‏Android SDK (پلتفرم 34 و build-tools نسخه 34.0.0)، ‏NDK، ‏Rust با تارگت `aarch64-linux-android` و سورس TinyASR.

```bash
# ۱) TinyASR را برای اندروید بساز
git clone https://github.com/dkaraush/tinyasr.git
cd tinyasr
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo build --release --features c-api --target aarch64-linux-android
RUSTFLAGS="-C target-feature=+neon,+vfp3" cargo build --release --features c-api --target armv7-linux-androideabi
cd ..

# ۲) اپ را بساز (مدل‌ها خودکار از HuggingFace دانلود می‌شوند)
git clone https://github.com/d4rk-n0153/notes-recorder.git
cd notes-recorder
TINYASR_DIR=../tinyasr ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
# خروجی‌ها: build/note-recorder-universal.apk و build/note-recorder-arm64-v8a.apk و build/note-recorder-armeabi-v7a.apk
```

مدل فارسی (`fa.tzf`)، مدل تشخیص فعالیت صدا (`silero_vad.onnx`) و فونت وزیرمتن در گیت نیستند؛ `build.sh` آن‌ها را هنگام ساخت دانلود می‌کند، مدل‌ها از [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR).

امضای انتشار: اگر `KEYSTORE_BASE64` تنظیم شده باشد، رمز کلید باید از متغیر محیطی `KEYSTORE_PASSWORD` (و در صورت تفاوت، `KEY_PASSWORD`) بیاید؛ در ساخت خودکار این‌ها سکرت‌های گیت‌هاب‌اند و بدون آن‌ها ساخت با خطای واضح متوقف می‌شود. پشتیبان‌گیری خودکار اندروید برای این برنامه خاموش است تا نوت‌ها وارد پشتیبان ابری نشوند.

### مجوز و انتساب

GPL-3.0-or-later — نگاه کن به [LICENSE](LICENSE). موتور تشخیص گفتار و مدل‌ها از پروژه TinyASR هستند: کد از [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) و مدل‌ها از [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR)، هر دو با مجوز GPL-3.0-or-later. تشخیص فعالیت صدا با Silero VAD (مجوز MIT) و فونت وزیرمتن (مجوز OFL) انجام می‌شود.

---

<a id="english-guide"></a>

## English guide

An Android app that turns Persian speech into text, fully offline and on-device. Record your voice or pick an audio file and get Persian text back; audio is never saved, only the text stays as a note. No internet, no account, no audio sent to any server.

### Features

- Voice recording with offline Persian transcription via [TinyASR](https://github.com/dkaraush/tinyasr) (Persian model, about 35 MB)
- Audio-file transcription: common formats such as mp3, m4a, aac, ogg/opus and wav; long files are processed in chunks with a progress indicator and a cancel button
- In-app notes: list, edit and delete
- Share notes to your phone's Notes app or messengers via the Android share sheet, plus a copy button
- Bilingual UI: Persian RTL with the Vazirmatn font and English LTR, switched with a language toggle at the top; your choice is remembered
- Dark theme, Android 8+, arm64-v8a and armeabi-v7a

### Download and install (no building needed)

Download a ready-to-install APK from this repository's [Releases](https://github.com/d4rk-n0153/notes-recorder/releases) page. Each release has three files:

- **note-recorder-universal.apk** — both architectures in one file; if you are not sure which your phone needs, take this one.
- **note-recorder-arm64-v8a.apk** — 64-bit phones only (ARMv8); nearly all modern phones.
- **note-recorder-armeabi-v7a.apk** — older 32-bit phones only (ARMv7).

If no release has been published yet, open the latest successful "Build APK" run in the [Actions](https://github.com/d4rk-n0153/notes-recorder/actions) tab and download the APKs from its Artifacts section (artifact downloads require being signed in to GitHub).

### Installing the APK

1. Open the APK file on your phone.
2. If Android warns about installing from an unknown source, allow the install.
3. Grant microphone permission on your first recording.
4. The first launch takes a few seconds while the Persian model loads; later launches are faster.
5. Installing a newer version over the old one keeps your notes.

### Usage

- **Record:** tap the big round button in the middle of the screen and speak; tap again to stop. The Persian text is created and saved as a note. The recorded audio itself is not kept.
- **Transcribe a file:** tap "Transcribe audio file" under the record button and pick a file with the system file picker. Progress is shown as a percentage and you can cancel at any time. The resulting text is saved like a recorded note.
- **Notes:** your texts appear in the list below; each note can be edited or deleted.
- **Share and copy:** the share button opens the Android share sheet, so you can send the text to your phone's Notes app, Telegram, WhatsApp or any other messenger. The copy button puts the text on the clipboard.
- **Language toggle:** the button at the top ("EN" in Persian mode, "فارسی" in English mode) switches the whole interface between Persian and English, including layout direction. Your note contents are untouched.

### Build from source

Prerequisites: JDK 17, Android SDK (platform 34, build-tools 34.0.0), NDK, Rust with the `aarch64-linux-android` target, and the TinyASR source.

```bash
# 1) Build TinyASR for Android
git clone https://github.com/dkaraush/tinyasr.git
cd tinyasr
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo build --release --features c-api --target aarch64-linux-android
RUSTFLAGS="-C target-feature=+neon,+vfp3" cargo build --release --features c-api --target armv7-linux-androideabi
cd ..

# 2) Build the app (models are downloaded automatically from HuggingFace)
git clone https://github.com/d4rk-n0153/notes-recorder.git
cd notes-recorder
TINYASR_DIR=../tinyasr ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
# outputs: build/note-recorder-universal.apk, build/note-recorder-arm64-v8a.apk, build/note-recorder-armeabi-v7a.apk
```

The Persian model (`fa.tzf`), the voice-activity model (`silero_vad.onnx`) and the Vazirmatn font are not in git; `build.sh` downloads them at build time, models from [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR).

Release signing: when `KEYSTORE_BASE64` is set, the keystore password must come from the `KEYSTORE_PASSWORD` environment variable (and `KEY_PASSWORD` if it differs); in CI these are GitHub secrets, and the build fails loudly without them. Android auto-backup is disabled for this app so notes never enter cloud backup.

### License and attribution

GPL-3.0-or-later — see [LICENSE](LICENSE). The speech engine and models come from TinyASR: code from [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) and models from [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), both GPL-3.0-or-later. Voice activity detection uses Silero VAD (MIT); the font is Vazirmatn (OFL).
