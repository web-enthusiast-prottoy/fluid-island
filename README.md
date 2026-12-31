# Fluid Island

A customizable, privacy-first, system-wide Dynamic Island application for Android 12+ built natively in Kotlin, Jetpack Compose (Material 3), custom Canvas rendering, AndroidX SpringAnimations, and `WindowManager`, optimized for the **Vivo X200 Pro (OriginOS)** without requiring root access.

## Key Features

- **Pure Solid-Black Morphing Surface (`#000000`)**: Single continuously morphing pill around the physical front camera cutout with no separate notification cards or fake camera lens drawing in the system overlay.
- **Idle System Indicators**: Real-time cellular signal bars, Wi-Fi connectivity, 4G/5G/5G+ network generation, VPN, Bluetooth, airplane mode, and approximate network speed on the left; real-time battery percentage, dynamic battery fill (green while charging, amber/red thresholds), and charging lightning bolt on the right. Fully reorderable across left and right zones.
- **Real Notification Engine**: Powered by `NotificationListenerService` with `MessagingStyle` extraction, grapheme-safe truncation (Bangla, emoji, RTL safe), per-app overrides, deduplication, priority queuing, sensitive/OTP/banking redaction, and `RemoteInput` inline replies via a separate focusable `InlineReplyActivity`.
- **Physics-Based Animation & Gestures**: Interruptible AndroidX `SpringAnimation` engine (`stiffness = 450`, `dampingRatio = 0.82` defaults), continuous upward drag dismissal, horizontal queue cycling, long-press quick actions, haptic feedback, and reduced-motion support.
- **Live Activities**: Media playback controls (`MediaSessionManager`), built-in countdown timer, flashlight (`CameraManager.TorchCallback`), Bluetooth device status, charging confirmation, and ongoing call/navigation/progress notification tracking with optional secondary bubble.
- **Zero Internet / Local-Only Privacy**: No `INTERNET` permission, no analytics, no ads, no cloud sync, no notification text in logs or JSON config backups.

## Build Instructions

1. Ensure JDK 17+ and Android SDK (compileSdk 37) are installed, or build inside Android Studio.
2. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run all JVM unit & Robolectric UI tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Output APK location:
   `app/build/outputs/apk/debug/app-debug.apk`

## Installation & Permission Setup

1. Install the APK on your device (`adb install app/build/outputs/apk/debug/app-debug.apk` or sideload via file manager).
2. Launch **Fluid Island** and follow the 9-step Guided Setup Wizard:
   - **Notification Access**: Grant notification listener permission. If Android 13+ blocks the toggle because the APK was sideloaded, open **App Info -> 3-dot menu (top right) -> Allow restricted settings**, then return and enable Notification Access.
   - **Overlay Permission**: Grant **Display over other apps** (`SYSTEM_ALERT_WINDOW`).
   - **Optional Runtime Permissions**: Grant Phone State (5G & cellular bars), Bluetooth Connect (headset name/battery), and Post Notifications (foreground service status).
3. **Vivo OriginOS Setup**:
   - **Native Origin Island**: Open *Settings -> Notifications & status bar -> Origin Island* to manage or disable duplicate native Origin Island alerts if desired.
   - **Background Persistence**: In Vivo *iManager / App Battery Settings*, enable **Autostart** and **Allow High Background Power Consumption** for Fluid Island so OriginOS does not terminate the overlay service.
   - **Duplicate Heads-Up Banners**: Optionally disable floating heads-up banners per app in Android Notification Settings while preserving notification shade entries and sound.

## Troubleshooting

- **Overlay does not appear around camera**: Verify *Display over other apps* is granted, check **Position & Calibration** to adjust `X/Y` offsets or switch between **Seamless**, **Coexistence**, and **Fallback** modes, or test the optional **Accessibility overlay backend** (`TYPE_ACCESSIBILITY_OVERLAY`, never reads screen content).
- **No cellular bars / 5G badge**: Grant *Phone* (`READ_PHONE_STATE`) permission in Android App Settings.
- **Notifications not arriving**: Ensure Notification Access is enabled, Do Not Disturb isn't suppressing alerts, and the app is not muted in **Notifications -> Per-App Rules**.
