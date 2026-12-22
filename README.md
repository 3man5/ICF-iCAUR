# ICF — iCAUR Custom Feature

Customize the steering wheel star button on the iCAUR V27.

**Latest version: v0.9.14 Beta**

Made as a courtesy for the iCAUR Community, from Oman to the World.
Owner: **GHD** · Contact: icaur@ss.om

## Features

- **Short press, long press, and double press** — each with its own action
- Open fuel flap
- Headlight toggle Off / back
- Auto Parking (APA)
- Steering wheel heater
- Driver seat heater and ventilation
- Passenger window lock
- Windshield defrost
- Energy recovery Low / Custom, with levels you choose
- Block the OEM star function — ICF only
- Auto open fuel flap when you shift to Park, or a modern movable 15-second prompt with a big Material fuel icon instead
- Top-left popup confirmation, following the app light/dark appearance
- Production-clean main screen: star actions + automation only, everything else behind the Settings gear
- Dark / Light / Auto appearance
- Selectable design: iCAUR, Tesla or Liquid Glass (solid animated backdrop), across the whole app, in Settings
- Arabic and English interface with RTL support
- Export and reset settings
- Built-in update checker

## Install

1. Download `ICF.apk` from the [latest release](https://github.com/3man5/ICF-iCAUR/releases/latest).
2. Install it on the car screen.
3. Open ICF, turn on **Service enabled**, and choose your star button actions.
4. Allow the popup overlay permission when asked, so action confirmations can show.

Installing a newer version over an older one keeps your settings.

## Permissions (ADB)

ICF asks for permissions on screen when you open it. If the car does not show the
grant pages, you can grant everything with ADB after installing ICF.

### Option 1 — from a computer (with `adb shell`)

```bash
adb shell appops set dev.icarv27.starplus SYSTEM_ALERT_WINDOW allow
adb shell appops set dev.icarv27.starplus WRITE_SETTINGS allow
adb shell appops set dev.icarv27.starplus REQUEST_INSTALL_PACKAGES allow
adb shell pm grant dev.icarv27.starplus android.permission.POST_NOTIFICATIONS
adb shell pm grant dev.icarv27.starplus android.permission.WRITE_EXTERNAL_STORAGE
adb shell appops set dev.icarv27.starplus USE_FULL_SCREEN_INTENT allow
adb shell dumpsys deviceidle whitelist +dev.icarv27.starplus
```

### Option 2 — in an ADB shell app (no prefix)

For apps that already run inside an ADB shell (the `adb shell` prefix is predefined),
paste the same commands without the prefix:

```bash
appops set dev.icarv27.starplus SYSTEM_ALERT_WINDOW allow
appops set dev.icarv27.starplus WRITE_SETTINGS allow
appops set dev.icarv27.starplus REQUEST_INSTALL_PACKAGES allow
pm grant dev.icarv27.starplus android.permission.POST_NOTIFICATIONS
pm grant dev.icarv27.starplus android.permission.WRITE_EXTERNAL_STORAGE
appops set dev.icarv27.starplus USE_FULL_SCREEN_INTENT allow
dumpsys deviceidle whitelist +dev.icarv27.starplus
```

What each one does:

- `SYSTEM_ALERT_WINDOW` — popup confirmations and the fuel flap prompt over other screens
- `WRITE_SETTINGS` — block the OEM star function
- `REQUEST_INSTALL_PACKAGES` — install updates from inside ICF
- `POST_NOTIFICATIONS` — notifications (Android 13 and newer)
- `WRITE_EXTERNAL_STORAGE` — save the update APK in Downloads (Android 9 and older; ICF also asks on screen when downloading an update)
- `USE_FULL_SCREEN_INTENT` — show popups from the background (Android 14 and newer)
- `deviceidle whitelist` — keep the ICF service running in the background

Ignore an "unknown permission" error for `POST_NOTIFICATIONS` or
`USE_FULL_SCREEN_INTENT` on older Android versions.

Verify the grants (add `adb shell` in front for Option 1):

```bash
appops get dev.icarv27.starplus
```

## Notes

- Beta software — use under your own responsibility.
- Unofficial app, not affiliated with iCAUR or Chery.
- Test all functions only while parked.
- The update checker is the only feature that uses the internet; it checks GitHub Releases for a newer version.

## Support

ICF is free and will stay free. If it helped you and you would like to say
thank you, you can support the work on Ko-fi — appreciated, never expected:

**☕ [ko-fi.com/ghdom](https://ko-fi.com/ghdom)**

## Feedback

Questions and feedback: **icaur@ss.om**

Thank you, iCAUR Community.
