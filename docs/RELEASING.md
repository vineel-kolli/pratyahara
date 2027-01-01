# Release and Signing Guide

This document describes how to prepare, sign, verify and publish a Pratyāhāra Android release.

## Release Requirements

Before creating a release:

- Complete relevant unit tests and compile checks.
- Test the release APK on a physical Android device.
- Verify focus sessions, app blocking and scheduled restrictions.
- Test Instagram Reels and YouTube Shorts restrictions.
- Review the README and developer documentation.
- Check the application version and release notes.

## Versioning

The application version is configured in `app/build.gradle.kts`.

```kotlin
defaultConfig {
    versionCode = 1
    versionName = "1.0"
}
```

For every new release:

- Increase `versionCode`.
- Update `versionName` appropriately.
- Do not reuse a version code already published.

Android uses the version code to distinguish newer releases from older installations.

## Release Signing

Release APKs must be signed with the project's private release key.

The signing configuration reads these Gradle properties:

- `PRATYAHARA_STORE_FILE`
- `PRATYAHARA_KEY_ALIAS`
- `PRATYAHARA_STORE_PASSWORD_B64`
- `PRATYAHARA_KEY_PASSWORD_B64`

The password properties contain Base64-encoded values. Base64 is encoding, not encryption.

Keep signing credentials outside the repository. Never commit:

- Keystore files (`.jks` or `.keystore`).
- Keystore passwords.
- Key passwords.
- Local signing configuration files.

The repository `.gitignore` excludes common signing files, but developers must still check Git status before committing.

## Protect the Release Key

The release keystore is essential for publishing compatible updates.

- Keep secure backups of the keystore.
- Store passwords separately and securely.
- Restrict filesystem permissions.
- Never share the private keystore publicly.
- Do not generate a new signing key for an existing published application.

Losing the release key can prevent normal signed updates to the published application.

## Build a Release APK

From the repository root:

```bash
./gradlew --no-daemon --max-workers=1 :app:assembleRelease
```

The generated APK is:

`app/build/outputs/apk/release/app-release.apk`

## Verify APK Signing

Use `apksigner` from the Android SDK Build Tools installation.

For example, if your Android SDK is installed at `~/Android/Sdk` and Build Tools version `36.0.0` is installed:

```bash
"$HOME/Android/Sdk/build-tools/36.0.0/apksigner" verify \
    --verbose --print-certs \
    app/build/outputs/apk/release/app-release.apk
```

Adjust the SDK path and Build Tools version to match your environment.

Confirm that:
- Signature verification succeeds.
- The signer certificate matches the expected release certificate.
- The APK is signed with the project's established release key.

Never publish an APK that has not passed signature verification.

## Install and Test the Release APK

With an Android device connected:

```bash
adb devices
```

Install or update:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

An update must use the same signing certificate as the installed application.

If the installed application was signed with a different key, Android will reject the update. Uninstalling can delete local application data. Do not uninstall without considering data preservation.

Test the release build itself. A successful debug build does not establish that the release build works correctly.

## Release Optimization

The current release build intentionally does not enable the previous optimization configuration.

An earlier optimized release crashed during AndroidX Startup initialization with an `IllegalAccessError` involving Kotlin collection classes.

The optimization configuration was removed, and the rebuilt release APK was tested successfully on a physical device.

Do not re-enable release optimization without testing the resulting APK on supported devices.

## Publishing on GitHub

After final validation:

1. Confirm the version information.
2. Build and verify the signed release APK.
3. Calculate its SHA-256 checksum.
4. Create a Git tag for the release.
5. Create a GitHub Release using that tag.
6. Attach the signed APK.
7. Include release notes, installation requirements and known limitations.
8. Verify that the published download works.

Generate the APK checksum:

```bash
sha256sum app/build/outputs/apk/release/app-release.apk
```

Do not upload debug APKs or private signing credentials.

## Release Checklist

- [ ] Version code and version name updated.
- [ ] Tests and compile checks pass.
- [ ] Release APK builds successfully.
- [ ] APK signature verifies.
- [ ] Release certificate matches the expected key.
- [ ] Release APK tested on a physical device.
- [ ] Focus sessions and restrictions tested.
- [ ] Documentation reviewed.
- [ ] SHA-256 checksum generated.
- [ ] Git tag created.
- [ ] GitHub Release published.
- [ ] Download link verified.
