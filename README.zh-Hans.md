[日本語](README.md) | [English](README.en.md) | [繁體中文](README.zh-Hant.md) | **简体中文**

# Meishiire（名刺入れ，名片夹）

Meishiire 是一款 Android 名片管理应用。用手机拍下纸质名片，它会读出姓名、公司、电话、邮箱等信息并整理好。识别在手机上完成，默认设置下名片数据不会发到外部。

[**在 Google Play 获取**](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) · [官方网站 (meishiire.app)](https://meishiire.app/zh-hans/)

## 特色

- 扫描和文字识别在手机上完成，不用注册账号
- 识别、搜索和备份不需要网络。拍摄界面第一次使用时，可能需要先下载
- 不显示广告，也没有内置广告服务
- 以日本名片为主，也支持中文和英文，正反面语言不同的名片也能处理
- 数据可以导出为 ZIP 和 CSV，换手机时从备份恢复

## 适合什么人

- 不想把名片数据交给云端，只想保存在自己手机里
- 想用免费、没有广告、不用注册账号的应用
- 想用 CSV 从别的名片应用搬过来

没有 iPhone 版和网页版，也没有团队共享功能，不适合公司多人共用。

<p align="center">
<img src="docs/screenshots/01-list-dark.png" width="190" alt="名片列表（深色）"> <img src="docs/screenshots/02-detail.png" width="190" alt="名片详情"> <img src="docs/screenshots/03-settings.png" width="190" alt="设置"> <img src="docs/screenshots/04-list-light.png" width="190" alt="名片列表（浅色）">
</p>

<p align="center"><sub>画面为日语界面。名片均为合成的示例数据。</sub></p>

## 可以做什么

**添加名片**
- 用相机拍名片（自动检测边框并矫正变形）；正面、背面分别拍
- 也可以从相册图片或 CSV 文件导入，或者直接手动输入
- 自动读出姓名、公司、部门、职位、电话、邮箱、主页、地址并填好；拿不准的项目会标成“不确定”
- 日文、中文、英文自动判断（也可以手动指定语言）
- 保存前可以确认、修改；保存后还能重新识别，和原来的内容对比后选择

**查找与整理**
- 按姓名、公司名、备注等搜索；按标签筛选；可排序
- 会面记录（日期、地点、内容、下一步待办），名片之间可以建立“介绍人”“同事”等关联
- 长按名片进入多选，可批量导出或删除
- 遇到可能重复的名片会提醒，不会擅自删除，对比内容后再决定是否合并
- 名片图片可以旋转摆正

**使用与分享**
- 点一下就能拨号、发邮件、打开地图或主页
- 存入手机通讯录；用 vCard 或二维码分享
- ZIP 备份与恢复、导出 CSV（Excel 可打开），两者都可以加密码

**安全**
- 应用锁：使用手机锁屏验证（指纹、面部、密码），可另设 4 位 PIN
- 界面语言有日语、英语、繁体中文、简体中文；支持浅色与深色

### 名片是怎么识别的

什么都不用设置，就能只在手机里完成识别。需要的话可以再加上 AI。

1. 基本识别（始终开启）：手机内的文字识别加规则，不联网发送任何内容
2. 本地 AI（可选；仅支持的机型，在设置中开启）：手机内置的 AI（Gemini Nano）直接读名片图片，名片内容不向外发送
3. 外接 AI（可选，默认关闭）：用你自己的 API 密钥，使用 Gemini、Anthropic（Claude）或兼容 OpenAI 的服务中的一个。名片图片和文字会发送给该服务，费用按对方规定

开启 AI 后，会和基本识别的结果结合（两者都开启时以外接 AI 优先）。即使使用外接 AI，电话、传真和地址仍采用基本识别的结果。AI 失败时会自动换用其他方式并提示你。

## 运行要求

- Android 8.0（API 26）及以上的 64 位 ARM（arm64-v8a）手机
- 扫描功能使用 Google Play 服务；首次使用时，系统可能会下载所需组件
- “外接 AI”需要联网和你自己的 API 密钥

## 隐私

- 名片数据和名片图片只保存在手机上。开发者没有服务器，应用也没有账号系统，开发者不会收到你的名片数据
- 扫描、文字识别和“本地AI直接读取图像”都在手机上完成，名片内容不会传出
- Google Play 服务和 ML Kit 可能按照 Google 的隐私政策收集诊断、性能等技术信息
- 只有在你自己开启“外接 AI”之后，名片图像和识别出的文字才会通过你自己的密钥发给所选的服务（Google 的 Gemini、Anthropic，或你自行指定的 OpenAI 兼容服务）。密钥加密保存，不进入系统备份
- 应用本身不使用统计工具，也不会自动发送崩溃报告
- 应用不参与 Android 系统的云备份和设备间迁移；换手机请使用应用内的 ZIP 备份
- 隐私政策（日、英、简中、繁中）：https://meishiire.app/privacy.html ，应用“关于”页里也有链接

## 面向开发者

**技术栈**：Kotlin 2.0.21、XML 布局（Material Components）、SQLite（SQLiteOpenHelper）、PP-OCRv6（文字识别，用 MNN 在手机上运行）、OpenCV、ML Kit（Document Scanner、GenAI Prompt API）、Gemini／Anthropic／OpenAI 兼容 API（REST）、ZXing、AndroidX Biometric。minSdk 26，compile／target 36。Gradle 8.12、Android Gradle Plugin 8.9.1、JDK 21。CI 使用 GitHub Actions。

**构建**：需要 JDK 21 和 Android SDK（`platforms;android-36`、`build-tools;36.0.0`）。设置好 `JAVA_HOME` 和 `ANDROID_HOME`（或 `local.properties` 里的 `sdk.dir`），在项目根目录执行：

```bash
./gradlew assembleDebug        # 在 app/build/outputs/apk/debug/ 生成 APK
```

应用 ID 是 `com.tzangzen.meishiire`；调试版带 `.debug` 后缀，可以和发布版同时安装在一部手机上。`gradle.properties` 里不要写死 java home（否则 GitHub Actions 的构建会失败）。

**目录结构**

```
app/src/main/java/com/tzangzen/meishiire/   主要代码（数据库、各页面、备份恢复等）
  parser/                                   规则解析流水线与 AI 输出修正层
  recognition/                              识别方式调度（外接 AI、本地AI、规则解析）
app/src/main/res/                           布局与资源（日、英、繁、简四套文字）
scripts/、.githooks/                        辅助脚本与推送前钩子
.github/workflows/                          自动构建
```

调试签名、版本号和发布流程见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 许可证

以 GNU General Public License v3.0（GPL-3.0）发布，全文见 [LICENSE](LICENSE)。

应用使用的第三方库各自遵循其许可证（主要是 Apache License 2.0；Google ML Kit 等组件适用其各自条款），清单见应用内“设置 → 关于 → 开源许可”。

依据 GPL-3.0 第 7 条的附加许可，允许将本程序与 Google ML Kit 及 Google Play 服务的库（按其各自条款提供的非自由软件）链接并一并分发；这些库不受 GPL-3.0 约束。

“Meishiire”“名刺入れ”这一名称和应用图标不随 GPL-3.0 授权；基于本项目发布修改版时，请使用不同的名称和图标。

## 支持开发

应用免费、无广告。如果想支持开发，可以通过 [GitHub Sponsors](https://github.com/sponsors/tzangzen) 赞助。完全自愿，不影响任何功能和使用条件。

## 状态说明

这是个人开发的项目，已在 [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) 上架，功能和界面仍在变动。

相关链接：[官方网站](https://meishiire.app/zh-hans/) / [下载指南](https://meishiire.app/zh-hans/download.html) / [功能介绍](https://meishiire.app/zh-hans/guide.html) / [端侧 AI 识别](https://meishiire.app/zh-hans/on-device-ai.html) / [备份与 CSV 导入](https://meishiire.app/zh-hans/backup.html) / [Gemini API 连接](https://meishiire.app/zh-hans/gemini-api.html) / [隐私政策](https://meishiire.app/zh-hans/privacy.html)
