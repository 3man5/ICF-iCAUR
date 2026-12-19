# Star Button Plus v1.1 (iCAR V27)

Package dev.icarv27.starplus, 21 KB
SHA-256 bbdb1d86c90fac72c075b9e4b4c37f270f91fa70f9b2b5435bbc0003d7860802
Untested on a car. No network, no bundled OEM code; talks to the car's
Landmark adapter service (com.landmark.adapter.service) via raw binder,
same protocol the OEM Settings app and dzaina iCarV27 use.

Features:
- Star (custom) steering-wheel button action pickers, separate for
  SHORT press and LONG press (hold >=800ms, fires while held, short
  suppressed): Nothing / Open fuel flap / Headlight toggle
  Off<->previous (default Auto). If long action is Nothing, short
  fires immediately on press-down with no delay.
  Listens to FUNCTION_CUSTOM_BUTTON_STS 41408 (callback + 200ms poll).
  Log shows button down/up with held duration and raw value, to verify
  how the car reports presses.
- Auto open fuel flap when car is put in Park (checkbox, default OFF):
  watches FUNCTION_CURRENT_GEAR 41302, fires only on transition into
  P (gear=4), after 800ms re-check still in P. Does not fire on service
  start if already in P.
- Fuel flap: FUNCTION_GASCAP_OPEN_REQ 41460=1, refused unless gear==P.
- Headlight: FUNCTION_HEADER_LAMP 40993, 0=Off 1=Position 2=Low 3=Auto.
- Test buttons for both, live state line, log with Share.
- Foreground service + boot start when "Service enabled" is checked.

Known issue to test: OEM executor also fires its selected option on star
press. Choose a harmless OEM option; hidden codes 2/3 may be no-ops.

## v2.0 ICF (2026-12-20)
User confirmed v1.1 working on car. Renamed ICF (iCAR Custom Feature),
new star icon, dark car-friendly UI in OEM Settings style (bg #0E0F11,
cards, amber #FFB626 accent), popup picker dialog + overlay popup on
action (SYSTEM_ALERT_WINDOW, Toast fallback).
Short/long pickers now include OEM functions: APA 42128 toggle
(experimental), steering wheel heater 41419 / driver seat heater
41055 / driver seat vent 41410 level cycle 0->3->2->1->0, passenger
window lock 40969 send-1 toggle (OEM switch COMPOSE_1_1_1_0 style),
windshield defrost 41616 toggle.
Block OEM toggle: sets setting_custom_wheel_key=99 (needs
WRITE_SETTINGS grant), saves/restores previous code, re-applies on
service start. WARNING: OEM Settings Car Body page may crash while
blocked (templist[99]); executor behaviour with 99 untested - if
SystemUI crashes, restore: adb shell settings put system
setting_custom_wheel_key 4
ICF.apk SHA-256 6bb59c051f2aa0c666293cadaca3bf4cf08f3db90c9ba9726378d8fefc9d2cbb

## v2.1 (2026-12-20)
User: Block OEM crashed app, want bigger car UX, fancier icon no
text, owner GHD. Likely crash: ACTION_MANAGE_WRITE_SETTINGS page
missing on car ROM. Fixes: all permission-page intents guarded with
ADB appops fallback dialog; apply/restore OEM wrapped in try/catch.
New block mode picker: Counteract (recommended) - tracks OEM fn
values with history, on star press restores pre-press value at
+0.8s/+2s (window lock re-toggles; respects ICF intended value if
same fn); Code 99 kept as experimental option. Bigger fonts/rows/
switches, new gradient star + steering wheel icon (no text),
"by GHD" header + Owner: GHD footer.
ICF.apk SHA-256 2b5202a043f2343bc52dd89e3b7b3b5238fbf4ec5108d382f72e15d157b8fd8d

## v2.2 (2026-12-20)
Double press added: third picker + test button. Second click within
450ms of first release fires double action and suppresses short;
single short waits 450ms only when a double action is set (no delay
otherwise). Long press cancels pending short/double.
SHA-256 2d2dc30753de26e048bc324d56326c97f763af41c5f526c7d98715c379715a2b

## v2.3-beta (2026-12-20)
Beta disclaimer: first-launch Agree/Exit dialog + permanent footer
disclaimer, owner GHD, use at own responsibility.

## v2.4-beta (2026-12-20)
Main UI is now a floating popup card (88% x 90%, rounded, dimmed
background, X close button, tap outside to close) instead of
full page. Translucent theme, excluded from recents.

## v3.0 release (2026-12-20)
Release build: beta wording removed (disclaimer kept), all popup
dialogs styled in ICF UI (amber Confirm/Agree pill, grey Cancel/Exit
pill, rounded card), Appearance Auto(device)/Dark/Light with user
picker + live switch on device uiMode change. RELEASE-NOTES.md.
SHA-256 50c547989825331c3a06072cba536a3005c3f21a16b6bcc1eeb903f7d51adf8e

## v3.1 audit fix (2026-12-20)
UI overlap fixed (switch scaling, dialog button bar overflow, header
crowding, value ellipsize). Full audit in AUDIT.md: IPC moved to
worker thread, cached status, binder death handling, lifecycle
cleanup, boot/notification hardening.
SHA-256 b98869d54f6dfce965022022d566e59f4fc2ff794f2f03341825a8394a7a2fcf

## v3.2 OEM UX (2026-12-20)
UI rebuilt to match ICarCarSettings resources (apktool): dialog bg
#E9EDF5 light / #293951 night, item tiles white70/white10 radius
22px, primary blue #008CFF/#1A75FF, Confirm=highlight blue,
Cancel=secondary, picker items name-left radio-right like
item_custom_wheel, switch rows switch-left name/desc-right like
view_switch_text, section titles level-4 style, OEM toast colors
for action popup.

## v3.3 (2026-12-20)
User photo showed picker dialog transparent over main UI (AlertDialog
panel bg not rendering on car ROM). All dialogs rebuilt as custom
opaque OEM cards: centered title, tile list, big Confirm (blue) /
Cancel (secondary) buttons 190x56dp, dimmed background.
SHA-256 3f2e4b19fe3ade16613ee739a38eb5e12cde2e701abdb82882d755fda8f0c066

## v3.4 (2026-12-20)
Enlarged to OEM scale (dp x1.45, text x1.5, switch 1.7x ~ OEM
94x50, dialog buttons ~305x90, popup 94%x94%). Dark mode darker:
BG #0B0C0E, dialog #16181D (OEM surface2 family).

## v3.5 (2026-12-20)
Energy recovery shortcut added to pickers: toggles Low (20) <->
Custom 100 on FUNCTION_VCU_RGN_LEV_FB 41001, saves
settings_energy_recovery_combined true/false,100 (OEM logic:
Low20/Med50/High80/Custom). Logs before/after values.

## v3.6 (2026-12-20)
Energy recovery custom level configurable 20-100 (slider + -/+ step
5, default 100); toggle Low<->Custom<value>. Log hidden by default,
Show log toggle in Automation.

## v3.7 (2026-12-20)
Energy recovery low level also configurable (0-100, default 20);
toggle Low<value> <-> Custom<value>. About popup (tap footer):
"Made as a courtesy for the iCAUR Community, from Oman to the
World. Owner: GHD, Contact: icaur@ss.om" with Contact mailto button.

## v3.8 (2026-12-20)
Interface audit fixes: pressed/focus tile states, About/Disclaimer
rows, permission status, test-off toast, Clear log, picker icons,
accessibility, haptics, dead code removal. See AUDIT.md.

## v3.9 (2026-12-20)
ON/OFF toggle colors + labels + row tint, green/red status dot,
UX audit update in AUDIT.md.

## v4.0 (2026-12-20)
Two-column landscape layout (left: header/status/star, right:
automation/test/log), live heat-level chips in Status (wheel/seat
heat, seat vent, defrost, window lock, regen), Export settings
(JSON share), Reset settings (confirm, restores OEM code, stops
service), Arabic UI option with RTL layout + translated labels and
action names, APA test confirmation dialog.
SHA-256 be1499ddf001e8dec2af7c9d0261c5a24f23c66b87221b0deab745203bf4baa1

## v4.1 (2026-12-20)
Renamed to iCAUR Custom Feature in-app; new logo: iCAR emblem on
black with gold star at right end; gold header badge; keep screen
on; UX/UI audit update.

## v4.2 (2026-12-20)
In-app update checker (Automation > Check for updates) using
GitHub releases of 3man5/ICF-iCAUR; INTERNET permission added for
this check only (no data sent except the GitHub API request).
Download opens the release APK in the browser.
SHA-256 7179069573b1fecb96a6ecfda5068bc4da999401511789197ca4a01157f0c2b9

## v4.3 (2026-12-20)
App icon: actual iCAUR V27 photo with gold star badge.
SHA-256 bcbb820fdbfc999558c4e949efd649fd38118ab880e78c2274e64f3cf18dd22e

## v4.4 (2026-12-20)
Asymmetrical logo: V27 photo, diagonal black wedge with gold edge,
ICF/V27 lettering, no star.

## v4.5 (2026-12-20)
Logo cleaned: no gold star, no circle. Header badge is ICF text.

## v4.6 (2026-12-20)
Logo: user-supplied yellow V27 front photo, asymmetrical diagonal
wedge, ICF/V27 lettering, no star, no circle.

## v4.7-beta (2026-12-20)
Beta label added to version.

## v4.8-beta (2026-12-20)
Fix: INTERNET permission was missing, update checker could never
work in v4.2-v4.7. Verified present in APK.
SHA-256 e582e63b0de6898a196de9c470f8cddca174a042067d96dd070cd4a93525505e

## v4.9-beta (2026-12-20)
Logo: user-supplied blue star on dark blue.

## v0.4.9-beta (2026-12-20)
Version renumbered to 0.4.9-beta.
