# Development Setup and Installation

This guide explains how to clone, build, test and install Pratyāhāra from source.

## Requirements

- Android Studio with Android SDK support.
- Android SDK Platform 37.
- A JDK compatible with the Android Gradle Plugin configured in this project. Android Studio's bundled JDK is recommended.
- Git.
- An Android device or emulator running Android 10 (API 29) or later.

## Project Configuration

The current application configuration is:

| Setting | Value |
|---|---|
| Application ID | `org.pratyahara.app` |
| Namespace | `org.pratyahara.app` |
| Minimum SDK | 29 |
| Target SDK | 37 |
| Compile SDK | 37 |
| Version code | 1 |
| Version name | 1.0 |
| Java source compatibility | 11 |

Java source compatibility does not mean Gradle must run on JDK 11. Use the JDK version required by the configured Android Gradle Plugin.

## Clone the Repository

```bash
git clone https://github.com/vineel-kolli/pratyahara.git
cd pratyahara
```

## Open in Android Studio

1. Start Android Studio.
2. Select **Open**.
3. Choose the cloned `pratyahara` directory.
4. Allow Gradle sync to complete.
5. Install Android SDK Platform 37 if Android Studio requests it.

## Build a Debug APK

Run the following command from the repository root:

```bash
./gradlew --no-daemon --max-workers=1 :app:assembleDebug
```

The generated APK is:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Run Unit Tests and Compile Checks

```bash
./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest :app:compileDebugKotlin
```

This runs unit tests and compiles the app's Kotlin source. It does not package an APK.

Run the debug build command separately when you need an installable APK.

## Install on an Android Device

First, enable USB debugging on your Android device, connect it to your computer and check that ADB detects it:

```bash
adb devices
```

Install the debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If multiple devices are connected, specify the intended device:

```bash
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Replace `DEVICE_SERIAL` with the serial shown by `adb devices`.

## First-Time Setup

After installing the application:

1. Open Pratyāhāra.
2. Open Android Settings.
3. Navigate to Accessibility.
4. Find Pratyāhāra under installed accessibility services.
5. Enable its Accessibility Service and confirm the system prompt.
6. Return to Pratyāhāra.
7. Open Blockers and configure the applications and content restrictions you want.
8. Return to Home and start a focus session, or configure an enabled focus schedule.

The exact Accessibility settings path varies by device manufacturer and Android version.

Accessibility permission is necessary for foreground app monitoring and restriction enforcement.

## Release Builds

Debug APKs are intended for development and testing. Do not distribute a debug APK as a production release.

For a signed release APK, follow the [Release and Signing Guide](RELEASING.md).

The release process includes signing configuration, APK verification and physical-device testing.

## Troubleshooting

### Gradle build fails

- Check that Android Studio has completed Gradle sync.
- Confirm that Android SDK Platform 37 is installed.
- Check that Gradle is using a compatible JDK.
- Review the build output for the specific error.

### ADB does not detect the device

- Confirm USB debugging is enabled.
- Check the USB connection and device authorization prompt.
- Run `adb devices` again.

### App restrictions do not work

- Confirm Pratyāhāra's Accessibility Service is enabled.
- Check the application's blocker settings.
- Remember that Android manufacturers and updates to supported applications can affect accessibility-based detection.

