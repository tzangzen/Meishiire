#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
NDK="${ANDROID_NDK_HOME:-$HOME/android-sdk/ndk/28.2.13676358}"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
MNN_INC="$HOME/meishiire-ws/ocr-lab/mnn-build/MNN-3.6.1/include"
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a/libori_jni.so"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
unzip -q "$ROOT/app/libs/ppocr-mnn-1.0.0.aar" "jni/arm64-v8a/libMNN.so" -d "$TMP"
mkdir -p "$(dirname "$OUT")"
"$BIN/aarch64-linux-android26-clang++" -std=c++17 -Os -fPIC -shared -I"$MNN_INC" "$ROOT/tools/ori-jni/ori_jni.cpp" \
  -L"$TMP/jni/arm64-v8a" -lMNN -static-libstdc++ -llog -Wl,-soname,libori_jni.so \
  -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -o "$OUT"
"$BIN/llvm-strip" --strip-unneeded "$OUT"
"$BIN/llvm-readelf" -lW "$OUT" | grep -E 'Type|LOAD'
