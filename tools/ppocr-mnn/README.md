# ppocr-mnn 本地补丁

上游 https://github.com/xxddccaa/ppocr-v6-mnn-android 提交 `bb6c8f1`（Apache-2.0）。

`box-score.patch`：检测框打分由外接正矩形均值改为旋转矩形内均值（对齐 PaddleOCR box_score_fast）。原实现会整行丢掉稍有倾斜的长行。用纯 Kotlin 实现：裁剪版 OpenCV 没有导出 `fillConvexPoly`／`mean`。

补丁同时去掉 `jvmToolchain(17)`（不强制 JDK 17，AGP 要求不低于 17 即可；字节码目标仍为 17）。

重编：`bash tools/ppocr-mnn/build.sh <上游源码目录>`
