# ICF — iCAUR Custom Feature v4.8 Beta
Owner: GHD

Made as a courtesy for the iCAUR Community, from Oman to the World.
Contact: icaur@ss.om

Unofficial star-button customization for iCAUR V27. Beta software —
use at your own responsibility. Not affiliated with iCAUR/Chery. The
owner is not responsible for any damage, malfunction, accident, or
warranty issues resulting from its use. Test only while parked.

## What's new in v4.8 Beta
- Fixed the in-app update checker: the INTERNET permission was
  missing from the manifest, so "Check for updates" could never
  reach GitHub. Internet is used only for that GitHub release check;
  no other data is sent.

## Features
- Short / long (0.8s) / double press star actions, each assignable to:
  Open fuel flap, Headlight toggle Off/back, Auto Parking (APA),
  Steering wheel heater, Driver seat heater, Driver seat ventilation,
  Passenger window lock, Windshield defrost, Energy recovery
  Low/Custom toggle (both levels configurable), or Nothing.
- Block OEM star function: Counteract mode (undoes OEM action) or
  experimental Code 99 mode.
- Auto open fuel flap when shifting into Park (off by default).
- On-screen popup confirmation for every action.
- Car-friendly popup UI in OEM iCAUR style, two-column landscape,
  Dark / Light / Auto (follows device) appearance, English / Arabic
  (RTL) interface.
- Export / reset settings, live status chips, hidden-by-default log.
- In-app update checker (Automation > Check for updates).
- Starts on boot when service is enabled.

## Install
1. Install ICF.apk on the head unit (allow unknown apps if asked).
   Installing over an older ICF keeps your settings.
2. Open ICF, agree to the disclaimer.
3. Turn on Service enabled, pick your short/long/double actions.
4. Optional: grant "display over other apps" for action popups,
   and enable Block OEM > Counteract so only ICF acts.
