#!/bin/bash
# build.sh <上游源码目录> —— 只重编 Kotlin，把 classes.jar 换进 app/libs 的 AAR（裁剪版 libMNN.so 与 JNI 原样保留）。
set -euo pipefail
SRC=$(realpath "$1"); HERE=$(dirname "$(realpath "$0")"); AAR=$HERE/../../app/libs/ppocr-mnn-1.0.0.aar
git -C "$SRC" apply --check "$HERE/box-score.patch" 2>/dev/null && git -C "$SRC" apply "$HERE/box-score.patch"
git -C "$SRC" apply -R --check "$HERE/box-score.patch"   # 确认补丁已在
(cd "$SRC" && ANDROID_HOME=${ANDROID_HOME:-$HOME/android-sdk} ./gradlew -q :ocr:syncReleaseLibJars)
T=$(mktemp -d); cp "$SRC/ocr/build/intermediates/aar_main_jar/release/syncReleaseLibJars/classes.jar" "$T/"
(cd "$T" && zip -q "$(realpath "$AAR")" classes.jar); rm -rf "$T"
