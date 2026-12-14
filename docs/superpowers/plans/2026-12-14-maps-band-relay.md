# Maps to Band Relay Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app that reposts each new Google Maps transit step as a notification for Huawei Health to forward to a Band 7.

**Architecture:** A `NotificationListenerService` reads the Maps navigation notification. Pure Kotlin functions decide if it is a new step. The app then posts a normal notification with a new ID.

**Tech Stack:** Kotlin 2.2.20, Android Gradle Plugin 8.13.1, Gradle 8.14.3, JDK 17, JUnit 4.13.2. Platform APIs only, no AndroidX.

**Spec:** `docs/superpowers/specs/2026-12-14-maps-band-relay-design.md`

## Global Constraints

- Package and application ID: `app.bandrelay`. `minSdk 26`, `targetSdk 35`, `compileSdk 36`.
- Read only notifications with package `com.google.android.apps.maps` and `category=navigation`.
- The relay notification is not ongoing and not local-only.
- The LTA key is `lta.key` in `local.properties`. It never appears in source code.
- No runtime dependencies. `testImplementation` only: JUnit 4.13.2 and `org.json:json:20240303`.
- The folder is not a git repository. Do not run `git init` and do not commit unless the user asks.

## Precondition for device checks

The connected phone (SM-A145F, Android 15) has no Huawei Health app. Band checks need the phone that is paired with the Band 7, or Huawei Health on this phone with the band paired.

## Review Focus

- Maps posts the same step with a new distance or countdown: no new buzz (Task 2).
- The trip ends and a new trip starts with the same first step: it buzzes again (Task 2).
- Maps swaps its notification ID during a trip: the relay stays and does not buzz again (Task 3).
- A Maps notification has no title: the app posts nothing (Task 2).
- LTA returns an error page or an unknown shape: no crash and no alert (Task 4).
- The user denies the notification permission: "Send test" says so on the screen (Task 1).

## Files

| File | Job |
|---|---|
| `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `.gitignore` | Build |
| `app/src/main/AndroidManifest.xml` | Permissions, activity, listener service |
| `app/src/main/java/app/bandrelay/Relay.kt` | Posts and cancels the relay notification |
| `app/src/main/java/app/bandrelay/MainActivity.kt` | The one screen |
| `app/src/main/java/app/bandrelay/Step.kt` | Pure step logic |
| `app/src/main/java/app/bandrelay/MapsListener.kt` | Listener and trip log |
| `app/src/main/java/app/bandrelay/Lta.kt` | MRT disruption read and parse |
| `app/src/test/java/app/bandrelay/{StepTest,LtaTest}.kt` | Unit tests |

---

### Task 1: Project and "Send test"

**Files:** all build files, the manifest, `Relay.kt`, `MainActivity.kt`.

**Interfaces — Produces:**
- `object Relay { fun post(context: Context, title: String, body: String): Boolean; fun cancel(context: Context) }`. `post` returns `false` if notifications are not allowed. It cancels the previous relay notification and posts with a new ID. Channel `steps`, importance high.
- Preference file `relay`, boolean `enabled`, default `true`.

- [ ] **Step 1: Create the build files and the wrapper.** `local.properties` holds `sdk.dir`. `.gitignore` lists `local.properties`, `build/`, `.gradle/`. Make the wrapper with the cached Gradle: `~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle wrapper --gradle-version 8.14.3`.
- [ ] **Step 2: Write `Relay.kt` and `MainActivity.kt`.** The screen is built in code. It has: a button that opens `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`, a `Switch` for `enabled`, a "Send test" button, and a status `TextView`. It requests `POST_NOTIFICATIONS` on API 33+. "Send test" posts `Test N` / `Bus 145 → Get off 🚏 中文` and shows `Sent` or `Notifications are blocked for this app`.
- [ ] **Step 3: Build.** Run `./gradlew assembleDebug`. Expected: `BUILD SUCCESSFUL` and a new `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] **Step 4: Band check (user).** Install with `adb install -r`. Enable the app in Huawei Health. Tap "Send test" two times, 10 seconds apart. Expected: the band vibrates two times and shows the text. Record if the emoji and the Chinese text show.

**Stop here if Step 4 fails.** The later tasks depend on it.

### Task 2: Step logic

**Files:** `Step.kt`, `StepTest.kt`.

**Interfaces — Produces:**
- `data class MapsFields(val title: String?, val primary: String?, val text: String?, val viewTexts: List<String>)`
- `data class Step(val key: String, val title: String, val body: String, val getOff: Boolean)`
- `fun stepOf(fields: MapsFields): Step?`
- `class StepGate { fun accept(step: Step): Boolean; fun reset() }`

Rules:
- `title` blank or null: return `null`.
- `body` is `primary`, else `text`, else empty.
- The key is the title without distances, durations, clock times and stop counts. If nothing remains, the key comes from `text` in the same way.
- `getOff` is true if `title`, `primary`, `text` or a view text starts with `Get off soon at`, `Get off at` or `Next stop`. The key then comes from that line, with the prefix `OFF:`, and `title` becomes that line.
- `accept` returns true only if the key differs from the last accepted key.

- [ ] **Step 1: Write the failing tests.**

```kotlin
private fun walk(primary: String) =
    stepOf(MapsFields("Walk to Example Stop", primary, "Departures in 4 min, 5 min", emptyList()))!!

@Test fun countdownUpdateIsNotANewStep() {
    val gate = StepGate()
    assertTrue(gate.accept(walk("Walk 4 min (350 m)")))
    assertFalse(gate.accept(walk("Walk 1 min (80 m)")))
}
@Test fun resetLetsTheSameStepBuzzAgain() {
    val gate = StepGate()
    gate.accept(walk("Walk 4 min (350 m)")); gate.reset()
    assertTrue(gate.accept(walk("Walk 4 min (350 m)")))
}
@Test fun blankTitleGivesNothing() =
    assertNull(stepOf(MapsFields(" ", "4 min", "x", emptyList())))
@Test fun getOffInTheCustomViewWins() {
    val s = stepOf(MapsFields("Ride to Outram Park", null, "3 stops", listOf("Get off soon at Outram Park")))!!
    assertTrue(s.getOff)
    assertEquals("Get off soon at Outram Park", s.title)
}
@Test fun busNumberStaysInTheKey() {
    fun ride(n: String) = stepOf(MapsFields("Take bus $n", null, null, emptyList()))!!.key
    assertNotEquals(ride("145"), ride("146"))
}
@Test fun distanceOnlyTitleUsesTheText() {
    fun drive(d: String, road: String) = stepOf(MapsFields(d, null, road, emptyList()))!!.key
    assertEquals(drive("450 m", "toward A"), drive("200 m", "toward A"))
    assertNotEquals(drive("450 m", "toward A"), drive("450 m", "toward B"))
}
```

- [ ] **Step 2:** Run `./gradlew testDebugUnitTest`. Expected: FAIL, `stepOf` is not defined.
- [ ] **Step 3:** Write `Step.kt`.
- [ ] **Step 4:** Run `./gradlew testDebugUnitTest`. Expected: `BUILD SUCCESSFUL`, 6 tests pass.

### Task 3: Listener and trip log

**Files:** `MapsListener.kt`, manifest service entry.

**Interfaces — Consumes:** `Relay`, `stepOf`, `StepGate`, preference `enabled`.
**Produces:** `class MapsListener : NotificationListenerService()`; a transit flag, true while the Maps notification has a `bigContentView`.

- [ ] **Step 1: Write the listener.**
  - `primary` is the extra `android.ongoingActivityNoti.primaryInfo`.
  - `viewTexts` comes from `bigContentView.apply(this, FrameLayout(this))`: collect the text of each visible `TextView`. Wrap it in `runCatching`, because the view belongs to Maps and can fail.
  - If `enabled` and the gate accepts the step, call `Relay.post`.
  - On removal: call `gate.reset()` and `Relay.cancel` only when `activeNotifications` holds no other Maps navigation notification. Maps uses different IDs.
- [ ] **Step 2: Log.** Append one JSON line to `getExternalFilesDir(null)/trip.jsonl` with the time, all string extras and `viewTexts`. Skip the line if it equals the previous line without the time. Log also when `enabled` is off.
- [ ] **Step 3:** Run `./gradlew testDebugUnitTest assembleDebug`. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 4: Device check.** Install, grant notification access, start a transit route in Maps. Expected: one relay notification. Run `adb pull /sdcard/Android/data/app.bandrelay/files/trip.jsonl`. Expected: at least one line with the step title.
- [ ] **Step 5: Real trip (user).** Ride one bus and one MRT with navigation on. Pull `trip.jsonl`. Add the real ride and get-off lines as tests in `StepTest.kt`, and correct the rules in `Step.kt` if a test fails.

### Task 4: MRT disruption alert

**Files:** `Lta.kt`, `LtaTest.kt`, `app/build.gradle.kts` (`buildFeatures { buildConfig = true }`, `buildConfigField` `LTA_KEY`, empty if absent), manifest (`INTERNET`), `MapsListener.kt`, `MainActivity.kt`.

**Interfaces — Produces:**
- `fun disruptedLines(json: String): Set<String>` — empty for status 1 or bad input.
- `fun fetchTrainAlerts(key: String): String?` — `GET https://datamall2.mytransport.sg/ltaodataservice/TrainServiceAlerts`, header `AccountKey`, 10 s timeouts, `null` on an error.

- [ ] **Step 0 (user):** Request a free key at <https://datamall.lta.gov.sg/content/datamall/en/request-for-api.html> and add `lta.key=...` to `local.properties`. Read the real response with `curl` and use it as the normal-status test string. The disruption string stays made up.
- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun disruptionGivesTheLine() = assertEquals(setOf("NEL"), disruptedLines(
    """{"value":{"Status":2,"AffectedSegments":[{"Line":"NEL","Stations":"NE1,NE3"}],"Message":[]}}"""))
@Test fun normalServiceGivesNothing() = assertEquals(emptySet<String>(),
    disruptedLines("""{"value":{"Status":1,"AffectedSegments":[],"Message":[]}}"""))
@Test fun errorPageGivesNothing() = assertEquals(emptySet<String>(), disruptedLines("<html>401</html>"))
```

- [ ] **Step 2:** Run `./gradlew testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Write `Lta.kt`.
- [ ] **Step 4:** While the transit flag is true and the key is set, the listener reads the alerts at once and then every 5 minutes, off the main thread. For each line not yet alerted, call `Relay.post(this, "MRT disruption: <line>", "Check the route in Maps")`. Forget a line when it leaves the result. Stop the timer on removal. The screen shows `MRT alerts: off (no LTA key)` if the key is empty.
- [ ] **Step 5:** Run `./gradlew testDebugUnitTest assembleDebug`. Expected: `BUILD SUCCESSFUL`, all tests pass.

A real disruption cannot be produced on demand. The end-to-end MRT alert stays unverified until one occurs.
