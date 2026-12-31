# Changelog

## v1.0.1-alpha (Vivo X200 Pro OriginOS Z-Order, Animation Smoothness & Positioning Fixes)
- **Above-Status-Bar Z-Order Auto-Switch**: `IslandAccessibilityService` now automatically enables `useAccessibilityBackend` and triggers live `IslandOverlayService` re-attachment to `TYPE_ACCESSIBILITY_OVERLAY` without restarting the service; Dashboard & Onboarding highlight one-tap overlap resolution.
- **Anti-Shake / 120Hz Animation Stability**: Eliminated redundant spring restarts and `WindowManager.updateViewLayout` relayout loops on unchanged display metrics or battery/network/timer ticks, locked overlay window `y = 0`, synced horizontal origin on layout commit, and attached update listeners cleanly across all 9 springs.
- **Status Bar Coverage & Native Icon Hiding**: Added `coverStatusBarDuringAlerts` and `coverStatusBarInIdle` full-width flush-top `#000000` modes, `IndicatorType.CLOCK`, `autoClearNativeNotificationOnShow`, 100% width slider bounds, and a direct Vivo Status Bar Settings shortcut.
- **Top Position Controls & Preview Polish**: Added dedicated **Top position (vertical offset)** & **Horizontal position** sliders with live preview reflection and fixed preview `FilterChip` label truncation using horizontal scroll.

## v1.0.0-alpha (Initial Complete Implementation)

### Core Overlay & Rendering
- Implemented `FluidIslandView` custom hardware-accelerated Canvas renderer with pure `#000000` default solid-black pill, stationary physical camera cutout exclusion zones, cached `StaticLayout`, and zero idle frame callbacks.
- Implemented `IslandAnimationEngine` using interruptible AndroidX `SpringAnimation` (`FloatValueHolder`) for width, height, corner radius, content alpha, and content scale.
- Implemented `IslandGestureHandler` and `IslandGestureClassifier` with touch slop, velocity tracking, continuous upward drag contraction, horizontal queue swipes, tap, double-tap, and long-press.
- Implemented `OverlayWindowController` supporting `TYPE_APPLICATION_OVERLAY`, optional `TYPE_ACCESSIBILITY_OVERLAY`, `WindowInsets` `DisplayCutout` detection, and tight bounding-box window synchronization.

### Notifications, State Engine & System Providers
- Implemented serialized `IslandStateEngine` managing `Idle`, `Compact`, `Expanded`, `LiveActivity`, `MultipleActivities`, and `Hidden` states.
- Implemented `IslandNotificationService` (`NotificationListenerService`), `NotificationParser` (`MessagingStyle`, `RemoteInput`, grapheme-safe truncation, OTP/banking detection), `NotificationFilter`, `NotificationDeduplicator`, `NotificationQueue`, and `NotificationActionHandler` + `InlineReplyActivity`.
- Implemented real system providers: `BatteryProvider`, `NetworkProvider`, `BluetoothProvider`, `MediaProvider`, `FlashlightProvider`, and `TimerProvider`.

### Settings UI, Persistence & Tests
- Implemented DataStore-backed `SettingsRepository` and schema-validated JSON `SettingsSerializer` (v1) with zero-permission SAF export/import and category/factory resets.
- Implemented Jetpack Compose Material 3 settings application with live Canvas preview, 9-step Guided Onboarding, Appearance, Positioning & Calibration, Reorderable System Indicators, Notifications & Per-App Rules, Animations, Gestures, Live Activities, Profiles & Visibility, and Privacy & Redacted Diagnostics.
- Added automated unit & Robolectric tests (`NotificationParserAndTruncationTest`, `NotificationQueueAndDeduplicatorTest`, `NotificationFilterAndPrivacyTest`, `IslandStateEngineTest`, `IslandGeometryAndGestureTest`, `SettingsSerializerAndMigrationTest`, `FluidIslandRobolectricTest`).
