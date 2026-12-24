**日本語** | [English](README.en.md) | [繁體中文](README.zh-Hant.md) | [简体中文](README.zh-Hans.md)

# Meishiire（名刺入れ）

紙の名刺をスマートフォンで撮るだけで、氏名・会社・電話・メールなどを読み取って整理できる、Android 向けの名刺管理アプリです。認識は端末の中で行い、初期設定では名刺のデータは端末の外に出ません。

[**Google Play で入手**](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) · [公式サイト (meishiire.app)](https://meishiire.app/)

## 特長

- **端末内で認識**：スキャンと文字認識は端末上で完結します。アカウント登録は不要です
- **オフラインで使える**：ネットワークがなくても、スキャン、認識、検索、バックアップができます
- **広告なし**：広告は表示せず、広告サービスも含みません
- **日本の名刺を中心に、中国語・英語にも対応**：表と裏で言語が違うバイリンガル名刺も扱えます
- **自分のデータは自分で管理**：ZIP と CSV で書き出せ、機種変更もバックアップから復元できます

## こんな方に

- 名刺のデータをクラウドに預けず、自分のスマートフォンで管理したい方
- 無料・広告なし・アカウント登録なしで使いたい方
- ほかの名刺アプリから CSV で移行したい方

iPhone 版と Web 版はありません。社内で名刺を共有する機能もないため、チームで使う用途には向きません。

<p align="center">
<img src="docs/screenshots/01-list-dark.png" width="190" alt="名刺一覧（ダーク）"> <img src="docs/screenshots/02-detail.png" width="190" alt="名刺詳細"> <img src="docs/screenshots/03-settings.png" width="190" alt="設定"> <img src="docs/screenshots/04-list-light.png" width="190" alt="名刺一覧（ライト）">
</p>

<p align="center"><sub>画面は日本語表示です。名刺はすべて合成データです。</sub></p>

## できること

**取り込む**
- カメラで名刺を撮影（枠の自動検出と歪みの補正つき）。表と裏を別々に取り込めます
- アルバムの画像や CSV ファイルからも取り込めます。手入力だけの登録もできます
- 氏名、会社、部署、役職、電話、メール、ホームページ、住所を読み取って入力欄に入れます。自信のない項目には「不確か」と表示します
- 日本語・中国語・英語は自動で判定します（言語の指定もできます）
- 読み取り結果は保存前に確認・修正できます。保存後にもう一度読み取り、前の内容と比べて選ぶこともできます

**探す・整理する**
- 氏名、会社名、メモなどで検索。タグで絞り込み、並べ替えもできます
- 面会の記録（日付、場所、内容、次の ToDo）と、「紹介者」「同僚」などの名刺どうしの関連づけ
- 名刺を長押しすると複数選択になり、まとめて書き出し・削除できます
- 同じ名刺かもしれないときは知らせます。勝手に消さず、内容を比べてから統合できます
- 名刺の画像は回転して向きを直せます

**使う・共有する**
- 電話、メール、地図、ホームページをワンタップで開けます
- 連絡先アプリへの保存、vCard や QR コードでの共有
- ZIP でのバックアップと復元、CSV での書き出し（Excel で開けます）。どちらもパスワードを設定できます

**安全に使う**
- アプリロック：端末の画面ロック（指紋・顔・パスワード）と、任意の 4 桁 PIN
- 表示言語は日本語、英語、繁体字中国語、簡体字中国語。ライト／ダーク対応

### 読み取りのしくみ

特別な設定をしなくても、スマートフォンの中だけで読み取れます。希望する方は AI を追加できます。

1. **基本の読み取り**（常にオン）：端末内の文字認識とルールで読み取ります。通信しません
2. **端末内 AI**（任意。対応機種のみ、設定でオン）：スマートフォンに内蔵された AI（Gemini Nano）が名刺の画像を直接読みます。通信しません
3. **外部 AI**（任意。初期設定はオフ）：ご自身の API キーで、Gemini、Anthropic（Claude）、OpenAI 互換サービスのうち 1 つを使います。名刺の画像と文字がそのサービスに送られ、料金は各社の定めによります

AI をオンにすると、基本の読み取りと組み合わせて結果を作ります（両方オンなら外部 AI を優先）。外部 AI を使う場合も、電話番号・FAX・住所は基本の読み取りの結果を使います。AI が失敗したときは、ほかの方式に切り替えてお知らせします。

## 動作要件

- Android 8.0（API 26）以上の 64 ビット ARM（arm64-v8a）端末
- スキャンには Google Play 開発者サービスを使います。初回に、システムが必要なコンポーネントをダウンロードすることがあります
- 「外部AI連携」には、インターネット接続とご自身の API キーが必要です

## プライバシー

- 名刺データと名刺画像は端末内にのみ保存されます。開発者のサーバーはなく、アプリにアカウントもないため、名刺データが開発者に届くことはありません
- スキャン、文字認識、「端末内AI画像直接読み取り」は端末上で完結し、名刺の内容は送信されません
- Google Play 開発者サービスと ML Kit は、Google のプライバシーポリシーに従って、診断や性能などの技術情報を収集することがあります
- ご自身で「外部AI連携」を有効にしたときに限り、名刺画像と認識した文字が、ご自身のキーを使って、選択したサービス（Google の Gemini、Anthropic、またはご自身が指定した OpenAI 互換サービス）に送信されます。キーは暗号化して保存され、システムバックアップには含まれません
- アプリ自体は解析ツールを使わず、クラッシュレポートも自動送信しません
- アプリは Android のクラウドバックアップや端末間の移行に参加しません。機種変更にはアプリ内の ZIP バックアップを使います
- プライバシーポリシー（日・英・簡中・繁中）：https://meishiire.app/privacy.html 。アプリの「アプリについて」からも開けます

## 開発者向け

**技術スタック**：Kotlin 2.0.21、XML レイアウト（Material Components）、SQLite（SQLiteOpenHelper）、ML Kit（文字認識、Document Scanner、GenAI Prompt API）、Gemini／Anthropic／OpenAI 互換 API（REST）、ZXing、AndroidX Biometric。minSdk 26、compile／target 36。Gradle 8.12、Android Gradle Plugin 8.9.1、JDK 21。CI は GitHub Actions。

**ビルド**：JDK 21 と Android SDK（`platforms;android-36`、`build-tools;36.0.0`）が必要です。`JAVA_HOME` と `ANDROID_HOME`（または `local.properties` の `sdk.dir`）を設定して、ルートで実行します。

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/ に APK を生成
```

アプリ ID は `com.tzangzen.meishiire` で、デバッグ版には `.debug` が付くため、リリース版と同じ端末に併存できます。`gradle.properties` に java home を固定で書かないでください（GitHub Actions のビルドが失敗します）。

**ディレクトリ構成**

```
app/src/main/java/com/tzangzen/meishiire/   主なコード（データベース、各画面、バックアップと復元など）
  parser/                                   ルール解析のパイプラインと AI 出力の補正レイヤー
  recognition/                              認識方式の切り替え（外部AI、端末内AI、ルール解析）
app/src/main/res/                           レイアウトとリソース（日・英・繁・簡の文言）
scripts/、.githooks/                        補助スクリプトとプッシュ前フック
.github/workflows/                          自動ビルドとリリース
```

デバッグ署名、バージョン番号、リリースの手順は [CONTRIBUTING.md](CONTRIBUTING.md) にまとめています。

## ライセンス

GNU General Public License v3.0（GPL-3.0）で公開しています。全文は [LICENSE](LICENSE) をご覧ください。

アプリが使うサードパーティのライブラリは、それぞれのライセンスに従います（主に Apache License 2.0。Google ML Kit などには各自の条件が適用されます）。一覧はアプリ内の「設定 → アプリについて → オープンソースライセンス」にあります。

GPL-3.0 第 7 条に基づく追加許諾として、本プログラムを Google ML Kit および Google Play 開発者サービスのライブラリ（各自の条件で提供される非フリーのソフトウェア）とリンクして配布することを許可します。これらのライブラリは GPL-3.0 の対象外です。

「Meishiire」「名刺入れ」という名称とアプリのアイコンは GPL-3.0 の対象外です。本プロジェクトをもとに改変版を公開する場合は、別の名称とアイコンを使ってください。

## 開発を支援する

無料・広告なしで公開しています。開発を応援していただける場合は、[GitHub Sponsors](https://github.com/sponsors/tzangzen) からご支援いただけます。ご支援は任意で、機能や利用条件は変わりません。

## ステータス

個人で開発しているプロジェクトです。[Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) で公開中で、機能と画面は今後も変わります。

関連リンク：[公式サイト](https://meishiire.app/) / [ダウンロード](https://meishiire.app/download.html) / [機能紹介](https://meishiire.app/guide.html) / [端末内AI認識](https://meishiire.app/on-device-ai.html) / [バックアップとCSV取り込み](https://meishiire.app/backup.html) / [Gemini API連携](https://meishiire.app/gemini-api.html) / [プライバシーポリシー](https://meishiire.app/privacy.html)
