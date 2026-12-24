# Contributing / Maintainer notes

This file collects the maintainer-side procedures that do not belong in the README. Issues and pull requests are welcome; by contributing you agree that your contribution is released under GPL-3.0 (see [LICENSE](LICENSE)). The name "Meishiire" / 名刺入れ and the app icon are not covered by that license. By contributing you also agree that the additional permission stated in the README's License section (GPL-3.0 section 7, for Google ML Kit and Google Play services) applies to your contribution.

## Build

See "For developers" in the README. The test suite is kept in the maintainer's private repository because its fixtures are not suitable for publication.

## Debug signing

Every debug build is signed with `app/debug.keystore` in the repository (alias `androiddebugkey`, password `android`). Local builds and GitHub Actions builds use the same key, so debug builds from either side can be installed over each other. The signing fingerprint is recorded in `app/debug.keystore.sha256` and checked by `scripts/verify_version.sh`.

This key is public and only for debug builds; never use it for a release. The release key is supplied through the repository's Secrets and is not in the repository.

## Version numbers

The version is set by `VERSION_CODE` in `version.properties` at the root; `versionName` is derived from it (for example 872 gives 0.872).

- Change it only with `scripts/set_version.sh` (for example `bash scripts/set_version.sh 0.873`).
- Check the version number and signing fingerprint of a built APK with `scripts/verify_version.sh`.
- A push that changes what goes into the APK needs a higher version number, set by hand by the maintainer. The pre-push hook (`.githooks/pre-push`, enabled with `scripts/setup_hooks.sh`) blocks it otherwise. Pushes that only touch documentation or repository configuration (root `*.md`, `docs/`, `tools/`, `.github/`, `.githooks/`) pass without a version change.

## Releases

- Pushing to `main` does not trigger any build. The workflow (`.github/workflows/android-build.yml`) only runs when started by hand, and it builds a debug APK; this needs no secrets.
- A manual run of that workflow with the release option also builds a signed release APK and AAB; it needs three repository secrets: `TZANGZEN_MEISHIIRE_KEYSTORE_BASE64`, `TZANGZEN_MEISHIIRE_KEYSTORE_PASSWORD` and `TZANGZEN_MEISHIIRE_KEY_PASSWORD`. The files are kept as workflow artifacts for a few days only.
- Creating a tag or a GitHub release does not trigger any build.
- This repository does not offer APK downloads.
- Official releases are distributed through Google Play.

## Roadmap

Not done yet: better accuracy for rule-based parsing (the only method on phones without Gemini Nano), with a baseline built from real cards so every change can be compared; aligning wording and design across the four languages; in-app review and in-app updates (optional); WebDAV backup and Google Drive sync (if needed).
