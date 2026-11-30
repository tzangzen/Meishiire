[日本語](README.md) | [English](README.en.md) | [繁體中文](README.zh-Hant.md) | **简体中文**

# Meishiire

Meishiire（名刺入れ，名片夹）是一款 Android 名片管理应用。用手机扫描纸质名片，识别在手机上完成，结果填入表单，再保存到手机本地的数据库中。

> 已在 Google Play 上架：[Meishiire](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire)。功能以下方“当前功能”为准，“开发计划”里的内容尚未完成。

## 背景

作者希望自己做一个名片管理工具，用来替代现有的名片应用。设计时以日本商务名片为主要对象，同时考虑中文、英文名片，以及正反面语言不同的双语名片。

## 当前功能

**录入**
- 应用内扫描：自动识别名片边框、透视矫正、画质优化（ML Kit Document Scanner）
- 正面、背面分别扫描；背面的文字并入同一张名片
- 从相册或文件导入图片
- CSV 批量导入：自动识别编码（UTF-8、Windows-31J）、列映射界面、导入结果统计
- 手动录入、编辑、删除
- 保存名片图像时，自动缩到长边 1600 像素（识别更准，也更省空间）

**识别与解析**

识别有三种方式，按下面的顺序，取最靠前且成功的那个，结果填入表单：
1. **连接 Gemini API Key**（可选，默认关闭，在设置的“高级选项”里）：使用你自己的 API 密钥，名片图像和识别出的文字会发给 Google 的 Gemini API；开启前有风险说明；密钥用 Android Keystore 加密，不进入系统备份；可测试连接、选择模型；不可用时自动降级并提示
2. **本地AI直接读取图像**（设置里的开关）：端侧 AI（AICore / Gemini Nano）直接看图填表，不联网；只有部分机型支持
3. **规则解析**：离线文字识别（ML Kit 日文、中文模型）加规则，**总是开着**，是所有手机的底线

识别之后的整理：
- **AI 输出修正层**：不论 AI 返回什么，都再统一整理一遍姓名（日、中、韩、西方各有规则）、电话、邮箱、网址、地址、公司、头衔，拿不准的标成“不确定”；本地AI和连接 Gemini 共用一份
- 电话（总机、直通、手机、传真）、邮箱、主页、地址与邮编、公司、部署、头衔、姓名与读音；电话、邮箱、网址要通过格式检查，并与 OCR 文字交叉核对
- 识别后名片的备注栏保持为空
- 姓名拆分：利用字符间距、姓氏词典和读音互相印证；证据不足时在表单里提示“姓名的拆分是推测，请确认”
- 优先识别语言（日、简中、繁中、英）：每张名片记录自己的语言；详情页可以“更换该名片语言后重新识别”
- “重新识别”会从保存的名片图像重新识别，显示新旧对比，逐项选择，不会静默覆盖；两种方式都成功时，也可以并排对比

**名片信息**
- 姓与名分开，支持假名读音
- 电话分总机、直通、手机三栏；多个头衔；传真、公司主页、公司地址（含邮编）
- 录入日期、备注、标签
- 会面记录：日期、地点、纪要、待办事项，一张名片可有多条
- 人脉关联：名片之间可以互相关联，点击可跳转到对方的名片
- 详情页：顶栏有编辑、删除和更多菜单（存入通讯录、名片二维码、分享 vCard）；名片图片右下角的小图标可翻到背面；没有填写的字段不显示；标签、会面记录、人脉关联三个区块带加号入口
- 单击详情页的名片图片：全屏看大图，可双指缩放、放大后拖动；在大图上长按：复制、保存到相册
- 长按详情页的名片图片：复制、保存到相册、向右旋转 90°、向左旋转 90°、重新识别、更换该名片语言后重新识别
- 正反面翻面有 3D 动效

**查找与整理**
- 搜索：点击放大镜图标展开，实时搜索，可与标签筛选同时使用
- 多种排序（录入时间、公司名、姓名读音），按标签筛选
- 多选：长按进入，可全选；批量导出 CSV、批量导出 ZIP、批量删除
- 疑似重复名片检测：只询问，不自动处理；可选择合并并更新、作为独立名片保留、放弃
- 导入时的重复提示：并排对比已有的与导入的名片，差异项高亮，可逐项选择用哪一边；批量导入有进度和汇总；只有姓名相同时默认保留两张
- 名片缩略图：有扫描图显示扫描图，没有的显示生成的名片样式（固定为白底，不随主题变化）

**联动与分享**
- 点击电话拨号、点击邮箱发邮件、点击地址打开地图、点击主页打开浏览器
- 存入系统通讯录
- 单张名片生成 vCard 分享，以及二维码
- 导出全部名片为 CSV（带 UTF-8 BOM，Excel 可直接打开）

**备份与安全**
- 本地 ZIP 备份与恢复（含名片图片、会面记录和人脉关联）；恢复时可选择覆盖或合并
- 应用锁：使用手机的锁屏验证（指纹、面部、密码等），可另设 4 位 PIN；有效期可选：每次回到应用都验证，或离开 1、5、15 分钟、1 小时后；应用锁只限制界面显示，不加密数据库
- 应用崩溃后，下次启动会显示错误信息，可以复制，方便反馈问题

**外观与设置**
- 浅色、深色、跟随系统；Material 3；主界面右下角为圆形“＋”按钮
- 界面语言：日语、英语、繁体中文、简体中文，可在应用内切换
- 启动画面：开启应用锁时，验证通过后显示 1.5 秒
- 已适配 Android 16 的边到边显示；返回键使用新的写法
- 设置里有：外观、语言（显示语言与优先识别语言）、应用锁、识别方式、高级选项（连接 Gemini API Key）、数据管理、关于（隐私政策、开源许可、反馈）

## 运行要求

- Android 8.0（API 26）及以上
- 扫描功能依赖 Google Play 服务；首次使用时，系统可能需要下载组件
- “本地AI直接读取图像”只在 Google 列出的部分机型上可用，其他机型使用规则解析
- “连接 Gemini API Key”需要联网和你自己的 API 密钥

## 开发计划

按阶段推进，以下尚未完成：

| 方向 | 内容 |
|---|---|
| 识别 | 提高规则解析（没有 Gemini Nano 的手机上的唯一识别方式）的识别率；用真实名片建立识别基线，每次改动都能对比；统一让规则解析的输出也经过同一套整理 |
| 界面 | 四种语言的文案和界面设计统一 |
| 发布之后 | 应用内评价、应用内更新（可选）；WebDAV 备份、Google Drive 同步（视需要） |

## 技术栈

- 语言：Kotlin 2.0.21
- 界面：XML 布局，Material Components
- 存储：SQLite（SQLiteOpenHelper），数据库版本 6
- 文字识别：Google ML Kit Text Recognition（日文与中文，内置模型）
- 扫描：ML Kit Document Scanner
- 端侧 AI：ML Kit GenAI Prompt API（AICore）
- 外接 AI：Gemini API（REST），用户自己的密钥，Android Keystore 加密
- 二维码：ZXing（core）
- 生物识别：AndroidX Biometric
- 最低系统版本：Android 8.0（API 26）；编译和目标版本：Android 16（API 36）
- 构建：Gradle 8.12，Android Gradle Plugin 8.9.1，JDK 21
- 持续集成：GitHub Actions

## 构建

需要 JDK 21 和 Android SDK（包含 `platforms;android-36` 与 `build-tools;36.0.0`），并让 `JAVA_HOME` 指向 JDK 21，让 `ANDROID_HOME` 或 `local.properties` 里的 `sdk.dir` 指向 Android SDK。在项目根目录执行：

```bash
./gradlew assembleDebug
```

生成的安装包位于 `app/build/outputs/apk/debug/`。`gradle.properties` 里不要写死 java home，否则 GitHub Actions 的构建会失败。

应用 ID 与内部命名空间都是 `com.tzangzen.meishiire`。调试版的应用 ID 带 `.debug` 后缀，可以和发布版同时安装在一台手机上。

运行单元测试：

```bash
./gradlew testDebugUnitTest
```

测试用例在 `app/src/test/` 下，覆盖字段解析、姓名拆分、AI 输出修正层、识别方式调度等。

## 调试签名

调试版统一用仓库里的 `app/debug.keystore` 签名（别名 `androiddebugkey`，密码 `android`），本地构建和 GitHub Actions 构建使用同一把密钥，所以两边的调试版可以互相覆盖安装。签名指纹记录在 `app/debug.keystore.sha256`，`scripts/verify_version.sh` 会校验。这把密钥是公开的，只用于调试版，永远不要用于发布版；发布版的密钥通过仓库的 Secrets 提供。

## 版本号

版本号由根目录 `version.properties` 里的 `VERSION_CODE` 决定，`versionName` 由它推导（例如 872 对应 0.872）。只用 `scripts/set_version.sh` 修改（例如 `bash scripts/set_version.sh 0.873`），用 `scripts/verify_version.sh` 校验编译出的安装包的版本号与签名指纹；每次推送前，由维护者手动指定新的版本号，仓库里的推送前钩子（`.githooks/pre-push`，用 `scripts/setup_hooks.sh` 启用）会强制拦截版本号未递增的推送（可通过 ALLOW_SAME_VERSION=1 或 --no-verify 放行）。

## 发布

推送版本标签会触发 GitHub Actions 自动编译。发布版使用发布签名密钥，密钥通过仓库的 Secrets 提供，不在代码仓库中。工作流定义在 `.github/workflows/` 下。正式版通过 Google Play 发布。

## 隐私

- 名片数据和名片图片只保存在本机；开发者没有服务器，应用没有账号系统，开发者不会收到你的名片数据
- 扫描（Google Play 服务提供的 ML Kit Document Scanner）、文字识别（应用内置的 ML Kit 模型）和“本地AI直接读取图像”（端侧 Gemini Nano）都在本机完成，名片内容不会上传
- Google Play 服务和 ML Kit 可能按照 Google 的隐私政策收集诊断、性能等技术信息
- 只有在你自己开启“连接 Gemini API Key”之后，名片图像和识别出的文字才会通过你自己的密钥发给 Google；默认关闭，开启前会说明风险；密钥加密保存，不进入系统备份
- 网络权限只用于你自己开启的“连接 Gemini API Key”
- 应用本身不使用统计工具，不会自动发送崩溃报告；崩溃信息只留在本机
- 应用不参与 Android 系统的云备份和设备间迁移；换机只能用应用内的本地 ZIP 备份
- 应用不显示广告，也不包含广告服务
- 隐私政策（日、英、简中、繁中）：https://meishiire.app/privacy.html ，应用“关于”页里有链接

## 目录结构

```
app/src/main/java/com/tzangzen/meishiire/   主要代码（数据库、各页面、备份恢复等）
  parser/                                   规则解析流水线与 AI 输出修正层
  recognition/                              识别方式调度（连接 Gemini、本地AI、规则解析）
app/src/main/res/                           布局与资源（含日、英、繁、简四套文字）
app/src/test/                               单元测试与测试用例
scripts/                                    辅助脚本（版本号设置与校验、启用推送前钩子）
.githooks/                                  推送前钩子
.github/workflows/                          自动构建与发布
```

## 许可证

本项目以 GNU General Public License v3.0（GPL-3.0）发布，全文见仓库根目录的 [LICENSE](LICENSE)。

应用使用的第三方库各自遵循其许可证（主要是 Apache License 2.0；Google ML Kit 等 Google 组件适用其各自条款），清单见应用内“设置 → 关于 → 开源许可”。

“Meishiire”“名刺入れ”这一名称和应用图标不随 GPL-3.0 授权；基于本项目发布修改版时，请使用不同的名称和图标。

## 状态说明

这是个人开发的项目，已在 [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) 上架，功能和界面仍在变动。
