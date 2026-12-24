[日本語](README.md) | [English](README.en.md) | **繁體中文** | [简体中文](README.zh-Hans.md)

# Meishiire（名刺入れ，名片夾）

Meishiire 是一款 Android 名片管理 App。用手機拍下紙本名片，它會讀出姓名、公司、電話、電子郵件等資訊並整理好。辨識在手機上完成，預設設定下名片資料不會傳到外部。

[**在 Google Play 取得**](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) · [官方網站 (meishiire.app)](https://meishiire.app/zh-hant/)

## 特色

- 掃描和文字辨識在手機上完成，不用註冊帳號
- 辨識、搜尋和備份不需要網路。拍攝畫面第一次使用時，可能需要先下載
- 不顯示廣告，也沒有內建廣告服務
- 以日本名片為主，也支援中文和英文，正反面語言不同的名片也能處理
- 資料可以匯出為 ZIP 和 CSV，換手機時從備份還原

## 適合什麼人

- 不想把名片資料交給雲端，只想存在自己手機裡
- 想用免費、沒有廣告、不必註冊帳號的應用程式
- 想用 CSV 從其他名片應用程式搬過來

沒有 iPhone 版與網頁版，也沒有團隊共享功能，不適合公司多人共用。

<p align="center">
<img src="docs/screenshots/01-list-dark.png" width="190" alt="名片列表（深色）"> <img src="docs/screenshots/02-detail.png" width="190" alt="名片詳情"> <img src="docs/screenshots/03-settings.png" width="190" alt="設定"> <img src="docs/screenshots/04-list-light.png" width="190" alt="名片列表（淺色）">
</p>

<p align="center"><sub>畫面為日文介面。名片皆為合成的範例資料。</sub></p>

## 可以做什麼

**新增名片**
- 用相機拍名片（自動偵測邊框並校正變形）；正面、背面分別拍
- 也可以從相簿圖片或 CSV 檔案匯入，或直接手動輸入
- 自動讀出姓名、公司、部門、職稱、電話、電子郵件、首頁、地址並填好；沒把握的項目會標成「不確定」
- 日文、中文、英文自動判斷（也可以手動指定語言）
- 儲存前可以確認、修改；儲存後還能重新辨識，和原本的內容比較後選擇

**查找與整理**
- 依姓名、公司名、備註等搜尋；按標籤篩選；可排序
- 會面記錄（日期、地點、內容、下一步待辦），名片之間可建立「介紹人」「同事」等關聯
- 長按名片進入多選，可批次匯出或刪除
- 遇到可能重複的名片會提醒，不會擅自刪除，比較內容後再決定是否合併
- 名片圖片可以旋轉擺正

**使用與分享**
- 點一下就能撥號、寄信、開啟地圖或首頁
- 存入手機通訊錄；用 vCard 或 QR Code 分享
- ZIP 備份與還原、匯出 CSV（Excel 可開啟），兩者都可以加密碼

**安全**
- 應用程式鎖：使用手機螢幕鎖定（指紋、臉部、密碼），可另設 4 位 PIN
- 介面語言有日語、英語、繁體中文、簡體中文；支援淺色與深色

### 名片是怎麼辨識的

什麼都不用設定，就能只在手機裡完成辨識。需要的話可以再加上 AI。

1. 基本辨識（永遠開啟）：手機內的文字辨識加規則，不向外傳送任何內容
2. 本機 AI（可選；僅支援的機型，在設定中開啟）：手機內建的 AI（Gemini Nano）直接讀名片圖片，名片內容不向外傳送
3. 外接 AI（可選，預設關閉）：用你自己的 API 金鑰，使用 Gemini、Anthropic（Claude）或相容 OpenAI 的服務其中之一。名片圖片與文字會傳給該服務，費用依對方規定

開啟 AI 後，會和基本辨識的結果結合（兩者都開啟時以外接 AI 優先）。即使使用外接 AI，電話、傳真與地址仍採用基本辨識的結果。AI 失敗時會自動改用其他方式並告知你。

## 執行需求

- Android 8.0（API 26）及以上的 64 位元 ARM（arm64-v8a）手機
- 掃描功能使用 Google Play 服務；首次使用時，系統可能會下載所需元件
- 「外接 AI」需要連網和你自己的 API 金鑰

## 隱私

- 名片資料和名片圖片只儲存在手機上。開發者沒有伺服器，應用程式也沒有帳號系統，開發者不會收到你的名片資料
- 掃描、文字辨識和「本機AI直接讀取影像」都在手機上完成，名片內容不會傳出
- Google Play 服務和 ML Kit 可能依照 Google 的隱私權政策收集診斷、效能等技術資訊
- 只有在你自己開啟「外接 AI」之後，名片影像和辨識出的文字才會透過你自己的金鑰傳給所選的服務（Google 的 Gemini、Anthropic，或你自行指定的 OpenAI 相容服務）。金鑰加密儲存，不進入系統備份
- 應用程式本身不使用統計工具，也不會自動傳送當機報告
- 應用程式不參與 Android 系統的雲端備份和裝置間遷移；換手機請使用應用程式內的 ZIP 備份
- 隱私權政策（日、英、簡中、繁中）：https://meishiire.app/privacy.html ，應用程式「關於」頁裡也有連結

## 給開發者

**技術堆疊**：Kotlin 2.0.21、XML 版面配置（Material Components）、SQLite（SQLiteOpenHelper）、PP-OCRv6（文字辨識，用 MNN 在手機上執行）、OpenCV、ML Kit（Document Scanner、GenAI Prompt API）、Gemini／Anthropic／OpenAI 相容 API（REST）、ZXing、AndroidX Biometric。minSdk 26，compile／target 36。Gradle 8.12、Android Gradle Plugin 8.9.1、JDK 21。CI 使用 GitHub Actions。

**建置**：需要 JDK 21 和 Android SDK（`platforms;android-36`、`build-tools;36.0.0`）。設定好 `JAVA_HOME` 和 `ANDROID_HOME`（或 `local.properties` 裡的 `sdk.dir`），在專案根目錄執行：

```bash
./gradlew assembleDebug        # 在 app/build/outputs/apk/debug/ 產生 APK
```

應用程式 ID 是 `com.tzangzen.meishiire`；除錯版帶 `.debug` 後綴，可以和發布版同時安裝在一支手機上。`gradle.properties` 裡不要寫死 java home（否則 GitHub Actions 的建置會失敗）。

**目錄結構**

```
app/src/main/java/com/tzangzen/meishiire/   主要程式碼（資料庫、各頁面、備份還原等）
  parser/                                   規則解析流水線與 AI 輸出修正層
  recognition/                              辨識方式調度（外接 AI、本機AI、規則解析）
app/src/main/res/                           版面配置與資源（日、英、繁、簡四套文字）
scripts/、.githooks/                        輔助腳本與推送前掛鉤
.github/workflows/                          自動建置
```

除錯簽章、版本號和發布流程見 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 授權

以 GNU General Public License v3.0（GPL-3.0）發布，全文見 [LICENSE](LICENSE)。

應用程式使用的第三方函式庫各自遵循其授權（主要是 Apache License 2.0；Google ML Kit 等元件適用其各自條款），清單見應用程式內「設定 → 關於 → 開放原始碼授權」。

依 GPL-3.0 第 7 條的附加許可，允許將本程式與 Google ML Kit 及 Google Play 服務的函式庫（依其各自條款提供的非自由軟體）連結並一併散布；這些函式庫不受 GPL-3.0 約束。

「Meishiire」「名刺入れ」這一名稱和應用程式圖示不隨 GPL-3.0 授權；基於本專案發布修改版時，請使用不同的名稱和圖示。

## 支持開發

應用程式免費、無廣告。若想支持開發，可透過 [GitHub Sponsors](https://github.com/sponsors/tzangzen) 贊助。完全自願，不影響任何功能與使用條件。

## 狀態說明

這是個人開發的專案，已在 [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) 上架，功能和介面仍在變動。

相關連結：[官方網站](https://meishiire.app/zh-hant/) / [下載指南](https://meishiire.app/zh-hant/download.html) / [功能介紹](https://meishiire.app/zh-hant/guide.html) / [裝置端 AI 辨識](https://meishiire.app/zh-hant/on-device-ai.html) / [備份與 CSV 匯入](https://meishiire.app/zh-hant/backup.html) / [Gemini API 連線](https://meishiire.app/zh-hant/gemini-api.html) / [隱私權政策](https://meishiire.app/zh-hant/privacy.html)
