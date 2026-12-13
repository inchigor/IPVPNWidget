<div align="center">

# IP and VPN Widget

**No location permission. One job: show at a glance whether your VPN is connected.**

A tiny Android home-screen widget: public IP, country and city with flag,
VPN status, battery and last update time.

[![Release](https://img.shields.io/github/v/release/inchigor/IPVPNWidget)](https://github.com/inchigor/IPVPNWidget/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
![Android](https://img.shields.io/badge/Android-API%2026%2B-brightgreen)
![Java](https://img.shields.io/badge/Java-17-orange)

[Русский](README.ru.md)

</div>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/widget-home-en.png" width="270" alt="Widget on home screen"><br><sub>On the home screen</sub></td>
    <td align="center"><img src="docs/screenshots/settings-en.png" width="270" alt="Widget settings"><br><sub>Per-widget settings</sub></td>
  </tr>
</table>

## Features

- **VPN status first** - `VPN (Wi-Fi)`, `Wi-Fi`, `Mobile network`, `Ethernet` or `No network`, detected from the network transport, not guessed from the IP
- **Public IP** with country, flag and **localized city** (the GeoIP request goes out in your system language)
- **Battery** percentage and temperature, **last update time**, optional local IP
- Every line can be shown or hidden, separately for each widget instance
- **Background**: transparent, plate, or plate with frame, opacity slider 0-100%
- **Font size**: Small / Medium / Large / Huge - and text color white or black
- **Tap action**: refresh IP, open widget settings, or open Wi-Fi settings
- Starts at a compact 3x2 cells when placed; resizable afterwards
- English and Russian UI (more locales via standard Android strings)

> [!IMPORTANT]
> **No location permission.** The manifest declares only `INTERNET` and
> `ACCESS_NETWORK_STATE` - normal permissions granted at install time,
> with no runtime prompt and no privacy indicator.
>
> There is deliberately no SSID, BSSID or Wi-Fi channel: Android only
> hands those out with location (or Nearby Wi-Fi Devices) permission,
> which is exactly what this widget exists to avoid.

## How updates work

No polling timer for network/IP data:

- `NetworkCallback` while the app process is alive (VPN, Wi-Fi or mobile changes)
- a context-registered `CONNECTIVITY_ACTION` receiver - system broadcasts
  reach a cached process and are delivered when a frozen process thaws,
  so the widget refreshes right after a VPN toggle
- tap on the widget (if configured) forces a refresh
- `updatePeriodMillis` 30 minutes as a fallback (the system minimum)

If the whole app process is killed (not just frozen), nothing can fire
until the next tap or the 30-minute update. On Samsung, exclude the app
from battery optimization (Settings - Apps - IP and VPN - Battery -
Unrestricted) and it will not be frozen.

GeoIP lookups (`ipwho.is` in your system language, fallback
`api.db-ip.com`) are cached for 5 minutes with a minimum gap between
requests; a burst of connectivity events reuses the last result.

## Download

Grab the signed APK from [Releases](https://github.com/inchigor/IPVPNWidget/releases)
and sideload it, or build from source below.

## Build

Requirements: JDK 17 (the JBR bundled with Android Studio works) and
Android SDK with platform 37 installed.

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then long-press the home screen - Widgets - "IP and VPN".
(minSdk 26, targetSdk 36, compileSdk 37)

## License

MIT - see [LICENSE](LICENSE).
