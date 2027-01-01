# Pratyāhāra (प्रत्याहार)

<p align="center">
  <img src="docs/assets/icon.png" alt="Pratyāhāra Logo" width="150">
</p>

<h3 align="center">Take back your attention.</h3>

<p align="center">
  A private, local-first digital wellbeing app that helps you step away from digital distractions and focus on what matters.
</p>

<p align="center">
  <strong>No cloud. No accounts. No data sharing. Just you and your focus.</strong>
</p>

---

## About

Pratyāhāra is an Android digital wellbeing application designed to help you regain control over your attention.

Inspired by the Sanskrit concept *Pratyāhāra* (प्रत्याहार), which describes withdrawing the senses from external objects, the app brings this idea into the digital world.

Create focus sessions, block distracting applications, restrict endless scrolling through Instagram Reels and YouTube Shorts, and establish recurring focus schedules.

The goal is simple: **spend less time distracted and more time on what matters.**

## Features

### Focus Sessions
- Start timed focus sessions.
- Choose your desired duration.
- Automatically enforce restrictions while a session is active.
- Restrictions expire automatically when the session ends.

### App Blocking
- Select installed applications to block.
- Restrict access to selected apps during active focus sessions.
- Choose which applications you want to stay away from.

### Instagram Reels & YouTube Shorts Blocking
- Restrict Instagram Reels without blocking the entire Instagram app.
- Restrict YouTube Shorts without blocking the entire YouTube app.
- Automatically exit detected Reels and Shorts content and display a focus notice.

### Focus Scheduling
- Create multiple recurring schedules.
- Select specific weekdays.
- Configure start and end times.
- Choose applications and features to restrict independently for each schedule.
- Enable, disable, edit and delete schedules.
- Support schedules that extend past midnight.

### Privacy by Design

Your attention is personal. Your data should be too.

Pratyāhāra is designed to work entirely on your device.

- **100% local operation** — focus sessions, schedules and blocker settings are stored locally.
- **No cloud dependency** — no cloud account or remote backend is required.
- **No data sharing** — your focus activity and app-monitoring information are not sent to external servers.
- **No account required** — no registration or login.
- **No advertisements** — no advertising or subscription model.
- **On-device monitoring** — accessibility monitoring and restriction enforcement happen locally.

Your focus data stays on your device.

## How to Use

### 1. Install Pratyāhāra

Download and install the latest APK from the Releases section.

### 2. Enable Accessibility Permission

Pratyāhāra uses Android's Accessibility Service to detect foreground applications and enforce your selected restrictions.

After opening the app:

1. Open Android Settings.
2. Navigate to Accessibility.
3. Find Pratyāhāra under installed services.
4. Enable the Accessibility Service.
5. Confirm the system prompt.

The exact settings path may differ depending on your Android device.

### 3. Configure Blockers

Open the **Blockers** section.

- Select applications you want to block.
- Enable Instagram Reels restrictions if needed.
- Enable YouTube Shorts restrictions if needed.

### 4. Start a Focus Session

1. Return to Home.
2. Choose your focus duration.
3. Tap **Start Focus**.
4. Your configured restrictions will be enforced during the session.

### 5. Create Focus Schedules

Open **Schedules** from Home.

Create a schedule, select weekdays, configure its timing and choose the restrictions you want automatically applied.

Once enabled, the schedule applies restrictions during its configured time window.

## Download

**Latest Release:** MVP release prepared. Public release pending.

When the first release is published, download the APK here:

**[Download Latest APK](https://github.com/vineel-kolli/pratyahara/releases/latest)**

[View All Releases](https://github.com/vineel-kolli/pratyahara/releases)

### Installation Requirements

- Android 10 (API 29) or later.
- Accessibility Service must be enabled for blocking functionality.

Pratyāhāra is currently distributed as an APK.

## Upcoming Features

The following are planned areas of development, not currently released features:

- **Focus Insights** — better visibility into focus sessions and consistency.
- **Expanded Blocking Support** — broader support for distracting applications and content.
- **Improved Customization** — additional control over focus behaviour and preferences.
- **Reliability Improvements** — continued improvements to restriction detection and enforcement.

The roadmap may evolve based on testing and user feedback.

## Important Notes

- Accessibility permission is required for app monitoring and restriction enforcement.
- Instagram Reels and YouTube Shorts detection depends on the accessibility interfaces exposed by those applications. Updates to Instagram or YouTube may affect detection.
- Blocking behaviour can vary across Android versions and device manufacturers.
- Pratyāhāra is a digital wellbeing tool, not a replacement for personal discipline or professional support.

## Project Status

**First MVP — Release candidate prepared; public release pending.**

Pratyāhāra is under active development. The first public release will follow final documentation review and GitHub release publication.

## License

This project is licensed under the Apache License 2.0. You may use, modify and distribute the software under its terms.

See [LICENSE](LICENSE) for the full license text.

[Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)

## Developer Documentation

Technical documentation for contributors and developers:

- [Architecture](docs/ARCHITECTURE.md) — application structure, components, database and restriction evaluation.
- [Development Setup](docs/INSTALLATION.md) — prerequisites, cloning, building, testing and installing.
- [Accessibility Service](docs/ACCESSIBILITY.md) — monitoring, app blocking, Reels and Shorts detection, limitations and privacy.
- [Release Guide](docs/RELEASING.md) — release signing, APK builds, verification and publishing.






---

<p align="center">
  <strong>Pratyāhāra</strong><br>
  Take back your attention.
</p>
