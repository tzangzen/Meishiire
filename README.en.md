[日本語](README.md) | **English** | [繁體中文](README.zh-Hant.md) | [简体中文](README.zh-Hans.md)

# Meishiire (名刺入れ)

An Android app for managing business cards. Photograph a paper card with your phone and the name, company, phone number, email and more are read and organized for you. Recognition runs on the device, and by default your card data does not leave it.

[**Get it on Google Play**](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire) · [Official Website (meishiire.app)](https://meishiire.app/en/)

## Highlights

- **Recognition on the device**: scanning and text recognition run entirely on your phone. No account is needed
- **Works offline**: scan, recognize, search and back up without a network connection
- **No ads**: the app shows no ads and contains no advertising services
- **Built around Japanese business cards, with Chinese and English too**: bilingual cards with different languages on the front and back are supported
- **Your data stays yours**: export to ZIP and CSV, and restore from a backup when you change phones

## Who it is for

- You want to keep business card data on your own phone, not in someone else’s cloud
- You want something free, with no ads and no account
- You want to move over from another card app using CSV

There is no iPhone or web version, and no team sharing, so it is not suited to shared company use.

<p align="center">
<img src="docs/screenshots/01-list-dark.png" width="190" alt="Card list (dark)"> <img src="docs/screenshots/02-detail.png" width="190" alt="Card detail"> <img src="docs/screenshots/03-settings.png" width="190" alt="Settings"> <img src="docs/screenshots/04-list-light.png" width="190" alt="Card list (light)">
</p>

<p align="center"><sub>Screenshots show the Japanese UI. All cards are synthetic sample data.</sub></p>

## What you can do

**Add cards**
- Photograph a card with the camera (automatic edge detection and perspective correction); front and back are captured separately
- Import from images in your gallery or from a CSV file, or simply type a card in
- Name, company, department, job title, phone, email, website and address are read and filled in; fields the app is unsure about are marked “uncertain”
- Japanese, Chinese and English are detected automatically (you can also choose the language)
- Check and fix the result before saving. You can read a saved card again and compare it with what you had

**Find and organize**
- Search by name, company, notes and more; filter by tag; sort
- Meeting records (date, place, details, next to-do) and links between cards such as “introducer” or “colleague”
- Long-press a card to select several, then export or delete them together
- You are told when two cards may be the same person; nothing is removed without your review
- Rotate card images to fix their orientation

**Use and share**
- Tap to call, write an email, open a map or a website
- Save to your phone’s contacts; share as a vCard or QR code
- Back up and restore with ZIP; export CSV (opens in Excel). Both can be password protected

**Stay secure**
- App lock with your phone’s screen lock (fingerprint, face, password) and an optional 4-digit PIN
- Interface in Japanese, English, Traditional or Simplified Chinese; light and dark themes

### How cards are read

With no setup at all, cards are read entirely on your phone. You can add AI if you like.

1. **Basic reading** (always on): on-device text recognition plus rules. Nothing is sent anywhere
2. **On-device AI** (optional; supported devices only, turn it on in Settings): the AI built into the phone (Gemini Nano) reads the card image directly. Nothing is sent anywhere
3. **External AI** (optional, off by default): uses Gemini, Anthropic (Claude) or an OpenAI-compatible service with your own API key. The card image and text are sent to that service, which may charge you

When AI is on, its result is combined with the basic reading (external AI takes precedence if both are on). Even with external AI, phone, fax and address come from the basic reading. If the AI fails, the app switches to another method and tells you.

## Requirements

- A 64-bit ARM (arm64-v8a) device with Android 8.0 (API 26) or later
- Scanning uses Google Play services; on first use the system may download the components it needs
- "External AI" needs an internet connection and your own API key

## Privacy

- Card data and card images are stored only on your phone. The developer has no server and the app has no accounts, so your card data never reaches the developer
- Scanning, text recognition and "On-device AI direct image reading" run on the phone, and card content is not sent anywhere
- Google Play services and ML Kit may collect technical information such as diagnostics and performance, under Google's privacy policy
- Only after you turn on "External AI" yourself are the card image and recognized text sent, with your own key, to the service you chose (Google's Gemini, Anthropic, or an OpenAI-compatible service you specify). The key is stored encrypted and excluded from system backups
- The app itself uses no analytics and sends no crash reports automatically
- The app does not take part in Android cloud backup or device-to-device transfer; use the app's ZIP backup when you change phones
- Privacy policy (Japanese, English, Simplified Chinese, Traditional Chinese): https://meishiire.app/privacy.html , also linked from the app's About page

## For developers

**Tech stack**: Kotlin 2.0.21, XML layouts (Material Components), SQLite (SQLiteOpenHelper), ML Kit (text recognition, Document Scanner, GenAI Prompt API), Gemini, Anthropic and OpenAI-compatible APIs (REST), ZXing, AndroidX Biometric. minSdk 26, compile/target 36. Gradle 8.12, Android Gradle Plugin 8.9.1, JDK 21. CI runs on GitHub Actions.

**Build**: you need JDK 21 and the Android SDK (`platforms;android-36`, `build-tools;36.0.0`). Set `JAVA_HOME` and `ANDROID_HOME` (or `sdk.dir` in `local.properties`), then from the project root:

```bash
./gradlew assembleDebug        # writes the APK to app/build/outputs/apk/debug/
```

The application ID is `com.tzangzen.meishiire`; the debug build adds a `.debug` suffix, so it can be installed next to the release build. Do not hard-code a java home in `gradle.properties` (the GitHub Actions build would fail).

**Directory structure**

```
app/src/main/java/com/tzangzen/meishiire/   main code (database, screens, backup and restore, etc.)
  parser/                                   rule-based parsing pipeline and AI output correction layer
  recognition/                              recognition dispatch (external AI, on-device AI, rule-based)
app/src/main/res/                           layouts and resources (Japanese, English, Traditional and Simplified Chinese text)
scripts/, .githooks/                        helper scripts and the pre-push hook
.github/workflows/                          automatic builds and releases
```

Debug signing, version numbers and the release process are described in [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Released under the GNU General Public License v3.0 (GPL-3.0); see [LICENSE](LICENSE) for the full text.

Third-party libraries used by the app follow their own licenses (mostly Apache License 2.0; Google components such as ML Kit are covered by their own terms). The list is in the app under "Settings → About → Open source licenses".

As an additional permission under section 7 of GPL-3.0, you may link this program with, and convey it together with, the Google ML Kit and Google Play services libraries, which are non-free software provided under their own terms and are not covered by GPL-3.0.

The name "Meishiire" / "名刺入れ" and the app icon are not licensed under GPL-3.0. If you publish a modified version based on this project, please use a different name and icon.

## Support development

The app is free and ad-free. If you would like to support its development, you can do so through [GitHub Sponsors](https://github.com/sponsors/tzangzen). It is entirely optional and changes nothing about features or terms.

## Status

This is a personal project. It is available on [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire), and features and screens are still changing.

Links: [Official Website](https://meishiire.app/en/) / [Download](https://meishiire.app/en/download.html) / [Feature Guide](https://meishiire.app/en/guide.html) / [On-Device AI](https://meishiire.app/en/on-device-ai.html) / [Backup & CSV Import](https://meishiire.app/en/backup.html) / [Gemini API](https://meishiire.app/en/gemini-api.html) / [Privacy Policy](https://meishiire.app/en/privacy.html)
