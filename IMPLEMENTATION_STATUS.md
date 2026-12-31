# Fluid Island — Implementation Status

This document distinguishes between features verified by automated tests in the build environment and features that require physical Vivo X200 Pro (OriginOS) device validation.

## 1. Implemented and Tested (JVM / Robolectric SDK 36)

- **Settings Serialization & Validation (`SettingsSerializer`)**: Round-trip JSON export/import, bounds clamping, schema version validation, and malformed JSON rejection verified by `SettingsSerializerAndMigrationTest`.
- **Notification Parsing & Grapheme Truncation (`NotificationParser`)**: `MessagingStyle` sender/message extraction on real Android `StatusBarNotification` objects, Bangla/ZWJ-emoji grapheme truncation, and banking package heuristics verified by `NotificationParserAndTruncationTest` and `FluidIslandRobolectricTest`.
- **Filtering, Redaction & Per-App Inheritance (`NotificationFilter`, `IslandSettings.resolveAppRule`)**: Lock-screen suppression, DND suppression, silent filtering, muted channel suppression, Privacy profile, and banking/OTP redaction verified by `NotificationFilterAndPrivacyTest`.
- **Deduplication & Priority Queue (`NotificationDeduplicator`, `NotificationQueue`)**: Priority sorting, bounded capacity eviction, stale expiry, in-place updates, repeated sender merging, and burst deduplication verified by `NotificationQueueAndDeduplicatorTest`.
- **State Machine (`IslandStateEngine`)**: Serialized transitions (`Idle -> Compact -> Expanded -> Idle`), Live Activity interruption and restoration, `MultipleActivities` composition, and lock-screen hiding verified by `IslandStateEngineTest`.
- **Geometry & Gesture Classification (`IslandGeometryCalculator`, `IslandGestureClassifier`)**: Camera cutout centering, non-overlapping left/right safe zones, Fallback status-bar offset, and directional swipe/tap thresholds verified by `IslandGeometryAndGestureTest`.
- **Jetpack Compose UI & Diagnostics (`MainActivity`, `FluidIslandNavHost`, `DiagnosticsManager`)**: Onboarding skip, Dashboard render, navigation to Appearance screen, test notification dispatch, and redacted diagnostics export verified by `FluidIslandRobolectricTest`.
- **Build & APK Compilation**: Verified via `compile_applet` (`assembleDebug` pipeline) and `./gradlew :app:testDebugUnitTest`.

## 2. Implemented, Pending Physical Vivo X200 Pro Device Testing

- **System-Wide Overlay Window (`OverlayWindowController`, `IslandOverlayService`)**: Implemented with `TYPE_APPLICATION_OVERLAY`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, bounded touch-safe `WindowManager.LayoutParams` synchronization, and optional `TYPE_ACCESSIBILITY_OVERLAY` (`IslandAccessibilityService`). Physical Vivo OriginOS z-order above/around status bar icons and native Origin Island coexistence must be tested on real hardware.
- **Physics-Based Canvas Renderer (`FluidIslandView`, `IslandAnimationEngine`)**: Implemented with AndroidX `SpringAnimation` (`FloatValueHolder`), hardware-accelerated Canvas drawing, cached `StaticLayout`, and drag-to-dismiss interpolation. 120 Hz frame pacing and visual alignment with the physical Vivo X200 Pro punch-hole camera require physical device calibration.
- **Hardware & System Providers**:
  - `BatteryProvider` (`BatteryManager`, `PowerManager`)
  - `NetworkProvider` (`ConnectivityManager`, `TelephonyCallback`, `WifiManager`, `TrafficStats`)
  - `BluetoothProvider` (`BluetoothManager` A2DP/Headset profiles & battery broadcast)
  - `MediaProvider` (`MediaSessionManager` active controllers & transport controls)
  - `FlashlightProvider` (`CameraManager.TorchCallback` & `setTorchMode`)
  - `TimerProvider` (built-in countdown engine)
- **Live `RemoteInput` Inline Reply (`InlineReplyActivity`, `NotificationActionHandler`)**: Implemented via translucent focusable dialog activity so the persistent overlay remains `FLAG_NOT_FOCUSABLE`. Requires live testing against WhatsApp/Messenger notifications.
- **DataStore Persistence Across Process Restarts (`SettingsRepository`)**: Wired to `preferencesDataStore`; cold-start persistence should be verified on device.

## 3. Partially Implemented / Platform-Dependent

- **Fullscreen App Detection**: Android does not provide a non-privileged callback for arbitrary third-party app fullscreen status without accessibility window scraping (which is intentionally disabled for privacy). `VisibilitySettings.showInFullscreen` and `PositionSettings.hideInFullscreen` expose the state toggle and react when `EnvironmentChanged(isFullscreen = ...)` is signaled, while portrait/landscape detection is fully automatic via `Configuration`.
- **Foreground App Automation Triggers**: Time window, charging, battery saver, and Do Not Disturb triggers are wired; foreground-package triggers are intentionally omitted to avoid invasive `UsageStats` or window-scraping accessibility permissions.
- **Third-Party Live Activities (Calls, Navigation, Downloads, Deliveries, Rides, Sports)**: Implemented via standard `NotificationListenerService` ongoing notification metadata (`CATEGORY_CALL`, `CATEGORY_NAVIGATION`, `EXTRA_PROGRESS`). Output fidelity depends strictly on what each third-party app publishes to Android notifications.

## 4. Blocked by Android / OEM Restrictions (Without Root)

- **Automatic Hiding of Native OriginOS Status Bar Icons**: Standard Android apps cannot programmatically remove System UI status bar icons without `WRITE_SECURE_SETTINGS` via ADB or root. Users must adjust native Origin Island / status bar icon visibility in Vivo Settings or choose Coexistence mode.
- **Overlays on Protected/Secure Screens**: Android blocks or hides overlays on lock-screen biometric prompts, permission controller dialogs, and `FLAG_SECURE` windows by platform security design.
