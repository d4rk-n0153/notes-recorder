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
# ML Kit Translate deps (AAR/JAR from Google Maven, no Gradle).
# Always re-run: it regenerates build/AndroidManifest.xml from the source
# manifest, so version bumps and merge fixes can never go stale.
python3 tools/fetch_mlkit.py
[ -f assets/Vazirmatn.ttf ] || curl -fL "https://raw.githubusercontent.com/google/fonts/main/ofl/vazirmatn/Vazirmatn%5Bwght%5D.ttf" -o assets/Vazirmatn.ttf
TINYASR=${TINYASR_DIR:-$HOME/workspace/tools/tinyasr}
for t in aarch64-linux-android armv7-linux-androideabi; do
  [ -f "$TINYASR/target/$t/release/libtinyasr.a" ] || { echo "libtinyasr.a for $t not found under $TINYASR — build TinyASR first (see README)"; exit 1; }
done
cp build/AndroidManifest.xml /tmp/nr-manifest.xml
rm -rf build lib && mkdir -p build && cp /tmp/nr-manifest.xml build/AndroidManifest.xml
mkdir -p build/classes build/dex lib/arm64-v8a lib/armeabi-v7a
# native (both ABIs)
$NDK/aarch64-linux-android26-clang -O2 -fPIC -shared -I$TINYASR/include \
  jni/voicenote.c $TINYASR/target/aarch64-linux-android/release/libtinyasr.a \
  -o lib/arm64-v8a/libvoicenote.so -lm -ldl -llog
$NDK/armv7a-linux-androideabi26-clang -O2 -fPIC -shared -I$TINYASR/include \
  jni/voicenote.c $TINYASR/target/armv7-linux-androideabi/release/libtinyasr.a \
  -o lib/armeabi-v7a/libvoicenote.so -lm -ldl -llog
$NDK/llvm-strip lib/arm64-v8a/libvoicenote.so lib/armeabi-v7a/libvoicenote.so
cp build-deps/onnxruntime/jni/arm64-v8a/libonnxruntime*.so lib/arm64-v8a/
cp build-deps/onnxruntime/jni/armeabi-v7a/libonnxruntime*.so lib/armeabi-v7a/
# ML Kit native libs (libtranslate_jni.so etc.) extracted from the AARs
cp build-deps/mlkit/jni/arm64-v8a/*.so lib/arm64-v8a/ 2>/dev/null || true
cp build-deps/mlkit/jni/armeabi-v7a/*.so lib/armeabi-v7a/ 2>/dev/null || true
ls lib/arm64-v8a/libtranslate_jni.so lib/armeabi-v7a/libtranslate_jni.so
# java
MLKIT_CP=$(ls build-deps/mlkit/jars/*.jar | tr '\n' ':')
# compile library resources + generate R classes
mkdir -p build/res-compiled build/rjava
RES_ZIPS=""
for d in build-deps/mlkit/res/*/; do
  n=$(basename $d); $BT/aapt2 compile --dir "$d" -o build/res-compiled/$n.zip && RES_ZIPS="$RES_ZIPS build/res-compiled/$n.zip"
done
$BT/aapt2 compile --dir res -o build/res-compiled/app.zip
$BT/aapt2 link -o build/res-only.apk -I $ANDROID_JAR --manifest build/AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34 --java build/rjava \
  --extra-packages "$(cat build-deps/mlkit/packages.txt)" build/res-compiled/app.zip $RES_ZIPS
javac -encoding UTF-8 -source 17 -target 17 -classpath $ANDROID_JAR:build-deps/onnxruntime/classes.jar:$MLKIT_CP \
  -d build/classes $(find src build/rjava -name '*.java')
$BT/d8 --lib $ANDROID_JAR --min-api 26 --output build/dex \
  $(find build/classes -name '*.class') build-deps/onnxruntime/classes.jar build-deps/mlkit/jars/*.jar
if [ -n "$KEYSTORE_BASE64" ]; then
  # Release signing: passwords must come from the environment (CI secrets).
  # No hardcoded fallback here — fail loudly instead of signing wrong.
  if [ -z "$KEYSTORE_PASSWORD" ]; then
    echo "ERROR: KEYSTORE_BASE64 is set but KEYSTORE_PASSWORD is not." >&2
    echo "Add KEYSTORE_PASSWORD (and KEY_PASSWORD if it differs) as CI secrets" >&2
    echo "with the current release keystore password, then rebuild." >&2
    exit 1
  fi
  KS_PASS=$KEYSTORE_PASSWORD
  KEY_PASS=${KEY_PASSWORD:-$KEYSTORE_PASSWORD}
  printf '%s' "$KEYSTORE_BASE64" | base64 -d > release.keystore
  KS=release.keystore
elif [ -f debug.keystore ]; then
  KS=debug.keystore
  KS_PASS=${KEYSTORE_PASSWORD:-android}
  KEY_PASS=${KEY_PASSWORD:-android}
else
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
  KS=debug.keystore
  KS_PASS=android
  KEY_PASS=android
fi
# three APK variants: universal (both ABIs), arm64-v8a only, armeabi-v7a only
make_apk() {  # $1 = output name, rest = lib dirs to include
  local out=$1; shift
  rm -rf build/assets && mkdir -p build/assets
  cp -r assets/* build/assets/
  $BT/aapt2 link -o build/app-unsigned.apk -I $ANDROID_JAR \
    --manifest build/AndroidManifest.xml -A build/assets --min-sdk-version 26 --target-sdk-version 34 \
    build/res-compiled/app.zip $RES_ZIPS
  (cd build/dex && zip -q ../app-unsigned.apk classes*.dex)
  zip -q -r build/app-unsigned.apk "$@"
  $BT/zipalign -f -p 4 build/app-unsigned.apk build/app-aligned.apk
  $BT/apksigner sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KEY_PASS" \
    --out "build/$out" build/app-aligned.apk
  $BT/apksigner verify "build/$out" && echo "SIGN_OK $out"
}
make_apk note-recorder-universal.apk lib/arm64-v8a lib/armeabi-v7a
make_apk note-recorder-arm64-v8a.apk lib/arm64-v8a
make_apk note-recorder-armeabi-v7a.apk lib/armeabi-v7a
cp build/note-recorder-universal.apk build/note-recorder.apk
ls -lh build/note-recorder-*.apk
