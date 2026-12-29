#!/bin/bash
set -e
SDK=${ANDROID_SDK_ROOT:-$HOME/workspace/android-sdk}
BT=$SDK/build-tools/34.0.0
NDK=$SDK/ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
export JAVA_HOME=$SDK/jdk17 PATH=$SDK/jdk17/bin:$PATH
cd "$(dirname "$0")"
# Fetch TinyASR models if missing (not stored in git)
HF=https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models
mkdir -p assets
[ -f assets/fa.tzf ] || { curl -fL "$HF/fa.tzf.gz" -o assets/fa.tzf.gz && gzip -df assets/fa.tzf.gz; }
[ -f assets/silero_vad.onnx ] || { curl -fL "$HF/silero_vad.onnx.gz" -o assets/silero_vad.onnx.gz && gzip -df assets/silero_vad.onnx.gz; }
[ -f assets/Vazirmatn.ttf ] || curl -fL "https://raw.githubusercontent.com/google/fonts/main/ofl/vazirmatn/Vazirmatn%5Bwght%5D.ttf" -o assets/Vazirmatn.ttf
TINYASR=${TINYASR_DIR:-$HOME/workspace/tools/tinyasr}
rm -rf build && mkdir -p build/classes build/dex lib/arm64-v8a
# native
$NDK/aarch64-linux-android26-clang -O2 -fPIC -shared -I$TINYASR/include \
  jni/voicenote.c $TINYASR/target/aarch64-linux-android/release/libtinyasr.a \
  -o lib/arm64-v8a/libvoicenote.so -lm -ldl -llog
$NDK/llvm-strip lib/arm64-v8a/libvoicenote.so
# java
javac -encoding UTF-8 -source 17 -target 17 -classpath $SDK/platforms/android-34/android.jar \
  -d build/classes $(find src -name '*.java')
$BT/d8 --lib $SDK/platforms/android-34/android.jar --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')
# apk
$BT/aapt2 link -o build/app-unsigned.apk -I $SDK/platforms/android-34/android.jar \
  --manifest AndroidManifest.xml -A assets --min-sdk-version 26 --target-sdk-version 34
cd build/dex && zip -q ../app-unsigned.apk classes.dex && cd ../..
zip -q -r build/app-unsigned.apk lib
$BT/zipalign -f -p 4 build/app-unsigned.apk build/app-aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out build/note-recorder.apk build/app-aligned.apk
$BT/apksigner verify build/note-recorder.apk && echo SIGN_OK
ls -lh build/note-recorder.apk
