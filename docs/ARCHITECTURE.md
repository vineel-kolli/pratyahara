# Architecture

This document describes the current implementation of Pratyāhāra.

## Technology

- Kotlin
- Android SDK (min SDK 29, target SDK 37)
- Jetpack Compose and Material 3
- Room for local persistence
- Kotlin Coroutines and Flow
- Android Accessibility Service for app and content restriction
- KSP for Room compiler integration

## Application structure

The application source is under:

`app/src/main/java/org/pratyahara/app/`

| Package or file | Responsibility |
|---|---|
| `MainActivity.kt` | Application entry point and Home UI |
| `AppBlockerScreen.kt` | Blocker configuration and installed-app selection |
| `ScheduleScreens.kt` | Focus schedule UI |
| `BlockedAppActivity.kt` | Screen displayed when a blocked application is opened |
| `data/local/` | Room database, entities and DAOs |
| `data/repository/` | Focus session and schedule data operations |
| `domain/model/` | Application domain models |
| `platform/accessibility/` | Accessibility-based monitoring and restriction enforcement |
| `platform/apps/` | Installed application discovery |
| `ui/theme/` | Compose theme, colors and typography |

## Main components

### MainActivity

`MainActivity` initializes the Room database and creates the focus session and schedule repositories. It hosts the main Compose interface.

### Local database

The Room database is named `pratyahara.db`.

Current database entities:

- `BlockedAppEntity` — packages selected for app blocking.
- `FocusSessionEntity` — focus session start, end and status.
- `BlockerSettingsEntity` — Instagram Reels and YouTube Shorts settings.
- `FocusScheduleEntity` — recurring schedule configuration.
- `ScheduleBlockedAppEntity` — applications associated with individual schedules.

The database currently uses schema version 4. Migrations are defined for versions 1 → 2, 2 → 3 and 3 → 4.

### Repositories

`FocusSessionRepository` manages timed focus sessions, including session creation and expiration.

`FocusScheduleRepository` manages schedule creation, updates, enabled state, deletion and associated blocked applications. Schedule and application changes are performed transactionally.

`ScheduleRestrictionEvaluator` determines which enabled schedules are active at a given time. It combines restrictions from overlapping schedules and supports schedules that cross midnight.

### Accessibility monitoring

`AppMonitoringService` is the enforcement component.

It observes local blocker settings, focus session state and schedules. It combines applicable restrictions and responds to Android accessibility events.

Full-app restrictions launch the internal `BlockedAppActivity`.

Instagram Reels and YouTube Shorts restrictions use accessibility node information to identify the relevant content interfaces and navigate away from detected restricted content.

See [Accessibility](ACCESSIBILITY.md) for implementation details and limitations.

## Restriction evaluation

Restrictions can come from two sources:

1. **Manual focus session:** selected applications and enabled content restrictions apply while the session is active.
2. **Enabled schedules:** restrictions apply during each schedule's configured time window.

When multiple schedules overlap, their application restrictions are combined. Reels and Shorts restrictions are enabled if any active schedule requests them.

The monitoring service periodically refreshes schedule evaluation and also reacts to relevant accessibility events.

## Important implementation boundaries

- The Room database is the source of locally persisted settings and schedules.
- The accessibility service enforces restrictions; it does not own the UI configuration.
- Content detection depends on the accessibility interfaces exposed by other applications.
- The app does not use a remote backend for its current focus and blocking functionality.
- Do not treat accessibility-based detection as guaranteed across every version of Instagram, YouTube or Android.

## Changing the architecture

When modifying restriction logic, check both manual-session and scheduled restrictions. A change that handles one source but ignores the other can produce inconsistent blocking behaviour.

Preserve Room migrations when changing entities. Do not change the database schema without adding and testing the corresponding migration.
