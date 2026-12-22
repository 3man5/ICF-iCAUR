# ICF v3.1 audit (2026-12-20)

## UI overlap — root causes fixed
1. Switches scaled 1.65x: Android view scaling does not change layout
   bounds, so switches visually overlapped labels/rows. Now 1.2x with
   proper margin.
2. Dialog Confirm/Cancel buttons: 19sp + large padding/margins
   overflowed AlertDialog's fixed button bar and clipped/overlapped.
   Now 17sp, compact padding/margins.
3. Header badge + 37sp title + close button crowded/overlapped on
   narrower screens. Title 31sp, badge 23sp, shorter subtitle.
4. Action-row values could push the chevron off-screen: now
   single-line, ellipsized, max-width capped.
5. Picker rows 26sp -> 23sp; test buttons shortened (Test short /
   long / double) so three fit one row.

## Code audit fixes
- Threading: all vehicle IPC (200ms poll, actions, counteract) moved
  off the main thread to a dedicated worker HandlerThread. Popup and
  toasts stay on main. fireAction() re-posts to worker if called
  from UI/callback threads. Prevents UI jank/ANR if the vehicle
  service stalls.
- Status line no longer does 4 binder calls on the UI thread every
  1.5s; uses cached values refreshed by the poll loop.
- Service onDestroy cancels all pending work (long/double/counteract/
  auto-Park), removes overlay popup, quits worker thread.
- Bridge: vehicle binder is volatile + DeathRecipient clears it if
  the vehicle service dies; unlink on stop.
- Block switch: programmatic setChecked no longer re-triggers its
  own listener (recursion / double restore).
- UI refresh timer runs only while the popup is resumed.
- BootReceiver validates the intent action and guards
  startForegroundService against background-start restrictions.
- Notification is ongoing and tapping it opens ICF.
- Activity launchMode singleTop (no stacked popup copies).
- Log text is selectable for copying.

## Checked, OK
- No network permission, no analytics, no bundled OEM code.
- Permissions minimal: foreground service, boot, write-settings
  (only for Code 99 block), overlay (only for action popup).
- Fuel flap refuses unless gear = P; auto-Park off by default and
  only on transition into P; disclaimer gate on first launch.
- APK signed, zipaligned, versionCode 9 / 3.1.

## Known limits (by design / needs car test)
- APA toggle values (42128) and window-lock toggle semantics are
  inferred from OEM code; verify on car via log.
- Code 99 block remains experimental; Counteract is recommended.
- Strings are English-only; layout is programmatic (no RTL mirroring
  audit yet).

## v3.8 interface audit (2026-12-20)
Missing / fixed:
- No pressed/focus feedback on tiles: added StateListDrawable
  pressed+focused states, rows focusable (rotary/DPAD friendly).
- About only via small footer tap: added About + Disclaimer rows.
- Disclaimer could not be re-read: Disclaimer row reopens it.
- Permission state invisible: Status now shows overlay +
  modify-settings granted/not granted.
- Test buttons failed silently when service off: now toast prompt.
- Log had Share but no Clear: added Clear log.
- Picker items had no icons: added per-action icons.
- Close button accessibility: contentDescription + focusable.
- Haptic feedback on row taps.
- Dead code removed (unused styleDialog, duplicate disclaimer).
Remaining / future:
- Two-column landscape layout to reduce scrolling on wide screens.
- Live state chips for seat/wheel heat levels in Status.
- Reset-all-settings and config export/import.
- Arabic/RTL localization.
- Confirmation before APA test (safety).

## v3.9 UX audit (2026-12-20)
- Toggle ON/OFF color: ON track OEM blue + white thumb + "ON" label,
  OFF track muted grey-red + "OFF" label, disabled faded. Whole row
  tints blue with blue outline when ON, plain tile when OFF, so state
  is readable at a glance / peripheral vision while driving.
- Status dot: green when service running, red when off.
- Contrast: ON blue on dark/light both >3:1 for large UI; OFF label
  + position + row tint give redundant (non-color-only) state cues.
- Touch targets: switch rows 72dp+ scaled, dialog buttons 62dp+,
  picker rows 60dp+ — above 48dp minimum.
- Feedback: pressed/focus states, haptics, popup confirmation,
  toasts for blocked actions.
Remaining: two-column landscape, live heat-level chips,
reset/export, Arabic/RTL, APA test confirmation.

## v4.1 UX/UI audit (2026-12-20)
- Renamed in-app: iCAUR Custom Feature (header, About, notification,
  disclaimer affiliation line).
- New logo: OEM iCAR emblem (white) on black background, gold star
  at right end; all launcher densities regenerated.
- Header star badge gold to match logo.
- Screen stays on while ICF popup open (car configuration use).
- Checked: hierarchy (title > section > row > value), consistent
  11dp radius, OEM blue primary, ON/OFF redundant cues, 48dp+
  targets, pressed/focus states, RTL mirroring, dark/light contrast,
  dialog Confirm/Cancel OEM order, destructive Reset/APA confirm.
Remaining: import settings (export only), per-action icons in main
rows, in-app update check.

## v0.5.1 popup audit (2026-12-20)
Root cause: both popups depended on SYSTEM_ALERT_WINDOW overlay
permission, which is not granted on the car; toast fallback from a
background service is suppressed on modern Android/car ROMs, so
neither fuel prompt nor state-change messages appeared.
Fix: three layers — overlay when granted, otherwise a dedicated
PopupActivity (banner for state changes, square movable 15s fuel
prompt) launched directly plus a full-screen-intent notification.
Added USE_FULL_SCREEN_INTENT + POST_NOTIFICATIONS. Log records
which path was used.

## Camera overlay audit (2026-12-22, v0.9.20)
- Drag conflict: after first double-tap (zoom), drag panned the feed so the
  overlay could not be moved. Fixed: drag pans only while editing (config
  not saved); after double-tap save, drag moves the overlay.
- Restored saved zoom reopened in edit mode (drag panned, double-tap saved
  again). Fixed: restored zoom counts as saved config.
- Flip tap did not mark config unsaved or reset auto-hide. Fixed.
- Checked: buttons/hint auto-hide 3.5s, reappear on touch, flip only in
  zoom/edit mode; maximize saves/restores geometry; camera released on
  close; CAMERA permission grant resumes picker/overlay; selection saves
  on tap; panoramic rows on main page.
- Still unconfirmed on car: panoramic signal 42108 values, exposed camera
  IDs, main page fit with panoramic card.

## Camera overlay audit (2026-12-22 evening, v0.9.22)
- Unsaved zoom/pan/flip was auto-persisted on every touch-up, pinch end
  and flip tap, so closing without double-tap save still kept the edit
  and reopened as saved config. Fixed: edits persist only on double-tap
  save; an explicit third-double-tap reset persists the cleared view
  (including flip, whose button hides at 1x).
- Overlay could be dragged/resized fully off-screen, leaving its close
  button unreachable, and that geometry was restored on reopen. Fixed:
  geometry is clamped on show, drag/resize and un-maximize so at least
  72dp stays on screen and size never exceeds the screen.
