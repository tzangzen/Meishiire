[日本語](README.md) | [English](README.en.md) | **繁體中文** | [简体中文](README.zh-Hans.md)

# Meishiire

Meishiire（名刺入れ，名片夾）是一款 Android 名片管理應用程式。用手機掃描紙本名片，辨識在手機上完成，結果填入表單，再儲存到手機本機的資料庫中。

> 已在 Google Play 上架：[Meishiire](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire)。功能以下方「目前功能」為準，「開發計畫」裡的內容尚未完成。

## 背景

作者希望自己做一個名片管理工具，用來取代現有的名片應用程式。設計時以日本商務名片為主要對象，同時考慮中文、英文名片，以及正反面語言不同的雙語名片。

## 目前功能

**錄入**
- 應用程式內掃描：自動辨識名片邊框、透視校正、畫質優化（ML Kit Document Scanner）
- 正面、背面分別掃描；背面的文字併入同一張名片
- 從相簿或檔案匯入圖片
- CSV 批次匯入：自動辨識編碼（UTF-8、Windows-31J）、欄位對應介面、匯入結果統計
- 手動輸入、編輯、刪除
- 儲存名片影像時，自動縮到長邊 1600 像素（辨識更準，也更省空間）

**辨識與解析**

辨識有三種方式，依下面的順序，取最靠前且成功的那個，結果填入表單：
1. **連接 Gemini API 金鑰**（可選，預設關閉，在設定的「進階選項」裡）：使用你自己的 API 金鑰，名片影像和辨識出的文字會傳給 Google 的 Gemini API；開啟前有風險說明；金鑰用 Android Keystore 加密，不進入系統備份；可測試連線、選擇模型；無法使用時自動降級並提示
2. **本機AI直接讀取影像**（設定裡的開關）：端側 AI（AICore / Gemini Nano）直接看圖填表，不連網；只有部分機型支援
3. **規則解析**：離線文字辨識（ML Kit 日文、中文模型）加規則，**永遠開啟**，是所有手機的底線

辨識之後的整理：
- **AI 輸出修正層**：不論 AI 回傳什麼，都再統一整理一遍姓名（日、中、韓、西方各有規則）、電話、電子郵件、網址、地址、公司、職稱，拿不準的標成「不確定」；本機AI 和連接 Gemini 共用同一份
- 電話（總機、直撥、手機、傳真）、電子郵件、首頁、地址與郵遞區號、公司、部門、職稱、姓名與讀音；電話、電子郵件、網址要通過格式檢查，並與 OCR 文字交叉核對
- 辨識後名片的備註欄保持為空
- 姓名拆分：利用字元間距、姓氏詞典和讀音互相印證；證據不足時在表單裡提示「姓名的拆分是推測，請確認」
- 優先辨識語言（日、簡中、繁中、英）：每張名片記錄自己的語言；詳細頁可以「更換該名片語言後重新辨識」
- 「重新辨識」會從儲存的名片影像重新辨識，顯示新舊對比，逐項選擇，不會靜默覆蓋；兩種方式都成功時，也可以並排對比

**名片資訊**
- 姓與名分開，支援假名讀音
- 電話分總機、直撥、手機三欄；多個職稱；傳真、公司首頁、公司地址（含郵遞區號）
- 錄入日期、備註、標籤
- 會面記錄：日期、地點、紀要、待辦事項，一張名片可有多筆
- 人脈關聯：名片之間可以互相關聯，點擊可跳轉到對方的名片
- 詳細頁：頂欄有編輯、刪除和更多選單（存入通訊錄、名片 QR Code、分享 vCard）；名片圖片右下角的小圖示可翻到背面；沒有填寫的欄位不顯示；標籤、會面記錄、人脈關聯三個區塊帶加號入口
- 單擊詳細頁的名片圖片：全螢幕看大圖，可雙指縮放、放大後拖動；在大圖上長按：複製、儲存到相簿
- 長按詳細頁的名片圖片：複製、儲存到相簿、向右旋轉 90°、向左旋轉 90°、重新辨識、更換該名片語言後重新辨識
- 正反面翻面有 3D 動效

**查找與整理**
- 搜尋：點擊放大鏡圖示展開，即時搜尋，可與標籤篩選同時使用
- 多種排序（錄入時間、公司名、姓名讀音），按標籤篩選
- 多選：長按進入，可全選；批次匯出 CSV、批次匯出 ZIP、批次刪除
- 疑似重複名片偵測：只詢問，不自動處理；可選擇合併並更新、作為獨立名片保留、放棄
- 匯入時的重複提示：並排對比已有的與匯入的名片，差異項醒目標示，可逐項選擇用哪一邊；批次匯入有進度和彙總；只有姓名相同時預設保留兩張
- 名片縮圖：有掃描圖顯示掃描圖，沒有的顯示產生的名片樣式（固定為白底，不隨佈景主題變化）

**連動與分享**
- 點擊電話撥號、點擊電子郵件寄信、點擊地址開啟地圖、點擊首頁開啟瀏覽器
- 存入系統通訊錄
- 單張名片產生 vCard 分享，以及 QR Code
- 匯出全部名片為 CSV（帶 UTF-8 BOM，Excel 可直接開啟）

**備份與安全**
- 本機 ZIP 備份與還原（含名片圖片、會面記錄和人脈關聯）；還原時可選擇覆蓋或合併
- 應用程式鎖：使用手機的螢幕鎖定驗證（指紋、臉部、密碼等），可另設 4 位 PIN；有效期可選：每次回到應用程式都驗證，或離開 1、5、15 分鐘、1 小時後；應用程式鎖只限制介面顯示，不加密資料庫
- 應用程式當機後，下次啟動會顯示錯誤資訊，可以複製，方便回報問題

**外觀與設定**
- 淺色、深色、跟隨系統；Material 3；主畫面右下角為圓形「＋」按鈕
- 介面語言：日語、英語、繁體中文、簡體中文，可在應用程式內切換
- 啟動畫面：開啟應用程式鎖時，驗證通過後顯示 1.5 秒
- 已適配 Android 16 的邊到邊顯示；返回鍵使用新的寫法
- 設定裡有：外觀、語言（顯示語言與優先辨識語言）、應用程式鎖、辨識方式、進階選項（連接 Gemini API 金鑰）、資料管理、關於（隱私權政策、開放原始碼授權、意見回饋）

## 執行需求

- Android 8.0（API 26）及以上
- 掃描功能依賴 Google Play 服務；首次使用時，系統可能需要下載元件
- 「本機AI直接讀取影像」只在 Google 列出的部分機型上可用，其他機型使用規則解析
- 「連接 Gemini API 金鑰」需要連網和你自己的 API 金鑰

## 開發計畫

按階段推進，以下尚未完成：

| 方向 | 內容 |
|---|---|
| 辨識 | 提高規則解析（沒有 Gemini Nano 的手機上的唯一辨識方式）的辨識率；用真實名片建立辨識基準線，每次改動都能對比；統一讓規則解析的輸出也經過同一套整理 |
| 介面 | 四種語言的文案和介面設計統一 |
| 發布之後 | 應用程式內評價、應用程式內更新（可選）；WebDAV 備份、Google Drive 同步（視需要） |

## 技術堆疊

- 語言：Kotlin 2.0.21
- 介面：XML 版面配置，Material Components
- 儲存：SQLite（SQLiteOpenHelper），資料庫版本 6
- 文字辨識：Google ML Kit Text Recognition（日文與中文，內建模型）
- 掃描：ML Kit Document Scanner
- 端側 AI：ML Kit GenAI Prompt API（AICore）
- 外接 AI：Gemini API（REST），使用者自己的金鑰，Android Keystore 加密
- QR Code：ZXing（core）
- 生物辨識：AndroidX Biometric
- 最低系統版本：Android 8.0（API 26）；編譯和目標版本：Android 16（API 36）
- 建置：Gradle 8.12，Android Gradle Plugin 8.9.1，JDK 21
- 持續整合：GitHub Actions

## 建置

需要 JDK 21 和 Android SDK（包含 `platforms;android-36` 與 `build-tools;36.0.0`），並讓 `JAVA_HOME` 指向 JDK 21，讓 `ANDROID_HOME` 或 `local.properties` 裡的 `sdk.dir` 指向 Android SDK。在專案根目錄執行：

```bash
./gradlew assembleDebug
```

產生的安裝包位於 `app/build/outputs/apk/debug/`。`gradle.properties` 裡不要寫死 java home，否則 GitHub Actions 的建置會失敗。

應用程式 ID 與內部命名空間都是 `com.tzangzen.meishiire`。除錯版的應用程式 ID 帶 `.debug` 後綴，可以和發布版同時安裝在一支手機上。

執行單元測試：

```bash
./gradlew testDebugUnitTest
```

測試案例在 `app/src/test/` 下，涵蓋欄位解析、姓名拆分、AI 輸出修正層、辨識方式調度等。

## 除錯簽章

除錯版統一用倉庫裡的 `app/debug.keystore` 簽章（別名 `androiddebugkey`，密碼 `android`），本機建置和 GitHub Actions 建置使用同一把金鑰，所以兩邊的除錯版可以互相覆蓋安裝。簽章指紋記錄在 `app/debug.keystore.sha256`，`scripts/verify_version.sh` 會校驗。這把金鑰是公開的，只用於除錯版，永遠不要用於發布版；發布版的金鑰透過倉庫的 Secrets 提供。

## 版本號

版本號由根目錄 `version.properties` 裡的 `VERSION_CODE` 決定，`versionName` 由它推導（例如 872 對應 0.872）。只用 `scripts/set_version.sh` 修改（例如 `bash scripts/set_version.sh 0.873`），用 `scripts/verify_version.sh` 校驗編譯出的安裝包的版本號與簽章指紋；每次推送前，由維護者手動指定新的版本號，倉庫裡的推送前掛鉤（`.githooks/pre-push`，用 `scripts/setup_hooks.sh` 啟用）會強制攔截版本號未遞增的推送（可透過 ALLOW_SAME_VERSION=1 或 --no-verify 放行）。

## 發布

推送版本標籤會觸發 GitHub Actions 自動編譯。發布版使用發布簽章金鑰，金鑰透過倉庫的 Secrets 提供，不在程式碼倉庫中。工作流程定義在 `.github/workflows/` 下。正式版透過 Google Play 發布。

## 隱私

- 名片資料和名片圖片只儲存在本機；開發者沒有伺服器，應用程式沒有帳號系統，開發者不會收到你的名片資料
- 掃描（Google Play 服務提供的 ML Kit Document Scanner）、文字辨識（應用程式內建的 ML Kit 模型）和「本機AI直接讀取影像」（端側 Gemini Nano）都在本機完成，名片內容不會上傳
- Google Play 服務和 ML Kit 可能依照 Google 的隱私權政策收集診斷、效能等技術資訊
- 只有在你自己開啟「連接 Gemini API 金鑰」之後，名片影像和辨識出的文字才會透過你自己的金鑰傳給 Google；預設關閉，開啟前會說明風險；金鑰加密儲存，不進入系統備份
- 網路權限只用於你自己開啟的「連接 Gemini API 金鑰」
- 應用程式本身不使用統計工具，不會自動傳送當機報告；當機資訊只留在本機
- 應用程式不參與 Android 系統的雲端備份和裝置間遷移；換機只能用應用程式內的本機 ZIP 備份
- 應用程式不顯示廣告，也不包含廣告服務
- 隱私權政策（日、英、簡中、繁中）：https://meishiire.app/privacy.html ，應用程式「關於」頁裡有連結

## 目錄結構

```
app/src/main/java/com/tzangzen/meishiire/   主要程式碼（資料庫、各頁面、備份還原等）
  parser/                                   規則解析流水線與 AI 輸出修正層
  recognition/                              辨識方式調度（連接 Gemini、本機AI、規則解析）
app/src/main/res/                           版面配置與資源（含日、英、繁、簡四套文字）
app/src/test/                               單元測試與測試案例
scripts/                                    輔助腳本（版本號設定與校驗、啟用推送前掛鉤）
.githooks/                                  推送前掛鉤
.github/workflows/                          自動建置與發布
```

## 授權

本專案以 GNU General Public License v3.0（GPL-3.0）發布，全文見倉庫根目錄的 [LICENSE](LICENSE)。

應用程式使用的第三方函式庫各自遵循其授權（主要是 Apache License 2.0；Google ML Kit 等 Google 元件適用其各自條款），清單見應用程式內「設定 → 關於 → 開放原始碼授權」。

「Meishiire」「名刺入れ」這一名稱和應用程式圖示不隨 GPL-3.0 授權；基於本專案發布修改版時，請使用不同的名稱和圖示。

## 狀態說明

這是個人開發的專案，已在 [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) 上架，功能和介面仍在變動。
