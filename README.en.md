[日本語](README.md) | **English** | [繁體中文](README.zh-Hant.md) | [简体中文](README.zh-Hans.md)

# Meishiire

Meishiire (名刺入れ, "business card holder") is an Android app for managing business cards. You scan a paper card with your phone, recognition runs on the device, the result fills in a form, and it is saved to a database on your phone.

> Available on Google Play: [Meishiire](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire). "Current features" below describes what exists today; items under "Roadmap" are not done yet.

## Background

The author wanted a card manager of their own to replace the existing card apps. It is designed mainly around Japanese business cards, while also covering Chinese and English cards and bilingual cards whose front and back are in different languages.

## Current features

**Capture**
- In-app scanning: automatic card edge detection, perspective correction, image enhancement (ML Kit Document Scanner)
- Scan the front and back separately; text from the back is merged into the same card
- Import images from the gallery or files
- Bulk CSV import: automatic encoding detection (UTF-8, Windows-31J), a column mapping screen, and an import summary
- Manual entry, editing and deletion
- Card images are scaled down to 1600 px on the long side when saved (better recognition, less storage)

**Recognition and parsing**

There are three recognition methods. They are tried in the order below, and the first one that succeeds fills in the form:
1. **Connect Gemini API Key** (optional, off by default, under Advanced in Settings): uses your own API key; the card image and recognized text are sent to Google's Gemini API. A risk notice is shown before you turn it on. The key is encrypted with Android Keystore and excluded from system backups. You can test the connection and choose a model; if it is unavailable, the app falls back automatically and tells you
2. **On-device AI direct image reading** (a switch in Settings): on-device AI (AICore / Gemini Nano) looks at the image and fills in the form directly, with no network. Only some devices support it
3. **Rule-based parsing**: offline text recognition (ML Kit Japanese and Chinese models) plus rules. It is **always on** and is the baseline on every phone

Cleanup after recognition:
- **AI output correction layer**: whatever the AI returns, names (Japanese, Chinese, Korean and Western rules), phone numbers, email, URLs, addresses, companies and job titles are normalized again, and anything uncertain is marked "uncertain". On-device AI and Gemini share the same layer
- Phone (main line, direct, mobile, fax), email, website, address and postal code, company, department, job title, and name with reading. Phone, email and URLs must pass format checks and are cross-checked against the OCR text
- The notes field of a recognized card stays empty
- Name splitting: character spacing, a surname dictionary and the reading are checked against each other; when the evidence is weak, the form says "The name split is a guess, please check it"
- Preferred recognition language (Japanese, Simplified Chinese, Traditional Chinese, English): each card records its own language; the detail screen offers "Change Card Language & Re-recognize"
- "Re-recognize" runs recognition again from the saved card image and shows old and new values side by side so you pick item by item; nothing is overwritten silently. When both methods succeed, you can also compare them side by side

**Card information**
- Family name and given name are stored separately, with kana readings
- Phone has three fields (main, direct, mobile); multiple job titles; fax, company website, company address (with postal code)
- Date added, notes, tags
- Meeting records: date, place, minutes and to-dos; a card can have many
- Connections: link cards to each other and tap to jump to the other card
- Detail screen: the top bar has edit, delete and a more menu (save to contacts, card QR code, share vCard); a small icon at the bottom right of the card image flips to the back; empty fields are hidden; tags, meeting records and connections each have a plus button
- Tap the card image on the detail screen for a full-screen view with pinch zoom and drag; long-press the full-screen image for copy and save to gallery
- Long-press the card image on the detail screen: copy, save to gallery, rotate 90° right, rotate 90° left, re-recognize, change card language and re-recognize
- A 3D flip animation between front and back

**Search and organization**
- Search: tap the magnifier to expand, results update as you type, and it works together with tag filters
- Several sort orders (date added, company name, name reading) and tag filtering
- Multi-select: long-press to start, select all; bulk export to CSV, bulk export to ZIP, bulk delete
- Possible duplicate detection: it only asks and never acts on its own; choose merge and update, keep as a separate card, or cancel
- Duplicate prompt on import: the existing card and the imported card side by side, differences highlighted, and you choose which side to use per item; bulk import shows progress and a summary; when only the name matches, both cards are kept by default
- Card thumbnails: the scanned image if there is one, otherwise a generated card layout (always a white background, independent of the theme)

**Integration and sharing**
- Tap a phone number to call, an email to write, an address to open a map, a website to open the browser
- Save to the system contacts
- Share a single card as a vCard, or as a QR code
- Export all cards as CSV (with a UTF-8 BOM, so Excel opens it directly)

**Backup and security**
- Local ZIP backup and restore (including card images, meeting records and connections); on restore you can overwrite or merge
- App lock: uses the phone's screen lock (fingerprint, face, password, etc.) with an optional 4-digit PIN; the timeout is your choice: every time you return to the app, or after being away for 1, 5, 15 minutes or 1 hour; the lock only restricts what is shown and does not encrypt the database
- After a crash, the next launch shows the error text so you can copy it and report the problem

**Appearance and settings**
- Light, dark or follow the system; Material 3; a round "+" button at the bottom right of the main screen
- Interface language: Japanese, English, Traditional Chinese, Simplified Chinese, switchable inside the app
- Launch screen: shown for 1.5 seconds after authentication when the app lock is on
- Edge-to-edge display for Android 16; the back gesture uses the new API
- Settings contain: appearance, language (display language and preferred recognition language), app lock, recognition method, Advanced (Connect Gemini API Key), data management, About (privacy policy, open source licenses, feedback)

## Requirements

- Android 8.0 (API 26) or later
- Scanning depends on Google Play services; on first use the system may need to download components
- "On-device AI direct image reading" works only on the devices Google lists; other devices use rule-based parsing
- "Connect Gemini API Key" needs a network connection and your own API key

## Roadmap

Work proceeds in stages. The following is not done yet:

| Area | Content |
|---|---|
| Recognition | Improve the accuracy of rule-based parsing (the only method on phones without Gemini Nano); build a baseline from real cards so every change can be compared; run rule-based output through the same cleanup |
| UI | Align the wording and design across the four languages |
| After release | In-app review, in-app updates (optional); WebDAV backup and Google Drive sync (if needed) |

## Tech stack

- Language: Kotlin 2.0.21
- UI: XML layouts, Material Components
- Storage: SQLite (SQLiteOpenHelper), database version 6
- Text recognition: Google ML Kit Text Recognition (Japanese and Chinese, bundled models)
- Scanning: ML Kit Document Scanner
- On-device AI: ML Kit GenAI Prompt API (AICore)
- External AI: Gemini API (REST), the user's own key, encrypted with Android Keystore
- QR codes: ZXing (core)
- Biometrics: AndroidX Biometric
- Minimum OS: Android 8.0 (API 26); compile and target: Android 16 (API 36)
- Build: Gradle 8.12, Android Gradle Plugin 8.9.1, JDK 21
- CI: GitHub Actions

## Build

You need JDK 21 and the Android SDK (including `platforms;android-36` and `build-tools;36.0.0`). Point `JAVA_HOME` to JDK 21, and point `ANDROID_HOME` or `sdk.dir` in `local.properties` to the Android SDK. From the project root:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. Do not hard-code a java home in `gradle.properties`, or the GitHub Actions build will fail.

The application ID and internal namespace are both `com.tzangzen.meishiire`. The debug build's application ID has a `.debug` suffix, so it can be installed on the same phone as the release build.

Run the unit tests:

```bash
./gradlew testDebugUnitTest
```

The tests are under `app/src/test/` and cover field parsing, name splitting, the AI output correction layer, recognition method dispatch, and more.

## Debug signing

Every debug build is signed with `app/debug.keystore` in the repository (alias `androiddebugkey`, password `android`). Local builds and GitHub Actions builds use the same key, so debug builds from either side can be installed over each other. The signing fingerprint is recorded in `app/debug.keystore.sha256` and checked by `scripts/verify_version.sh`. This key is public and only for debug builds; never use it for a release. The release key is supplied through the repository's Secrets.

## Version numbers

The version is set by `VERSION_CODE` in `version.properties` at the root, and `versionName` is derived from it (for example 872 gives 0.872). Change it only with `scripts/set_version.sh` (for example `bash scripts/set_version.sh 0.873`), and check the version number and signing fingerprint of a built APK with `scripts/verify_version.sh`. Before each push the maintainer sets the new version number by hand, and the pre-push hook in the repository (`.githooks/pre-push`, enabled with `scripts/setup_hooks.sh`) blocks any push whose version number has not increased (ALLOW_SAME_VERSION=1 or --no-verify lets it through).

## Releases

Pushing a version tag triggers an automatic GitHub Actions build. Release builds are signed with the release key, which is supplied through the repository's Secrets and is not in the repository. Workflow definitions are under `.github/workflows/`. Official releases are distributed through Google Play.

## Privacy

- Card data and card images are stored only on your phone; the developer has no server, the app has no accounts, and the developer never receives your card data
- Scanning (ML Kit Document Scanner, provided by Google Play services), text recognition (the ML Kit models bundled in the app) and "On-device AI direct image reading" (Gemini Nano on the device) all run on the phone, and card content is not uploaded
- Google Play services and ML Kit may collect technical information such as diagnostics and performance, under Google's privacy policy
- Only after you turn on "Connect Gemini API Key" yourself are the card image and recognized text sent to Google using your own key; it is off by default, the risks are explained before you enable it, and the key is stored encrypted and excluded from system backups
- The network permission is used only for "Connect Gemini API Key", which you turn on yourself
- The app itself uses no analytics and sends no crash reports automatically; crash information stays on the phone
- The app does not take part in Android cloud backup or device-to-device transfer; the only way to move to a new phone is the app's local ZIP backup
- The app shows no ads and contains no advertising services
- Privacy policy (Japanese, English, Simplified Chinese, Traditional Chinese): https://meishiire.app/privacy.html , also linked from the app's About page

## Directory structure

```
app/src/main/java/com/tzangzen/meishiire/   main code (database, screens, backup and restore, etc.)
  parser/                                   rule-based parsing pipeline and AI output correction layer
  recognition/                              recognition dispatch (Gemini, on-device AI, rule-based)
app/src/main/res/                           layouts and resources (text in Japanese, English, Traditional and Simplified Chinese)
app/src/test/                               unit tests and test cases
scripts/                                    helper scripts (set and verify version, enable the pre-push hook)
.githooks/                                  pre-push hook
.github/workflows/                          automatic builds and releases
```

## License

This project is released under the GNU General Public License v3.0 (GPL-3.0); the full text is in [LICENSE](LICENSE) at the repository root.

Third-party libraries used by the app follow their own licenses (mostly Apache License 2.0; Google components such as ML Kit are covered by their own terms). The list is in the app under "Settings → About → Open source licenses".

The name "Meishiire" / "名刺入れ" and the app icon are not licensed under GPL-3.0. If you publish a modified version based on this project, please use a different name and icon.

## Status

This is a personal project, available on [Google Play](https://play.google.com/store/apps/details?id=com.tzangzen.meishiire); features and screens are still changing.
