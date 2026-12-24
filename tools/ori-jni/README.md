# ori-jni
依赖 NDK r28c 与 `MNN-3.6.1` 头文件，从 `ppocr-mnn-1.0.0.aar` 提取 `libMNN.so` 链接并产出 `libori_jni.so`。
运行：`bash tools/ori-jni/build.sh`
输出：`app/src/main/jniLibs/arm64-v8a/libori_jni.so`（已 strip 且 16KB 页对齐）。
末尾会打印 `LOAD` 段对齐检查（`Align` 应为 `0x4000`）。
