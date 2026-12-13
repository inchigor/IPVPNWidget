# IP and VPN Widget

English | [Русский](README.ru.md)

> **No location permission. One job: show at a glance whether your VPN is connected.**

A small Android home-screen widget that shows your public IP, country
with flag and city, and whether a VPN is connected. It is a minimal
replacement for IP Widget (`de.dieterthiess.ipwidget`) for the simple
job: "see my external IP and tell if the VPN is actually on".

## Features

Every line can be turned on and off per widget instance, in the
settings screen that opens when you place the widget (and from the
app icon):

1. Status: `VPN (Wi-Fi)`, `Wi-Fi`, `Mobile network`, `Ethernet` or `No network`
2. Public IP, e.g. `146.70.196.214`
3. Country with flag emoji and city, e.g. `Hungary, Budapest` with flag.
   Flag and city can be disabled independently
4. Local IP (off by default)
5. Battery percentage and temperature
6. Last update time (HH:MM), so you can see the widget is fresh

Look and behaviour settings:

- Font size: Small / Medium / Large / Huge (0.8x-1.5x)
- Background: transparent (text only), plate, or plate with frame,
  with an opacity slider (0-100%)
- Text color: white or black
- Tap action: refresh IP, open widget settings, or open Wi-Fi settings
- Initial widget size on placement is 3x2 cells; it can be resized

## No location permission

The manifest declares only two normal permissions: `INTERNET` and
`ACCESS_NETWORK_STATE`. Both are granted at install time without any
runtime prompt, and neither triggers the privacy indicator on Samsung.

There is deliberately no SSID, BSSID or Wi-Fi channel: Android only
hands those out with location (or Nearby Wi-Fi Devices) permission,
which is the one permission this app exists to avoid. VPN state comes
from the `TRANSPORT_VPN` transport in `NetworkCapabilities`, public
IP and country/city from a single GeoIP lookup
(`ipwho.is` requested in your system language, so the city name is
localized too; fallback `api.db-ip.com`, which always answers in English).

## How updates work

No polling timer for network/IP data:

- `NetworkCallback` while the app process is alive (VPN, Wi-Fi or
  mobile changes)
- a context-registered `CONNECTIVITY_ACTION` receiver - system
  broadcasts reach a cached app process and are delivered when a
  frozen process thaws; widget then refreshes immediately
- tap on the widget (if configured) forces a refresh
- `updatePeriodMillis` 30 minutes as a fallback (the system minimum)

If the whole app process is killed (not just frozen), no mechanism
can fire until the next tap or the 30-minute update. On Samsung this
is handled by excluding the app from battery optimization
(Settings - Apps - IP and VPN - Battery - Unrestricted).

GeoIP lookups are cached for 5 minutes with a 15-second minimum gap;
a burst of connectivity events within 8 seconds reuses the last
result instead of hammering the service.

## Build

Requirements: JDK 17 (the JBR bundled with Android Studio works),
Android SDK with platform 37 installed.

    ./gradlew :app:assembleDebug

APK: `app/build/outputs/apk/debug/app-debug.apk`
(minSdk 26, targetSdk 36, compileSdk 37)

Install on a connected device:

    adb install -r app/build/outputs/apk/debug/app-debug.apk

Then long-press the home screen - Widgets - "IP and VPN".

## License

MIT - see [LICENSE](LICENSE).
