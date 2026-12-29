#!/bin/bash
set -e
SDK=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/workspace/android-sdk}}
if [ -d "$SDK/build-tools/34.0.0" ]; then BT=$SDK/build-tools/34.0.0;
else BT=$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1); fi
NDK_ROOT=${ANDROID_NDK_ROOT:-${ANDROID_NDK_HOME:-}}
if [ -z "$NDK_ROOT" ]; then
  if [ -d "$SDK/ndk/toolchains" ]; then NDK_ROOT=$SDK/ndk;
  else NDK_ROOT=$SDK/ndk/$(ls "$SDK/ndk" | sort -V | tail -1); fi
fi
NDK=$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
  export PATH=$JAVA_HOME/bin:$PATH
elif [ -x "$SDK/jdk17/bin/javac" ]; then
  export JAVA_HOME=$SDK/jdk17 PATH=$SDK/jdk17/bin:$PATH
fi
ANDROID_JAR=$SDK/platforms/android-34/android.jar
[ -f "$ANDROID_JAR" ] || ANDROID_JAR=$SDK/platforms/$(ls "$SDK/platforms" | sort -V | tail -1)/android.jar
cd "$(dirname "$0")"
# Fetch TinyASR models if missing (not stored in git)
HF=https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models
mkdir -p assets
[ -f assets/fa.tzf ] || { curl -fL "$HF/fa.tzf.gz" -o assets/fa.tzf.gz && gzip -df assets/fa.tzf.gz; }
[ -f assets/silero_vad.onnx ] || { curl -fL "$HF/silero_vad.onnx.gz" -o assets/silero_vad.onnx.gz && gzip -df assets/silero_vad.onnx.gz; }
# Speaker embedding model CAM++ (3D-Speaker, Apache-2.0) for diarization
[ -f assets/campplus.onnx ] || curl -fL "https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx" -o assets/campplus.onnx
# ONNX Runtime Android (MIT) — Java API + native libs for both ABIs
ORT_VER=1.20.0
if [ ! -f build-deps/onnxruntime/classes.jar ]; then
  mkdir -p build-deps/onnxruntime
  curl -fL "https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/$ORT_VER/onnxruntime-android-$ORT_VER.aar" -o build-deps/ort.aar
  (cd build-deps/onnxruntime && unzip -oq ../ort.aar classes.jar 'jni/arm64-v8a/*' 'jni/armeabi-v7a/*')
fi
# Argos translation models fa<->en bundled (offline from start); other languages downloadable in-app
for pair in fa_en en_fa; do
  if [ ! -f assets/argos/$pair/model/model.bin ]; then
    mkdir -p assets/argos/$pair/model build-deps/argos
    curl -fL "https://argos-net.com/v1/translate-${pair}-1_5.argosmodel" -o build-deps/argos/$pair.argosmodel
    (cd build-deps/argos && unzip -oq $pair.argosmodel)
    cp build-deps/argos/translate-${pair}-1_5/sentencepiece.model assets/argos/$pair/
    cp build-deps/argos/translate-${pair}-1_5/model/model.bin build-deps/argos/translate-${pair}-1_5/model/shared_vocabulary.txt assets/argos/$pair/model/
  fi
done
# CTranslate2 + SentencePiece native libs (built once, cached in build-deps)
if [ ! -f build-deps/ct2-build-arm64/libctranslate2.a ] || [ ! -f build-deps/ct2-build-armv7/libctranslate2.a ]; then
  bash build-native.sh
fi
[ -f assets/Vazirmatn.ttf ] || curl -fL "https://raw.githubusercontent.com/google/fonts/main/ofl/vazirmatn/Vazirmatn%5Bwght%5D.ttf" -o assets/Vazirmatn.ttf
TINYASR=${TINYASR_DIR:-$HOME/workspace/tools/tinyasr}
for t in aarch64-linux-android armv7-linux-androideabi; do
  [ -f "$TINYASR/target/$t/release/libtinyasr.a" ] || { echo "libtinyasr.a for $t not found under $TINYASR — build TinyASR first (see README)"; exit 1; }
done
rm -rf build lib && mkdir -p build/classes build/dex lib/arm64-v8a lib/armeabi-v7a
# native (both ABIs)
$NDK/aarch64-linux-android26-clang -O2 -fPIC -shared -I$TINYASR/include \
  jni/voicenote.c $TINYASR/target/aarch64-linux-android/release/libtinyasr.a \
  -o lib/arm64-v8a/libvoicenote.so -lm -ldl -llog
$NDK/armv7a-linux-androideabi26-clang -O2 -fPIC -shared -I$TINYASR/include \
  jni/voicenote.c $TINYASR/target/armv7-linux-androideabi/release/libtinyasr.a \
  -o lib/armeabi-v7a/libvoicenote.so -lm -ldl -llog
$NDK/llvm-strip lib/arm64-v8a/libvoicenote.so lib/armeabi-v7a/libvoicenote.so
# translation JNI (Argos via CTranslate2 + SentencePiece), both ABIs
$NDK/aarch64-linux-android26-clang++ -O2 -fPIC -shared -std=c++17 -Ibuild-deps/ct2-src/include -Ibuild-deps/sp-src/src jni/translate.cpp -Wl,--start-group build-deps/ct2-build-arm64/libctranslate2.a build-deps/sp-build-arm64/src/libsentencepiece.a $(find build-deps/ct2-build-arm64/third_party -name '*.a') -Wl,--end-group -o lib/arm64-v8a/libtranslate.so -llog -lm -ldl -fopenmp
$NDK/armv7a-linux-androideabi26-clang++ -O2 -fPIC -shared -std=c++17 -Ibuild-deps/ct2-src/include -Ibuild-deps/sp-src/src jni/translate.cpp -Wl,--start-group build-deps/ct2-build-armv7/libctranslate2.a build-deps/sp-build-armv7/src/libsentencepiece.a $(find build-deps/ct2-build-armv7/third_party -name '*.a') -Wl,--end-group -o lib/armeabi-v7a/libtranslate.so -llog -lm -ldl -fopenmp
$NDK/llvm-strip lib/arm64-v8a/libtranslate.so lib/armeabi-v7a/libtranslate.so
cp build-deps/onnxruntime/jni/arm64-v8a/libonnxruntime*.so lib/arm64-v8a/
cp build-deps/onnxruntime/jni/armeabi-v7a/libonnxruntime*.so lib/armeabi-v7a/
# java
javac -encoding UTF-8 -source 17 -target 17 -classpath $ANDROID_JAR:build-deps/onnxruntime/classes.jar \
  -d build/classes $(find src -name '*.java')
$BT/d8 --lib $ANDROID_JAR --min-api 26 --output build/dex \
  $(find build/classes -name '*.class') build-deps/onnxruntime/classes.jar
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
# three APK variants: universal (both ABIs), arm64-v8a only, armeabi-v7a only
make_apk() {  # $1 = output name, rest = lib dirs to include
  local out=$1; shift
  $BT/aapt2 compile --dir res -o build/res.zip
  $BT/aapt2 link -o build/app-unsigned.apk -I $ANDROID_JAR \
    --manifest AndroidManifest.xml -A assets --min-sdk-version 26 --target-sdk-version 34 \
    build/res.zip
  (cd build/dex && zip -q ../app-unsigned.apk classes.dex)
  zip -q -r build/app-unsigned.apk "$@"
  $BT/zipalign -f -p 4 build/app-unsigned.apk build/app-aligned.apk
  $BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
    --out "build/$out" build/app-aligned.apk
  $BT/apksigner verify "build/$out" && echo "SIGN_OK $out"
}
make_apk note-recorder-universal.apk lib/arm64-v8a lib/armeabi-v7a
make_apk note-recorder-arm64-v8a.apk lib/arm64-v8a
make_apk note-recorder-armeabi-v7a.apk lib/armeabi-v7a
cp build/note-recorder-universal.apk build/note-recorder.apk
ls -lh build/note-recorder-*.apk
