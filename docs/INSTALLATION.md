# Development Setup and Installation

This guide covers building and installing Pratyāhāra from source.

## Requirements

- Android Studio with Android SDK support.
- Android SDK Platform 37 for the current compile configuration.
- A JDK compatible with the Android Gradle Plugin version configured by this project. Android Studio's bundled JDK is recommended.
- Git.
- An Android device or emulator running Android 10 (API 29) or later.

The app's current Gradle configuration is:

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

Java source compatibility does not mean that the Gradle build itself must run on JDK 11. Use the JDK version required by the configured Android Gradle Plugin.

## Clone the repository

```bash
git clone https://github.com/vineel-kolli/pratyahara.git
cd pratyaharaOpen in Android Studio
```
1. Open the cloned project directory.
2. Allow Gradle sync to complete.
3. Install Android SDK Platform 37 if Android Studio requests it.
4. Connect an Android device or start an emulator.
Build a debug APK
From the repository root:
```bash
./gradlew --no-daemon --max-workers=1 :app:assembleDebug
```

The generated APK is:
app/build/outputs/apk/debug/app-debug.apk


Run unit tests and compile checks
```bash
./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest :app:compileDebugKotlin
```

This command runs unit tests and compiles the app's Kotlin source. It does not replace the APK packaging step.
Install on a connected device
Check that ADB detects the device:
```bash
adb devices
```

Install or update the debug build:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If more than one Android device is connected, select the intended device:
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk


Replace DEVICE_SERIAL with the serial shown by adb devices.
First-time setup
1. Install and open Pratyāhāra.
2. Open Android Settings.
3. Navigate to Accessibility and locate Pratyāhāra under installed services.
4. Enable its Accessibility Service and confirm the system prompt.
5. Return to Pratyāhāra.
6. Open Blockers and configure the applications and content restrictions you want.
7. Return Home and start a focus session, or configure an enabled schedule.
The exact Accessibility settings path varies by device manufacturer and Android version.
Release builds
The current development instructions build a debug APK. Do not distribute a debug APK as a production release.

Before publishing a release, configure and verify release signing, test the release build on supported devices, and publish the APK through the project's GitHub Releases page.


