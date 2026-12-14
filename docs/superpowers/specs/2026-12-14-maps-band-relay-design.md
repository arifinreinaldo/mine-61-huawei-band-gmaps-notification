# Design: Google Maps to Huawei Band 7 notification relay

Date: 2026-12-14. Status: approved, with the two alerts below.

## Intent

The user follows a public transport trip (walk, bus, MRT) on a Huawei Band 7.
The band shows the current step. The user does not take out the phone.

## Goals

- The band shows each step of a bus and MRT trip.
- The band alerts when the step changes.
- The band alerts when the user must get off soon.
- The band alerts when an MRT line has a disruption.

## Non-goals

- No app on the band and no custom band layout.
- No full route list. The app shows the current step only.
- No driving turn arrows in version 1.

## Constraints

- The Band 7 has no supported way to install third-party apps.
- Huawei Health forwards the notifications to the band.
- Google Maps sets `ONGOING_EVENT` and `LOCAL_ONLY` on its navigation notification.

## Approaches

| Approach | Trade-off | Result |
|---|---|---|
| Custom band app | Full layout control. The Band 7 does not support it. | Rejected |
| Gadgetbridge navigation | No code. It replaces Huawei Health. Band 7 support is unknown. | Not chosen |
| Android relay app (Kotlin) | Controls the text, not the layout. | Chosen |

## Parts

- **Listener:** a `NotificationListenerService` reads Google Maps navigation notifications only (`category=navigation`).
- **Repost:** the app posts a short notification, not ongoing, that Huawei Health can forward.
- **Change detection:** the app alerts only for a new step. It ignores distance and countdown updates.
- **Screen:** notification access, an on/off switch, and a "send test" button.
- **Get-off alert:** a title such as `Get off soon at %s`, `Get off at %s` or `Next stop (%s)` always alerts. The strings come from the Google Maps app; no live ride step confirms them yet.
- **MRT alert:** while Maps navigates a transit trip, the app reads LTA DataMall `TrainServiceAlerts`. It alerts once for each new disruption, for any line. It needs a free account key, which stays out of the source code.
- **Log:** the app saves the raw Maps fields and the text of the custom notification view on the phone.

## Observed data

Walk step of a transit trip, captured on an SM-A145F:

| Field | Value |
|---|---|
| `android.title` | `Walk to Example Stop` |
| `android.ongoingActivityNoti.primaryInfo` | `Walk 4 min (350 m)` |
| `android.text` | `Departures in 4 min, 5 min` |
| `android.ongoingActivityNoti.secondaryInfo` | `Example Stop · Departs 12:57 PM` |

The `ongoingActivityNoti` fields are specific to Samsung. `android.title` and `android.text` are the fallback.

## Not verified

- The fields of a bus step and an MRT step, and the presence of the bus number.
- Huawei Health forwards the relay notification, and the band alerts for each new step.

## Order of work

1. Build "send test". Verify that the band receives it and alerts again for a new one.
2. Build the listener and the log. Record one real bus and MRT trip.
3. Set the step format and the change detection from the log.
4. Add the MRT alert.

## Left to the builder

The exact text format, the minimum Android version, and the log file format.
