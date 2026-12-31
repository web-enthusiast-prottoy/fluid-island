# Device Compatibility & Vivo X200 Pro (OriginOS) Checklist

**Target Device:** Vivo X200 Pro (OriginOS / Android 14–16)  
**Root Required:** No

## Compatibility Modes

Fluid Island provides three explicit placement strategies under **Position & Calibration**:

1. **Seamless Mode (Target Default)**: Centers the island directly over the physical hole-punch camera cutout using `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` and renders cellular, Wi-Fi, network type, and battery indicators inside the pill. Native OriginOS status icons should be managed via Vivo Settings if they collide.
2. **Coexistence Mode**: Keeps the island centered on the camera while allowing users to selectively disable duplicate left/right indicators in **System Indicators** so Vivo's native status bar elements remain legible.
3. **Fallback Mode**: Positions the island immediately below the measured status bar height if a specific firmware update restricts camera-level `TYPE_APPLICATION_OVERLAY` placement.

## Known OriginOS Considerations

- **Overlay vs. System UI Z-Order**: On standard Android without root, `TYPE_APPLICATION_OVERLAY` windows can be placed into the cutout area with `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, though System UI elements (status icons, notification shade, lock screen) may render above or beside the overlay depending on firmware policy. An optional `TYPE_ACCESSIBILITY_OVERLAY` backend (`IslandAccessibilityService`, with `canRetrieveWindowContent="false"`) is included for testing if `TYPE_APPLICATION_OVERLAY` is clipped by the status bar.
- **Background Power Management**: OriginOS aggressively restricts background services unless **Autostart** and **Allow High Background Power Consumption** are enabled in Vivo Settings.
- **Sideloaded Restricted Settings (Android 13+)**: Notification Access and Accessibility toggles may appear grayed out until enabled via *App Info -> 3-dot menu -> Allow restricted settings*.

## Physical Device Verification Checklist

Complete these checks on the physical Vivo X200 Pro before marking hardware compatibility verified:

- [ ] **Camera Alignment**: Verify idle pill (`210dp x 34dp`) centers cleanly over the physical hole-punch lens in portrait mode on Home screen, Settings, Chrome, and messaging apps.
- [ ] **Cutout Clearance**: Confirm left indicators (`cellular`, `Wi-Fi`, `5G`) and right indicators (`battery %`, `battery icon`, `⚡`) never touch the camera lens.
- [ ] **Touch & Shade Pass-Through**: Verify swiping down the status bar / notification shade outside the pill works normally and underlying app taps near the top bar are never blocked.
- [ ] **Real Messaging Flow**: Receive real WhatsApp and Messenger notifications; verify compact arrival (icon + sender left, short message right, no app name), tap to expand downward, inline `Reply` via `RemoteInput`, and swipe up to restore idle.
- [ ] **Origin Island Coexistence**: Check for visual collision with Vivo's native Origin Island and confirm whether Seamless or Coexistence mode is preferred.
- [ ] **120 Hz Motion & Drag Dismissal**: Verify smooth spring transitions at 120 Hz and continuous upward finger tracking without jank.
- [ ] **Screen Off / Lock / Rotation**: Confirm locking hides sensitive previews, screen-off stops frame callbacks, and landscape hides or repositions per settings.
- [ ] **24-Hour Battery & Stability**: Compare matched 24-hour battery consumption and verify overnight background survival with Vivo Autostart enabled.
