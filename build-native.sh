#!/bin/bash
set -e
mkdir -p "$(dirname "$0")/build-deps" && cd "$(dirname "$0")/build-deps"
NDK=${ANDROID_NDK_ROOT:-${ANDROID_NDK_HOME:-$HOME/workspace/android-sdk/ndk}}
[ -d "$NDK/build" ] || NDK=$(ls -d ${ANDROID_SDK_ROOT:-$HOME/workspace/android-sdk}/ndk/*/ | sort -V | tail -1)
# fetch sources if missing
[ -d ct2-src ] || git clone --depth 1 --branch v4.9.5 https://github.com/OpenNMT/CTranslate2.git ct2-src
(cd ct2-src && git submodule update --init --depth 1 third_party/ruy third_party/cpu_features third_party/spdlog third_party/cxxopts && cd third_party/ruy && git submodule update --init --depth 1 third_party/cpuinfo)
# armv7: NEON enum only defined for arm64 upstream; enable for 32-bit NEON too
python3 ../patch-ct2.py ct2-src
[ -d sp-src ] || git clone --depth 1 --branch v0.2.1 https://github.com/google/sentencepiece.git sp-src
build_abi(){
  abi=$1; tag=$2
  cmake -DCMAKE_POLICY_VERSION_MINIMUM=3.5 -S ct2-src -B ct2-build-$tag -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake -DANDROID_ABI=$abi -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DWITH_MKL=OFF -DWITH_DNNL=OFF -DWITH_OPENBLAS=OFF -DWITH_RUY=ON -DOPENMP_RUNTIME=COMP -DENABLE_CPU_DISPATCH=OFF -DBUILD_SHARED_LIBS=OFF -DWITH_CUDA=OFF -DBUILD_CLI=OFF -DBUILD_TESTS=OFF
  cmake --build ct2-build-$tag -j4
  cmake -DCMAKE_POLICY_VERSION_MINIMUM=3.5 -S sp-src -B sp-build-$tag -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake -DANDROID_ABI=$abi -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DSPM_ENABLE_TCMALLOC=OFF -DSPM_ENABLE_SHARED=OFF -DSPM_BUILD_TEST=OFF
  cmake --build sp-build-$tag -j4 --target sentencepiece-static || true
  [ -f sp-build-$tag/src/libsentencepiece.a ]
}
build_abi arm64-v8a arm64
build_abi armeabi-v7a armv7
echo NATIVE_BUILD_OK
