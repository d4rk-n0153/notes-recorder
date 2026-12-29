# نوت ریکوردر (Note Recorder)

اپ اندرویدی تبدیل صدا به متن فارسی، کاملاً آفلاین و روی خود گوشی. ویس ضبط می‌کنی یا فایل صوتی می‌دی، متن فارسی تحویل می‌گیری؛ صدا ذخیره نمی‌شود، فقط متن به‌صورت نوت می‌ماند.

## قابلیت‌ها

- ضبط صدا و تبدیل آفلاین به متن فارسی با مدل [TinyASR](https://github.com/dkaraush/tinyasr)
- تبدیل فایل صوتی (mp3، m4a، aac، ogg/opus، wav) به متن، با نمایش پیشرفت و دکمه لغو
- ذخیره نوت داخل اپ: فهرست، ویرایش، حذف
- ارسال نوت با منوی اشتراک اندروید به اپ نوت گوشی یا مسنجرها، و دکمه کپی
- رابط دوزبانه فارسی (راست‌به‌چپ، فونت وزیرمتن) و انگلیسی (چپ‌به‌راست) با دکمه تغییر زبان
- تم دارک، حداقل اندروید ۸، معماری arm64

## نصب

فایل APK را روی گوشی باز کن، اجازه «نصب از منبع ناشناس» بده و موقع اولین ضبط اجازه میکروفون را تأیید کن. اولین اجرا چند ثانیه طول می‌کشد چون مدل لود می‌شود.

## ساخت از سورس

پیش‌نیازها: JDK 17، Android SDK (platform 34 و build-tools 34.0.0)، NDK، Rust با تارگت `aarch64-linux-android` و سورس TinyASR.

```bash
# ۱) TinyASR را برای اندروید بساز
git clone https://github.com/dkaraush/tinyasr.git
cd tinyasr
rustup target add aarch64-linux-android
cargo build --release --features c-api --target aarch64-linux-android
cd ..

# ۲) اپ را بساز (مدل‌ها خودکار از HuggingFace دانلود می‌شوند)
git clone https://github.com/d4rk-n0153/notes-recorder.git
cd notes-recorder
TINYASR_DIR=../tinyasr ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
# خروجی: build/note-recorder.apk
```

مدل فارسی (`fa.tzf`) و VAD (`silero_vad.onnx`) در گیت نیستند؛ `build.sh` آن‌ها را از [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) می‌گیرد.

## مجوز

GPL-3.0-or-later — نگاه کن به [LICENSE](LICENSE). موتور تشخیص گفتار و مدل‌ها از پروژه TinyASR هستند: کد از [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) و مدل‌ها از [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR)، هر دو با مجوز GPL-3.0-or-later. تشخیص فعالیت صدا با Silero VAD (MIT) و فونت وزیرمتن (OFL).

---

# Note Recorder

An Android app that turns Persian speech into text, fully offline and on-device. Record your voice or pick an audio file and get Persian text back; audio is never saved, only the text stays as a note.

## Features

- Voice recording with offline Persian transcription via [TinyASR](https://github.com/dkaraush/tinyasr)
- Audio-file transcription (mp3, m4a, aac, ogg/opus, wav) with progress and cancel
- In-app notes: list, edit, delete
- Share notes to your phone's Notes app or messengers via the Android share sheet, plus copy
- Bilingual UI: Persian (RTL, Vazirmatn font) and English (LTR) with a language toggle
- Dark theme, Android 8+, arm64

## Install

Open the APK on your phone, allow "install from unknown sources", and grant microphone permission on first recording. First launch takes a few seconds while the model loads.

## Build

Prerequisites: JDK 17, Android SDK (platform 34, build-tools 34.0.0), NDK, Rust with the `aarch64-linux-android` target, and the TinyASR source.

```bash
git clone https://github.com/dkaraush/tinyasr.git
cd tinyasr
rustup target add aarch64-linux-android
cargo build --release --features c-api --target aarch64-linux-android
cd ..

git clone https://github.com/d4rk-n0153/notes-recorder.git
cd notes-recorder
TINYASR_DIR=../tinyasr ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
# output: build/note-recorder.apk
```

The Persian model (`fa.tzf`) and VAD (`silero_vad.onnx`) are not in git; `build.sh` fetches them from [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR).

## License

GPL-3.0-or-later — see [LICENSE](LICENSE). Speech engine and models come from TinyASR: code from [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr), models from [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), both GPL-3.0-or-later. Voice activity detection uses Silero VAD (MIT); font is Vazirmatn (OFL).
