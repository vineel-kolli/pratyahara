# Accessibility Service and Restriction Behaviour

Pratyāhāra uses an Android Accessibility Service to detect foreground applications and enforce configured restrictions.

Implementation:

`app/src/main/java/org/pratyahara/app/platform/accessibility/AppMonitoringService.kt`

## Why Accessibility is Required

Android does not provide ordinary applications with unrestricted access to other applications' foreground UI.

Pratyāhāra uses Android's Accessibility Service API to observe relevant window and content events and identify selected applications or restricted content interfaces.

The service must be explicitly enabled by the user in Android Settings.

## Service Configuration

The service is declared in `AndroidManifest.xml` and configured through:

`app/src/main/res/xml/accessibility_service_config.xml`

Configured accessibility event types:

- `typeWindowStateChanged`
- `typeWindowsChanged`
- `typeWindowContentChanged`
- `typeViewScrolled`

The service can retrieve window content and reports view IDs.

## Full-App Blocking

When a monitored foreground package is included in the active full-app restriction set, the service launches the internal `BlockedAppActivity`.

The blocking screen belongs to Pratyāhāra. It is not an overlay drawn over the blocked application's UI.

## Instagram Reels and YouTube Shorts

The current implementation detects restricted content using accessibility node information.

### Instagram Reels

The detector looks for these Instagram view IDs:

- `com.instagram.android:id/clips_viewer_view_pager`
- `com.instagram.android:id/clips_media_component`
- `com.instagram.android:id/clips_video_container`

The viewer pager and at least one associated media/container node must be present.

### YouTube Shorts

The detector looks for:

- `com.google.android.youtube:id/reel_player_page_container`

### Detection Safeguards

The service currently:

- Limits accessibility node traversal to 250 nodes.
- Limits traversal depth to 15.
- Checks visible node bounds.
- Throttles feature checks to avoid repeatedly evaluating the same package too frequently.
- Ignores events originating from Pratyāhāra itself.

These safeguards reduce unnecessary processing. They do not guarantee detection of every screen or content variation.

## Leaving Restricted Content

When restricted content is detected, the service attempts to navigate to the relevant application's Home destination.

- Instagram: attempts to click the Home tab.
- YouTube: attempts to select the Home destination.
- Fallback: invokes Android's Back action if the Home control cannot be found.

The service also displays a short, non-touchable focus notice.

This is accessibility-based navigation. It is not a direct media-control API and should not be described as a guaranteed way to pause or stop audio or video playback.

## Restriction Sources

The service evaluates restrictions from two sources:

**Manual focus sessions**
- Selected applications are blocked while a focus session is active.
- Enabled Reels and Shorts restrictions apply during the session.

**Recurring schedules**
- Enabled schedules contribute their configured application and content restrictions during their active time windows.
- Overlapping schedules combine their restrictions.

The effective restriction set is calculated from the active session and schedule state.

## Reliability and Limitations

Accessibility interfaces are controlled by the applications being monitored.

Instagram and YouTube can change their view IDs, layout hierarchy, accessibility labels or navigation behaviour at any time.

Consequently:

- An application update may require detector changes.
- Some screens or content variants may not be detected.
- Device manufacturers may affect background service behaviour.
- Android version differences may affect event delivery and navigation.

Test changes against real devices and current versions of the target applications.

## Privacy

Accessibility access is powerful and should be treated carefully.

The current Pratyāhāra implementation uses accessibility information locally to evaluate restrictions.

The app manifest does not declare the Android `INTERNET` permission. No network client library references were found in the app source and Gradle files during the current documentation review.

The app does not require a remote backend for its current focus and blocking functionality.

Do not add remote transmission of accessibility or focus information without an explicit product and privacy review. Keep monitoring limited to what restriction enforcement requires.

## Testing Checklist

Before changing or releasing accessibility functionality, verify:

- [ ] The Accessibility Service can be enabled and remains active.
- [ ] Selected applications are blocked during an active focus session.
- [ ] Restrictions stop applying when the session expires.
- [ ] Scheduled restrictions activate during their configured time windows.
- [ ] Overlapping schedules combine restrictions correctly.
- [ ] Instagram Reels detection works on the tested Instagram version.
- [ ] YouTube Shorts detection works on the tested YouTube version.
- [ ] Restricted content navigation behaves as expected.
- [ ] The focus notice does not prevent interaction with the destination application.
- [ ] Monitoring does not repeatedly trigger unnecessary navigation.

