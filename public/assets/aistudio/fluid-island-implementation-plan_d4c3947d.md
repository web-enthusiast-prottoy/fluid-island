# Fluid Island — Product & Technical Implementation Plan

**Primary device:** Vivo X200 Pro (OriginOS)  
**Platform:** Native Android  
**Language:** Kotlin  
**Distribution:** Personal-use signed APK initially  
**Root:** Not required for core overlay functionality  
**Status:** Proposed specification; device feasibility not yet verified

> This document consolidates the complete product plan into a developer-ready Markdown specification. Interactive previews are represented by diagrams, layout specifications and acceptance criteria. All performance targets and defaults are proposals, not measured results. No APK has been built or tested yet.

## Contents

1. Product vision
2. Core UI and interaction states
3. Default visual specifications
4. Application architecture
5. Complete settings and customization
6. Notification engine
7. State management
8. Animation and rendering
9. Overlay and Vivo compatibility
10. System information providers
11. Live activities
12. Permissions and onboarding
13. Privacy and security
14. Reliability and performance
15. Settings persistence
16. Development roadmap
17. Testing and acceptance criteria
18. Feasibility assessment and references
19. First implementation milestone

---

## 1. Product vision

Create a customizable, system-wide Dynamic Island for Vivo X200 Pro that feels like a native operating-system feature rather than a conventional notification popup application. Support notifications from most eligible installed apps, live system indicators, interactive activities and detailed personalization.

### Core requirements

- Solid black island in idle, compact and expanded states. No glass, blur, bevel, border, shadow or separate notification card by default.
- One continuously morphing black surface around the physical front camera. Never draw a fake camera lens in the installed overlay.
- Idle: cellular signal, Wi-Fi and mobile network indicators on the left; battery percentage, battery icon and charging lightning indicator on the right.
- Incoming notification: automatically transition to compact mode only. Show app icon and sender on the left, short message on the right. No app name in compact mode.
- Tap compact notification to expand the same island, not to immediately launch the app.
- Swipe upward in either notification state to return to idle with current indicators restored.
- Smooth, iPhone-inspired liquid shape animations, while keeping the physical camera anchor stationary.
- Extensive customization through an intuitive settings app with live previews.
- Low idle resource consumption, reliable background behavior, local processing, no ads, subscriptions, analytics or unnecessary network requests.

### Non-goals and constraints

- Do not modify Vivo's native Origin Island or assume access to private OEM APIs.
- Do not root or unlock the bootloader for the initial implementation.
- Do not promise native status bar replacement, guaranteed protected-screen overlays or exact third-party live activity parity.
- Do not bypass Android privacy, notification redaction or overlay security restrictions.

## 2. Core UI and interaction states

### 2.1 Layout wireframes

The circle represents the physical camera, not a drawn element. Text is illustrative.

```text
IDLE
╭───────────────────────────────────────╮
│ ▂▃▅▆  Wi-Fi  5G       ●       86% ▰⚡ │
╰───────────────────────────────────────╯

COMPACT NOTIFICATION (automatic)
╭──────────────────────────────────────────────────────╮
│ [App icon] Tanvir       ●            Free tomorrow? │
╰──────────────────────────────────────────────────────╯

EXPANDED NOTIFICATION (only after tap)
╭──────────────────────────────────────────────────────╮
│                         ●                            │
│ WhatsApp                                        now  │
│ [App icon]  Tanvir Ahmed                             │
│             Bro, are you free tomorrow?              │
│             [Reply] [Open app]                       │
╰──────────────────────────────────────────────────────╯
```

- **Idle:** Persistent pill on supported unlocked screens. Indicators update in real time. Charging symbol appears when charging; battery indicator remains when unplugged.
- **Compact:** Horizontally stretch the pill, with approximately the same height. Fade idle indicators out and notification content in. Keep sender and preview on separate sides of the camera. Truncate actual content rather than generating or inventing a shortened message.
- **Expanded:** Grow the same surface vertically downward. Display app name, timestamp, sender, full available message, and only actions exposed by the originating notification. Allow scrolling for long content. Tap alone must not automatically open the originating app.
- **Dismiss:** Follow upward finger movement, then contract to idle; restore the current indicators. Do not dismiss the original Android notification by default.
- **Other states:** Live activities, multiple activities, hidden/paused, permission unavailable, and temporary compatibility states.

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Compact: Eligible notification
    Compact --> Expanded: Tap
    Compact --> Idle: Swipe up / timeout
    Expanded --> Idle: Swipe up
    Expanded --> Compact: Optional collapse action
    Idle --> LiveActivity: Activity starts
    LiveActivity --> Compact: Notification interrupts
    Compact --> LiveActivity: Dismiss if configured
    LiveActivity --> Idle: Activity ends
    Idle --> Hidden: Lock / pause / unsupported screen
    Compact --> Hidden: Lock / pause
    Expanded --> Hidden: Lock / pause
    LiveActivity --> Hidden: Lock / pause
    Hidden --> Idle: Resume / unlock
```

## 3. Default visual specifications

All sizes are proposed density-independent pixels (dp) or scalable pixels (sp), not physical screen pixels. Respect the safe area and system font scaling.

| Property | Default |
|---|---|
| Background | `#000000` |
| Opacity | 100% |
| Border / shadow | Disabled |
| Idle width | 210 dp |
| Idle height | 34 dp |
| Compact width | 88% of usable screen width |
| Compact height | 34 dp |
| Expanded width | 94% of usable screen width |
| Expanded height | Content-dependent, bounded by safe screen area |
| Idle / compact radius | Half of height (pill) |
| Expanded radius | 28 dp |
| Compact sender | 12 sp, semibold |
| Compact message | 11–12 sp |
| Expanded sender | 14 sp, semibold |
| Expanded message | 13 sp |
| Compact icon | 22 dp |
| Expanded icon | 38 dp |
| Typeface | System sans-serif |
| Horizontal anchor | Physical camera center |
| Vertical placement | Automatically calibrated, manually adjustable |
| Refresh rate | Up to 120 Hz where supported |

The renderer must reserve the camera cutout rectangle plus clearance in every layout. The background may cover surrounding display pixels but the physical camera is not movable. Avoid scaling or clipping it as part of a content animation. Clip text and icons to their assigned zones, and adjust width or hide low-priority indicators before allowing overlap.

## 4. Application architecture

### 4.1 Technology stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| IDE | Android Studio |
| Settings interface | Jetpack Compose / Material 3 |
| Overlay renderer | Lightweight custom Android View / Canvas |
| Animations | AndroidX DynamicAnimation, SpringAnimation / SpringForce |
| Window management | WindowManager |
| Notification access | NotificationListenerService |
| State | StateFlow, serialized events |
| Async processing | Kotlin Coroutines |
| Dependency injection | Hilt (optional early on) |
| Preferences | Jetpack DataStore |
| Optional history | Room, opt-in only |
| Build | Gradle Kotlin DSL |
| Proposed minSdk | API 31 / Android 12 |
| Proposed initial targetSdk | API 36 / Android 16; recheck applicable requirements when building |
| Backend | None |
| INTERNET permission | Not required; omit |

Choose current stable, mutually compatible dependency versions at implementation time. Start with one Gradle app module and logical packages; modularize later when justified.

### 4.2 Architecture diagram

```mermaid
flowchart TD
    N[Notification listener] --> P[Parse, redact, filter, deduplicate]
    S[Battery and network providers] --> E[Island state engine]
    A[Live activity providers] --> E
    C[DataStore preferences] --> E
    P --> E
    E --> G[Animation and gesture engine]
    G --> R[Island renderer / content layout]
    R --> W[Overlay window controller]
    W --> D[Physical display]
    W --> G
    U[Compose settings and preview] --> C
    E --> U
```

All providers publish events. The state engine owns policy and state transitions; the renderer owns visuals; the window controller owns platform window behavior. No provider may independently resize or recreate the island.

### 4.3 Proposed package structure

```text
fluid-island/
├── app/src/main/java/com/fluidisland/
│   ├── MainActivity.kt
│   ├── FluidIslandApplication.kt
│   ├── navigation/
│   ├── core/
│   │   ├── model/
│   │   ├── preferences/
│   │   ├── permissions/
│   │   ├── common/
│   │   └── diagnostics/
│   ├── island/
│   │   ├── IslandStateEngine.kt
│   │   ├── IslandEvent.kt
│   │   ├── IslandState.kt
│   │   ├── IslandRenderer.kt
│   │   ├── IslandGeometry.kt
│   │   ├── IslandAnimationEngine.kt
│   │   ├── IslandGestureHandler.kt
│   │   ├── IslandContentLayout.kt
│   │   └── OverlayWindowController.kt
│   ├── services/
│   │   ├── IslandOverlayService.kt
│   │   ├── IslandNotificationService.kt
│   │   ├── IslandAccessibilityService.kt  # optional backend
│   │   └── BootReceiver.kt
│   ├── providers/
│   │   ├── BatteryProvider.kt
│   │   ├── NetworkProvider.kt
│   │   ├── MediaProvider.kt
│   │   ├── CallProvider.kt
│   │   ├── BluetoothProvider.kt
│   │   ├── TimerProvider.kt
│   │   └── FlashlightProvider.kt
│   ├── notifications/
│   │   ├── NotificationParser.kt
│   │   ├── NotificationQueue.kt
│   │   ├── NotificationFilter.kt
│   │   ├── NotificationDeduplicator.kt
│   │   └── NotificationActionHandler.kt
│   └── features/
│       ├── onboarding/
│       ├── dashboard/
│       ├── appearance/
│       ├── positioning/
│       ├── animations/
│       ├── gestures/
│       ├── appsettings/
│       ├── systemindicators/
│       ├── liveactivities/
│       ├── profiles/
│       └── privacy/
├── app/src/test/                 # unit tests
├── app/src/androidTest/          # integration and UI tests
└── benchmark/                   # optional Macrobenchmark module
```

## 5. Complete settings and customization

Use live previews on every applicable settings screen. Apply changes instantly, save validated preferences, expose sensible defaults and independent resets, and group advanced controls to avoid overwhelming users.

### 5.1 Home dashboard

- Master enable/disable, quick pause, service uptime and permission health.
- Live preview with idle, compact, expanded, and activity simulation buttons.
- Appearance; position and calibration; app notifications; live activities; animations; gestures; system indicators; profiles and automation; privacy and permissions; troubleshooting.
- Test notification, restart supported service, open device settings, export redacted diagnostics and restore defaults.

### 5.2 Appearance

| Setting | Customization |
|---|---|
| Idle / compact / expanded width | Independent; automatic, content-based or fixed |
| Heights | Independent, bounded by screen and camera clearance |
| Radius | Pill or custom per state |
| Background | Solid black by default; optional custom color |
| Opacity | 10–100%, default 100% |
| Border | Off by default; optional color and thickness |
| Shadow | Off by default; optional |
| Glass preset | Optional experimental setting, not part of core design |
| App icon size | Independent by state |
| Icon style | Original, monochrome, circular, rounded |
| Sender font | Size, regular/medium/semibold/bold |
| Message font | Size, weight and color |
| Text colors | Independent for sender, message and metadata |
| Spacing | Internal padding, icon gap, camera clearance |
| Alignment | Left, center or right, within safe content zones |
| Text overflow | Ellipsis, clipping, optional marquee (off by default) |
| Expanded length | Content limit or scrollable full available text |
| App accent colors | Optional, disabled by default |
| Adaptive width | Resize according to actual available content |
| Light/dark appearance | Separate optional profiles |

Suggested initial preview slider ranges: idle width 165–245 dp, height 28–52 dp, radius 4–26 dp (clamped by height), font 9–14 sp, opacity 10–100%. Actual ranges should depend on device dimensions and accessibility constraints.

### 5.3 Position and device calibration

- Automatically detect DisplayCutout bounds using WindowInsets, when exposed to the chosen window backend.
- Manual horizontal and vertical offsets, with drag and pixel-level arrow controls.
- Reserve camera clearance; adjustable left/right content widths and safe margins.
- Expanded direction: downward around the fixed anchor; never obscure unsafe areas.
- Portrait / landscape profiles: hide in landscape by default; optional repositioning or custom layout.
- Fullscreen behavior: hide by default where detection is available; optional allowlist.
- Recalculate on density, resolution, orientation, inset and display mode changes.
- If cutout bounds are unavailable, use guided manual calibration; persist per-device/per-orientation values.

### 5.4 Idle system indicators

Each item must be independently enabled, assigned to a side, and reorderable. Default left order: cellular signal, Wi-Fi, 4G/5G. Default right order: battery percentage, battery icon, charging status. Allow other orders, including Wi-Fi, data, cellular signal.

| Left-side options | Right-side options |
|---|---|
| Cellular signal strength | Battery percentage |
| Wi-Fi connection / strength | Battery icon |
| Mobile network type (4G/5G/etc.) | Charging lightning symbol |
| Secondary SIM signal | Battery temperature |
| Bluetooth connection | Battery saver |
| VPN | Optional remaining charge time |
| Airplane mode | Optional charging power estimate if reliably supported |
| Approximate network speed | Optional low-battery indicator |

Additional controls: icon style and size, spacing, colors, thresholds, display only when active, Wi-Fi/data coexistence policy, charging animation, optional refresh frequency for network speed, automatic hiding of lower-priority icons when space runs out, optional idle indicators alongside compact notifications (off by default).

Only show data the OS actually provides. Distinguish network type, mobile-data connectivity and Wi-Fi connectivity; do not display fake 5G or signal strength. If information is unavailable, hide the indicator or show an explicit unavailable state.

### 5.5 Notification settings

| Setting | Options / default |
|---|---|
| Sources | All eligible apps or selected apps |
| Arrival | Compact only by default |
| Compact duration | 2–60 seconds or persistent; proposed 8 seconds |
| Expanded duration | Adjustable or until dismissed |
| Sender | Full name, first name or hidden |
| Message | Actual short preview, hidden, configurable character limit |
| App icon | Visible by default |
| App name in compact | Hidden by default |
| Group messages | Latest, grouped count or queue |
| Repeated updates | Merge or replace |
| Multiple pending items | Queue, replace, or cycle |
| Silent notifications | Ignore by default; optional display |
| Ongoing notifications | Ignore or interpret as supported activities |
| Priority | Respect Android ranking; optional user rules |
| Auto-expand | Off by default; optional per-app override |
| Haptics | Optional |
| Sound | Original app sound; no duplicate sound by default |
| Swipe dismissal | Island-only default; optional system notification cancellation |
| Do Not Disturb | Respect by default |
| Lock screen | Hide by default |

**Per-app overrides:** enabled state, priority, duration, layout, sender visibility, message visibility, character count, icon style, accent, animation, gestures, categories/channels, muted conversations, privacy and activity behavior. Global settings are inherited unless overridden. Provide search, bulk selection, app groups, and reset-to-global controls. App discovery must respect Android package visibility restrictions.

Examples: WhatsApp shows sender and message for eight seconds; Gmail shows sender and subject for four seconds; identified banking apps show icon-only or are excluded.

### 5.6 Animation settings

| Setting | Options |
|---|---|
| Preset | iOS-inspired, smooth, snappy, elastic, minimal |
| Speed | Fast to slow (preview 150–850 ms nominal) |
| Spring stiffness | Advanced numeric tuning |
| Damping | Adjustable |
| Overshoot | None to moderate |
| Content fade and delay | Adjustable |
| Content scale | Adjustable |
| Gesture resistance | Adjustable |
| Swipe threshold / velocity | Adjustable |
| Entry | Stretch, morph, fade |
| Exit | Contract, morph, fade |
| Reduced motion | Respect system setting; optional manual reduction |
| Refresh | Automatic, 60 Hz preference, high-refresh preference if supported |
| Haptics | Enable, strength/pattern where supported |

Default motion should be controlled rather than excessively bouncy. Provide replay, state selectors, and reset to recommended settings. A spring has no fixed duration; any duration UI should map to physical parameters or a non-spring fallback consistently.

### 5.7 Gestures

| Gesture | Default | Alternatives |
|---|---|---|
| Tap compact | Expand | Open app, show actions |
| Tap expanded | No change | Open app, collapse |
| Swipe up | Dismiss to idle | Temporarily hide |
| Swipe down | Expand | Show notification list |
| Swipe left | Previous notification | Dismiss |
| Swipe right | Next notification | Dismiss |
| Long press | Quick actions | Expand, open settings |
| Double tap | Disabled | Open app, flashlight toggle where supported |
| Tap idle | Disabled | Show system info |
| Long press idle | Quick settings | Open application |

Allow independent mappings for idle, compact, expanded and activity states. Use touch slop, velocity and directional discrimination. Swipe takes priority over tap. Preserve notification shade access outside the overlay. Make all controls accessible and offer non-gesture alternatives.

### 5.8 Visibility, profiles and automation

| Profile | Example behavior |
|---|---|
| Default | Full functionality |
| Gaming | Hide during fullscreen games |
| Work | Only work and messaging apps |
| Driving | Hide private messages; prioritize navigation |
| Sleep | No ordinary previews |
| Privacy | Icons only |
| Battery saving | Reduced effects and optional updates |
| Minimal | Smaller island, essential indicators only |

Profile triggers: manual, time window, charging status, battery saver, Do Not Disturb, supported foreground-app detection. Avoid unnecessary accessibility or usage permissions. Resolve simultaneous triggers using explicit priority and manual override. Allow user-managed profiles, import/export JSON, version validation, and settings-only backups. Never export notification text or action handles.

## 6. Notification engine

Use Android's NotificationListenerService for authorized notification events, ranking changes, updates, and removals. Rendering must not happen inside its callbacks.

```mermaid
flowchart TD
    A[Notification posted or updated] --> B[Validate listener access]
    B --> C[Normalize metadata]
    C --> D[Privacy and lock-state filtering]
    D --> E[Global and per-app rules]
    E --> F{Eligible?}
    F -->|No| G[Ignore]
    F -->|Yes| H[Deduplicate and prioritize]
    H --> I[Bounded queue]
    I --> J[Compact state]
    J -->|Tap| K[Expanded state]
    J -->|Swipe up or timeout| L[Idle or previous activity]
    K -->|Swipe up| L
    K -->|Explicit action| M[Execute provided PendingIntent or RemoteInput]
```

### 6.1 Data extraction

| Field | Source |
|---|---|
| App identity | Package name / PackageManager |
| App icon | App icon or notification icon |
| Sender | MessagingStyle, Person, fallback title |
| Message | MessagingStyle, EXTRA_TEXT, EXTRA_BIG_TEXT |
| Profile picture | Person icon or large notification icon when available |
| Timestamp | Post time |
| Conversation | Shortcut ID / available metadata |
| Grouping | Notification group key and summary flags |
| Priority | Ranking and channel information when available |
| Open action | Content PendingIntent |
| Reply | Notification action with RemoteInput |
| Other actions | Notification.Action |

Prefer structured messaging metadata. Fall back to title and text for generic notifications. Never invent sender names or message contents. Support Unicode, Bangla, emoji, RTL and grapheme-safe truncation. Missing or redacted fields must remain missing or redacted. Avoid exposing underlying private data from notification extras when privacy rules disallow it.

### 6.2 Internal model (illustrative Kotlin)

```kotlin
data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val sender: String?,
    val title: String?,
    val message: String?,
    val postedAt: Long,
    val conversationId: String?,
    val priority: Int,
    val category: String?,
    val isSensitive: Boolean,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val contentIntent: PendingIntent?,
    val actions: List<IslandAction>
)
```

Keep notification data and action handles in bounded memory by default. Persist settings independently. The code snippets in this plan are illustrative and require imports, concrete types, permissions and lifecycle wiring before compilation.

### 6.3 Listener skeleton

```kotlin
class IslandNotificationService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        // Publish listener health. Reconcile existing active notifications
        // without replaying all historical alerts.
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification,
        rankingMap: RankingMap
    ) {
        // Normalize, redact, filter and dispatch an event.
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Remove or reconcile the matching active item.
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Clear sensitive cached data and publish health state.
    }
}
```

Also handle ranking updates, listener reconnection and notification access revocation. Register the service with the correct manifest binding permission and intent filter.

### 6.4 Queue and conflict management

| Scenario | Behavior |
|---|---|
| Single notification | Compact arrival |
| Same key updated | Update existing content; avoid restarting animation unnecessarily |
| Same sender repeatedly | Merge when enabled |
| Different senders | Queue or replace according to policy |
| New item while expanded | Queue by default |
| Notification during music | Temporarily interrupt; preserve music state |
| Incoming call | Higher priority if configured and available |
| Original notification removed | Remove matching item |
| Swipe up | Dismiss current overlay preview; return to idle by default |
| Group summary + children | Deduplicate |
| Listener reconnect | Reconcile without replaying all old notifications |

Use notification keys, timestamps and content fingerprints. Bound queue to 30 by default, expire stale items, discard duplicates and clear private data when appropriate. For queued items after dismissal, default to restoring idle first; do not immediately reopen against the user's swipe. Let a configurable queue policy determine subsequent presentation.

### 6.5 Notification actions

Use only provided PendingIntent and RemoteInput capabilities to open conversations, reply, mark read, archive, or perform other supported actions. Do not simulate clicks within apps via accessibility. Show actions only when available. Handle canceled PendingIntents and exceptions gracefully. Inline reply needs a separate focusable input mode or supported activity with keyboard handling; the persistent overlay must not remain focusable. Explicitly confirm potentially destructive actions when appropriate.

## 7. Island state management

Use a centralized state machine with serialized event processing and StateFlow. Keep current system status independently of the displayed state, so idle restores fresh indicators.

```kotlin
sealed interface IslandState {
    data class Idle(val systemStatus: SystemStatus) : IslandState
    data class Compact(val notification: IslandNotification) : IslandState
    data class Expanded(val notification: IslandNotification) : IslandState
    data class LiveActivity(
        val activity: ActivityModel,
        val expanded: Boolean = false
    ) : IslandState
    data class MultipleActivities(
        val primary: ActivityModel,
        val secondary: ActivityModel
    ) : IslandState
    data object Hidden : IslandState
}

sealed interface IslandEvent {
    data class NotificationReceived(val notification: IslandNotification) : IslandEvent
    data class NotificationRemoved(val key: String) : IslandEvent
    data class BatteryChanged(val battery: BatteryState) : IslandEvent
    data class NetworkChanged(val network: NetworkState) : IslandEvent
    data object Tap : IslandEvent
    data object SwipeUp : IslandEvent
    data object SwipeDown : IslandEvent
    data object Timeout : IslandEvent
    data object ScreenLocked : IslandEvent
    data object ScreenUnlocked : IslandEvent
}
```

### Transition rules

| Current | Event | Next |
|---|---|---|
| Idle | Eligible new notification | Compact |
| Compact | Tap | Expanded |
| Compact or expanded | Swipe up | Idle (or previous activity if configured) |
| Compact | Timeout | Idle / previous activity |
| Compact | New item | Update, queue, replace according to policy |
| Expanded | New item | Stay expanded; queue by default |
| LiveActivity | Incoming message | Compact; retain live activity |
| Any | Lock / disable / unsupported display | Hidden |
| Hidden | Unlock / resume | Idle or eligible active activity |

Implementation details: use monotonic timing for timeouts, cancel stale timeout jobs when state changes, serialize gesture and notification events, and resume interrupted animations from their current geometry and velocity. Do not replay sensitive content after lock/unlock by default.

## 8. Animation and rendering

Use one persistent primary rendering surface. No new primary overlay per notification. Use native Canvas rendering and SpringAnimation or a synchronized physics integrator. Cache layouts and icons. Avoid costly blur/shader effects in the default solid-black design.

```kotlin
data class IslandGeometry(
    val width: Float,
    val height: Float,
    val top: Float,
    val centerX: Float,
    val cornerRadius: Float,
    val contentAlpha: Float,
    val contentScale: Float
)
```

### 8.1 Proposed timing and tuning

| Parameter | Starting value |
|---|---:|
| Spring stiffness | 450 |
| Damping ratio | 0.82 |
| Idle to compact | 350–450 ms target |
| Compact to expanded | 400–500 ms target |
| Dismissal | 250–350 ms target |
| Content fade | 150 ms |
| Content entry delay | 80–120 ms |
| Content initial scale | 0.94 |
| Maximum visual overshoot | ~3% |
| Swipe-up distance threshold | 24 dp, with velocity and touch slop |

Idle-to-compact sequence: geometry starts stretching immediately; idle icons fade during early motion; new content fades in once sufficient space exists. Compact-to-expanded: width and height grow; compact content fades; full content appears with a subtle scale/fade. Dismissal reverses smoothly. Tune on the real device; timing is not guaranteed by spring constants alone.

### 8.2 Gesture-driven dismissal

Track pointer motion and velocity. Interpolate shape dimensions and content alpha toward idle during upward drag. Keep camera anchor stationary. Commit when distance or velocity threshold is exceeded; otherwise spring back. Cancel on invalid/multiple-pointer gestures as appropriate. Preserve external system gestures.

### 8.3 Renderer and window synchronization

Use hardware-accelerated rendering, cached TextLayout and app icon bitmaps, bounded allocations, Choreographer/frame-aligned animation updates. Ensure animated visual bounds and touchable region are synchronized. Avoid full-screen touchable overlays. Test whether resizing window bounds each frame introduces jank; if necessary use a bounded animation container and supported touch-region handling, never intercepting unrelated input. Stop rendering callbacks when stationary or screen off. Respect reduced-motion and system animation-scale preferences where available.

## 9. Overlay and Vivo compatibility

**This is the primary engineering risk and must be investigated before building the full application.** Ordinary application overlays are below critical system UI, including the status bar. Camera-level placement and hiding native status icons are separate problems. Neither is guaranteed on OriginOS.

### 9.1 Rendering backends

| Backend | Purpose |
|---|---|
| TYPE_APPLICATION_OVERLAY | Preferred initial test, requires overlay access |
| TYPE_ACCESSIBILITY_OVERLAY | Optional alternative if appropriate, permitted and validated |
| In-app preview | Works without overlay access |
| Compatibility placement | Below status bar if required and explicitly accepted |

Decouple renderer and window backend. Accessibility access is not a guarantee of unrestricted System UI control. Do not use it to bypass Android security or read other apps' screens. If the desired layout is unavailable with supported APIs, document the limitation and ask the user whether a fallback is acceptable.

### 9.2 Window configuration (illustrative)

```kotlin
val params = WindowManager.LayoutParams(
    width,
    height,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
    PixelFormat.TRANSLUCENT
).apply {
    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
    if (Build.VERSION.SDK_INT >= 30) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams
            .LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
}
```

This is only a starting configuration, not tested OriginOS code. Set actual `gravity`, `x`, `y`, bounds and insets based on device measurements and chosen backend. Handle window attach/detach and permission errors gracefully. Never assume the cutout flag overrides system restrictions.

### 9.3 Device compatibility modes

- **A — Seamless (desired):** Island centered on the camera, internal network and battery icons, duplicate native icons hidden using supported settings if available.
- **B — Coexistence:** Camera-level island with native status bar retained; selectively disable duplicate custom indicators, or retain them if user chooses and layout allows.
- **C — Compatibility fallback:** Position below native status bar if camera-level placement cannot be achieved. Not the intended design; do not ship as the default without user approval.

Onboarding should identify and guide users through native Origin Island controls, where present, under Settings → Notifications & status bar → Origin Island. Menu labels and available settings may vary by firmware and region. Disable conflicting native reminders only with the user's choice.

### 9.4 Duplicate heads-up notifications

System banners may appear alongside Fluid Island. Provide a guided way to disable floating banners for selected apps while preserving notification shade entries, sound, notification access and history. Respect channel settings. Do not automatically cancel all incoming notifications.

### 9.5 Phase-zero feasibility test matrix

Test on the actual phone, record exact OriginOS/Android build and regional firmware, and capture redacted screenshots or screen recordings with user consent:

- Camera-level overlay position on home screen, settings, ordinary apps, notification shade, keyboard, portrait and landscape.
- Native status icon collision and available supported visibility settings.
- Accessibility overlay behavior, only if needed and explicitly enabled.
- Touch handling, app gestures and status bar swipe-down.
- Behavior on secure/protected screens, screen off, lock/unlock and permission prompts.
- Background persistence with ordinary battery settings and after supported Vivo autostart/background power settings.
- Notification access for real WhatsApp and Messenger messages.
- Hardware refresh-rate and animation behavior.

**Go/no-go:** Proceed with the intended design if the camera-level overlay works acceptably and does not disrupt essential system interactions. If status icon replacement is unavailable, agree on the acceptable coexistence layout before investing in further customization.

## 10. System information providers

Each provider should register only necessary callbacks, publish immutable state and unregister on teardown. Update only when state changes. Keep rendering independent of providers.

| Information | API / source | Feasibility |
|---|---|---|
| Battery percentage | BatteryManager / battery broadcast | High |
| Charging state | ACTION_BATTERY_CHANGED | High |
| Battery temperature | Battery intent extras | High |
| Battery saver | PowerManager | High |
| Cellular signal | TelephonyCallback | High, subject to access |
| Wi-Fi connectivity | ConnectivityManager / NetworkCapabilities | High |
| Wi-Fi signal | WifiInfo where permitted | Permission/device-dependent |
| 4G/5G type | TelephonyDisplayInfo and available telephony state | Permission/device-dependent |
| Dual SIM | SubscriptionManager and per-subscription callbacks | Permission-dependent |
| Bluetooth connectivity | BluetoothManager and callbacks | Permission-dependent |
| Bluetooth battery | Supported public device information | Device-dependent |
| Network speed | TrafficStats byte-count deltas | Approximate, availability-dependent |
| VPN | NetworkCapabilities | High |
| Airplane mode | Supported system settings/broadcasts | High |
| Flashlight status | CameraManager.TorchCallback | Device-dependent |
| Charging wattage | Available battery measurements | Device-dependent estimate only |
| Remaining charging time | BatteryManager where supported | Device-dependent |

### 10.1 Battery visual states

| State | Appearance |
|---|---|
| Fully charged | Normal neutral fill, 100% |
| Charging | Green fill and lightning symbol |
| Normal | Neutral white/gray fill |
| Low (proposed ≤20%) | Optional amber fill |
| Critical (proposed ≤5%) | Optional red fill |

Thresholds and colors are configurable. Add optional charging confirmation animation, temperature, low-power indicator and charging alerts. Do not claim Vivo FlashCharge protocol or exact wattage unless reliable data is available.

### 10.2 Network semantics

Distinguish cellular registration, signal level, network type, active mobile data, Wi-Fi connectivity and active default network. A phone can have a registered cellular network while using Wi-Fi for data. Show only verified values. Unavailable data must not be fabricated. Unsubscribe from callbacks when no longer needed; use polling only for optional speed estimates at a conservative interval while visible.

## 11. Live activities

Live activities are ongoing states rather than ordinary timed message previews. They remain visible while active and provide an expanded view with supported controls.

| Activity | Compact content | Expanded / controls | Source | Priority |
|---|---|---|---|---|
| Charging | Charging, battery % | Battery details | Battery broadcasts | P0 |
| Music | Album art, playback indicator | Track, artist, progress, available media controls | MediaSessionManager | P1 |
| Flashlight | Icon, on/off | Supported toggle | CameraManager | P1 |
| Built-in timer | Timer icon, countdown | Pause, resume, stop | Internal timer engine | P1 |
| Bluetooth | Connected device | Available device data | Bluetooth events | P1 |
| Incoming call | Caller or call icon | Exposed accept/decline/open actions | Call notification | P2 |
| Active call | Call icon, duration | Available call controls | Call state/notification | P2 |
| Navigation | Turn direction, distance | Available route details | Navigation notification | P2 |
| Downloads | Progress | Available actions | Progress notification | P2 |
| Screen recording | Recording indicator | Available actions | Recording notification | P2 |
| Foodpanda | Available delivery progress | Available order details | Notification metadata | P3 |
| Uber / Pathao | Available ride progress | Available trip details | Notification metadata | P3 |
| Sports | Available score | Available match details | Ongoing notification | P3 |
| Package delivery | Tracking status | Available tracking detail | Notification metadata | P3 |

P0 = foundational; P1 = next; P2 = conditional; P3 = experimental. Do not create fake ongoing data or promise internal app integration. For music, an animated playback indicator need not represent actual audio waveform; label it as decorative unless real authorized audio data is available. Use only supported media session actions. Call actions depend on permissions, notification-provided actions and applicable platform roles.

### 11.1 Simultaneous activities

Optional secondary bubble inspired by iPhone behavior, disabled or enabled via settings. Example: primary pill contains music, smaller bubble contains timer. Configure activity priority, side, maximum visible activities, interruption and persistence. Do not overlap camera or native icons. If insufficient space, fall back to one visible activity and an activity switcher.

## 12. Permissions and onboarding

Request least privilege, only when needed. Explain sensitive access before sending users to system settings. The application must degrade safely when access is denied or revoked.

| Permission / access | Purpose | Requirement |
|---|---|---|
| Notification listener access | Read eligible notifications | Required for notification features |
| BIND_NOTIFICATION_LISTENER_SERVICE | Manifest service binding permission | Required for listener declaration, not a user runtime permission |
| SYSTEM_ALERT_WINDOW | Display over apps | Primary overlay backend |
| Accessibility service access | Optional permitted alternate overlay | Conditional, explicit user consent |
| ACCESS_NETWORK_STATE | Network state | Required for network features |
| ACCESS_WIFI_STATE | Wi-Fi information | Conditional |
| READ_PHONE_STATE | Protected cellular info | Conditional |
| BLUETOOTH_CONNECT | Bluetooth info | Optional |
| POST_NOTIFICATIONS | App/service notifications | Conditional; respect API behavior |
| VIBRATE | Haptics | Optional |
| RECEIVE_BOOT_COMPLETED | Eligible reboot recovery | Optional |
| CAMERA | Flashlight if required | Optional |
| FOREGROUND_SERVICE | If persistent foreground service used | Conditional |
| FOREGROUND_SERVICE_SPECIAL_USE | Only if eligible special-use type is justified | Conditional |
| INTERNET | Not needed | Omit |

Foreground service start restrictions, service type requirements, notification behavior and boot restrictions depend on Android/targetSdk. Verify current rules before implementing. Do not continuously restart services or use WorkManager for a permanent overlay. Start from a visible user interaction when required. Follow Android's restricted settings flow for sideloaded apps when applicable; never circumvent it.

### Onboarding sequence

1. Welcome: demonstrate idle, compact and expanded views.
2. Explain and request notification access.
3. Explain and request overlay access; use alternative only if required.
4. Camera calibration, auto-detection and manual adjustment.
5. Select system indicators and request only additional relevant permissions.
6. Vivo optimization: guide user through native Origin Island conflicts, supported autostart and background power settings.
7. Select apps or enable all eligible apps.
8. Send an in-app test event, then test a real incoming notification.
9. Activate and show service/permission status dashboard.

## 13. Privacy and security

| Setting | Default |
|---|---|
| Internet | No INTERNET permission |
| Analytics / ads / cloud | None |
| Notification history | Off |
| Lock-screen previews | Hidden |
| Identified banking apps | Hide content or exclude by default |
| Sensitive messages / OTP | Redact; do not display protected content |
| Notification text in logs | Prohibited |
| Diagnostics | Redacted, user-initiated export |
| Backups | Settings only |
| Clear data | Available |

Respect Android 15+ sensitive notification protections and any OEM-specific restrictions; never attempt to bypass them. Avoid screen scraping, continuous screenshots, unauthorized accessibility automation, or storing notification action tokens on disk. Clear in-memory sensitive data on lock, permission revocation, and service disconnection as appropriate. Minimize exported components; validate configuration imports, restrict file size and allowable values, handle malicious or malformed notification extras without crashing. Consider an optional authenticated privacy settings screen if history is added. Keep debug and release signing separate and protect release signing keys.

If publishing on Google Play, reassess overlay, foreground service, package visibility, notification access, and accessibility policies. An accessibility backend must be accurately disclosed and must not be falsely labeled as a disability accessibility tool.

## 14. Reliability and performance

### 14.1 Lifecycle

| Event | Required response |
|---|---|
| Close settings | Island continues where permitted |
| App switching | Stable island |
| Screen off | Stop rendering and optional work |
| Screen on | Restore appropriate state |
| Lock | Hide sensitive content |
| Rotation / resolution change | Recalculate geometry |
| Service terminated | Recover via supported lifecycle, no restart loops |
| Permission revoked | Safely disable feature; show health state when possible |
| Reboot | Restore config; resume only if permitted |
| Force-stop | Stay stopped until user relaunches |
| Battery saver | Reduce optional effects and update rates |
| System overlay hidden | Respect restriction; do not attempt to override |

### 14.2 Proposed performance targets

| Metric | Target |
|---|---|
| Animation refresh | Up to 120 Hz on supported display modes |
| Listener-to-animation-start latency | <150 ms in ordinary unlocked use |
| Frame budget at 120 Hz | 8.33 ms |
| Additional battery drain | <2 percentage points versus matched 24-hour baseline (initial goal) |
| Idle rendering | No continuous frame callbacks when stationary |
| Memory | Bounded caches and queues; no sustained growth |

Targets are not guarantees. Measure on the physical Vivo using Android Studio Profiler, Perfetto, Macrobenchmark and frame timing. Battery tests must compare matched conditions (brightness, network, usage, screen-on time, battery state, background activity); repeat tests because battery percentage is coarse. Report actual results rather than claiming target compliance without measurements.

### 14.3 Optimization

Event-driven battery/network updates, bounded icon cache, cached text layouts, no screenshot-based rendering, minimal allocation per frame, cancellation of stale timers, no busy loops, no work while paused beyond necessary listener lifecycle. Diagnostics should show permissions, service health, firmware, last event time and redacted error codes without displaying message contents.

## 15. Settings persistence

Use Jetpack DataStore (typed or preferences-based schema with validation). Keep separate global settings, per-app overrides, profiles, and per-device calibration. Persist only settings by default. Provide schema migrations, import/export JSON, independent resets, and full factory reset. Reject invalid imports with an explanation and preserve existing configuration on failure.

Example baseline configuration (proposed defaults; not a measured device calibration):

```json
{
  "schemaVersion": 1,
  "enabled": true,
  "appearance": {
    "backgroundColor": "#000000",
    "opacity": 1.0,
    "idleWidthDp": 210,
    "idleHeightDp": 34,
    "compactWidthPercent": 88,
    "compactHeightDp": 34,
    "expandedWidthPercent": 94,
    "expandedCornerRadiusDp": 28,
    "showBorder": false,
    "showShadow": false
  },
  "position": {
    "autoDetectCamera": true,
    "horizontalOffsetDp": 0,
    "verticalOffsetDp": 0,
    "hideInLandscape": true
  },
  "idleIndicators": {
    "left": ["cellular_signal", "wifi", "network_type"],
    "right": ["battery_percentage", "battery_icon", "charging_status"]
  },
  "notifications": {
    "enabled": true,
    "defaultState": "compact",
    "showAppIcon": true,
    "showAppName": false,
    "showSender": true,
    "showMessagePreview": true,
    "previewMaxCharacters": 24,
    "compactDurationSeconds": 8,
    "autoExpand": false,
    "ignoreSilentNotifications": true,
    "respectDoNotDisturb": true,
    "dismissSystemNotification": false,
    "queueLimit": 30
  },
  "animation": {
    "preset": "ios_inspired",
    "stiffness": 450,
    "dampingRatio": 0.82,
    "hapticsEnabled": true,
    "respectReducedMotion": true
  },
  "gestures": {
    "compactTap": "expand",
    "swipeUp": "dismiss",
    "swipeLeft": "previous",
    "swipeRight": "next",
    "longPress": "quick_actions"
  },
  "privacy": {
    "showOnLockScreen": false,
    "storeNotificationHistory": false,
    "redactSensitiveContent": true,
    "allowAnalytics": false
  },
  "perAppOverrides": {},
  "profiles": []
}
```

The earlier interactive settings preview included experimental adjustments (165 dp width, 38 dp height, 18 dp radius, and reordered left-side indicators). These should remain supported customization options, not silently replace the baseline defaults without explicit confirmation and device calibration.

## 16. Development roadmap

Do not implement all customization before verifying the primary overlay feasibility. Estimates below are rough engineering effort from the original plan, not commitments or background work estimates. They assume an experienced Android developer and exclude unpredictable firmware issues.

| Phase | Deliverables | Indicative effort |
|---|---|---|
| 00 Feasibility | Installable camera-level overlay, status bar collision, touches, service survival | 2–4 days |
| 01 Renderer | Solid black pill, calibration, geometry, spring animations | 3–5 days |
| 02 Notifications | Parser, queue, compact arrival, tap expansion, swipe dismissal | 4–7 days |
| 03 Indicators | Cellular, Wi-Fi, network, battery, charging | 3–5 days |
| 04 Settings | Appearance, position, animations, gestures, per-app rules and live previews | 7–12 days |
| 05 Activities | Music, flashlight, timer, Bluetooth, supported calls/progress | 7–14 days |
| 06 Reliability | OriginOS testing, battery, lifecycle, security, performance | 5–10 days |
| 07 Release | Signed APK, documentation, diagnostics, configuration and regressions | 2–4 days |

### Release milestones

| Version | Deliverable |
|---|---|
| v0.1 | Overlay feasibility APK |
| v0.2 | Idle island with live system indicators |
| v0.3 | Compact and expanded notifications |
| v0.4 | Refined animation and gestures |
| v0.5 | Appearance and per-app customization |
| v0.6 | Music and system activities |
| v0.7 | Profiles and advanced settings |
| v0.9 | Vivo stability and compatibility testing |
| v1.0 | Complete personal-use release |

### Definition of done for each phase

Source compiles, appropriate tests pass, permissions are documented, no sensitive information is logged, and the feature is demonstrated on the physical device where applicable. Report actual blockers before moving to dependent phases. Maintain a CHANGELOG, known limitations and install instructions.

## 17. Testing and acceptance criteria

Do not mark any checklist item as passed without testing it.

### Core design

- [ ] Island aligns with physical camera on Vivo X200 Pro.
- [ ] Pure black default in all states; no border, shadow or glass.
- [ ] No separate notification card or connector.
- [ ] Idle network, Wi-Fi and mobile indicators appear on left.
- [ ] Idle battery percentage and charging indicator appear on right.
- [ ] No text or icon overlaps camera or safe screen areas.

### Notifications

- [ ] WhatsApp notification arrives compact by default.
- [ ] Messenger notification arrives compact by default.
- [ ] Generic eligible app notification is supported.
- [ ] App icon and sender appear left; short actual message right.
- [ ] App name is hidden in compact mode.
- [ ] Tapping compact expands same island without launching app.
- [ ] Swipe up from compact and expanded restores idle.
- [ ] Multiple notifications do not create duplicate overlay windows.
- [ ] Supported actions launch or reply correctly; unsupported actions hidden.
- [ ] Group summaries, repeated updates, removals and reconnect handled correctly.
- [ ] Long, Bangla, RTL and emoji text handled without broken truncation.

### Animation

- [ ] Camera anchor remains stationary through every transition.
- [ ] No noticeable jank on supported display modes.
- [ ] Upward dismissal follows finger continuously.
- [ ] Canceled swipe returns to previous state smoothly.
- [ ] Interrupted animations resume from current geometry without snapping.
- [ ] Reduced-motion preferences respected.

### Device compatibility

- [ ] Native status bar conflicts resolved or documented and accepted.
- [ ] Notification shade remains accessible.
- [ ] Unrelated app touches are not blocked.
- [ ] Landscape and fullscreen behavior follows settings where detectable.
- [ ] Protected screens can hide or suppress overlay without interference.
- [ ] Locking hides sensitive content.
- [ ] Service remains stable during normal background use.
- [ ] Reboot recovery works where permitted; force-stop respected.
- [ ] Permission revocation handled safely.

### Settings

- [ ] Changes update live preview and active overlay correctly.
- [ ] Global and per-app inheritance behaves correctly.
- [ ] Indicator ordering and overflow rules work.
- [ ] Profile trigger priority is deterministic.
- [ ] Valid imports restore settings; invalid imports do not corrupt data.
- [ ] Factory and category resets work.

### Performance and privacy

- [ ] Matched 24-hour battery baseline comparison completed.
- [ ] Memory remains bounded after repeated notifications and app switching.
- [ ] No continuous render callbacks while stationary.
- [ ] No private notification text in logs, exports or backups.
- [ ] App works without INTERNET permission.
- [ ] Sensitive and protected notification content is not exposed.

### Automated testing

- Unit: notification parser, privacy filtering, deduplication, queue expiry, priorities, state transitions, configuration migration, geometry clamping, gesture decision thresholds.
- Integration: listener connection/disconnection, permission handling, overlay attach/detach, screen lock, settings persistence and supported notification actions.
- UI: onboarding, settings, live preview, reset, app-specific configuration and accessibility labels.
- Benchmarks: frame timing, notification processing latency, icon cache limits and memory retention.
- Manual device testing: actual apps, actual system UI, Vivo power management and firmware-specific behavior. Emulator testing cannot establish OriginOS compatibility.

## 18. Feasibility assessment and technical references

| Feature | Without root |
|---|---|
| Solid black pill and morphing animation | Achievable |
| Most eligible notifications, including messaging apps | Achievable with access; content-dependent |
| Compact → expanded → dismiss | Achievable |
| Extensive settings | Achievable |
| Battery indicators | Achievable |
| Wi-Fi/cellular indicators | Achievable with available data/permissions |
| Music controls | Achievable for exposed sessions/actions |
| Inline replies | Where notification exposes RemoteInput |
| Camera-level overlay | Requires physical device testing |
| Consistent 120 Hz | System-dependent |
| Background persistence | OriginOS-dependent |
| Third-party delivery/ride activities | Notification-data-dependent |
| Full native status bar replacement | Restricted; not guaranteed |
| Modify native Vivo Origin Island | No documented public API assumed |
| Overlay on protected screens | Restricted; respect system behavior |

### Official Android references

- NotificationListenerService: https://developer.android.com/reference/android/service/notification/NotificationListenerService
- Notification.MessagingStyle: https://developer.android.com/reference/android/app/Notification.MessagingStyle
- RemoteInput: https://developer.android.com/reference/android/app/RemoteInput
- WindowManager.LayoutParams: https://developer.android.com/reference/android/view/WindowManager.LayoutParams
- Display cutouts: https://developer.android.com/develop/ui/views/layout/display-cutout
- Spring animation: https://developer.android.com/develop/ui/views/animations/spring-animation
- TelephonyCallback: https://developer.android.com/reference/android/telephony/TelephonyCallback
- BatteryManager: https://developer.android.com/reference/android/os/BatteryManager
- MediaSessionManager: https://developer.android.com/reference/android/media/session/MediaSessionManager
- Foreground services: https://developer.android.com/develop/background-work/services/fgs
- Android 15 behavior changes: https://developer.android.com/about/versions/15/behavior-changes-all
- DataStore: https://developer.android.com/topic/libraries/architecture/datastore
- Macrobenchmark: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview

These are reference entry points for implementation. Verify current API, permissions, store policy and OEM behavior at build time. The user's exact OriginOS build and capabilities have not been verified in this plan.

## 19. First implementation milestone

Build a small, installable proof-of-concept APK before the full application. It must contain:

1. Persistent solid-black pill centered on the Vivo X200 Pro front camera wherever supported.
2. Live cellular signal, Wi-Fi and mobile network indicators on the left.
3. Battery percentage and charging indicator on the right.
4. Adjustable position, width, height and camera clearance.
5. Real WhatsApp/Messenger and generic notification access.
6. Automatic compact arrival with app icon + sender on left and actual short message on right; no app name.
7. Tap compact to expand the same island; swipe up to restore idle.
8. Smooth spring transitions; stationary camera anchor.
9. Supported background lifecycle, permission health, and safe lock-screen behavior.
10. Native status bar and Origin Island compatibility tests.

Exclude elaborate dashboards, optional glass rendering, music controls, profiles and third-party live activities until this milestone is validated. Deliver source, installable APK, build instructions, test results and known limitations. Only proceed to full development once camera-level placement and the status bar coexistence or replacement compromise have been verified and accepted.

**Key engineering decision:** a standalone Android overlay can implement the requested notification UI. It does not inherit Vivo's system privileges. The project's main unresolved risk is whether the particular OriginOS firmware permits the exact desired camera-level layout without duplicate system indicators or disruption to system gestures.
