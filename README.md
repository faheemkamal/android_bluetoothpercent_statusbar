# Headphone Battery

Shows the battery level of your Bluetooth headphones as a circle at the left of the Android status bar, with your other notification icons. The circle empties as the battery does.

- It works while the app is closed. Android starts it when a device connects, and it stops when the last one disconnects.
- You choose which Bluetooth devices count, under **Devices to show** in the app.
- It can show **82%** in a chip beside the clock instead. Turn on **Show as a chip** in the app.
- It has no ads and no internet permission.

Needs Android 16 or later.

## Install

1. On your phone, open the [latest release](https://github.com/faheemkamal/android_bluetoothpercent_statusbar/releases/latest) and download `headphone-battery.apk`.
2. Open the file. If Android asks, let your browser install apps.
3. Open **Headphone Battery**, tap **Allow access** and accept both permissions.
4. Connect your headphones.

Each build is signed with a new key, so uninstall the old version before you install a newer one.

## Good to know

- Your headphones have to report their battery to Android. To check, connect only them and look at the wide Bluetooth tile in Quick Settings: it should show a percentage.
- Many headphones report in steps of 10%, so the circle can stay the same for a while.
- Every paired device has a switch in the app. Headphones and speakers start switched on, and others, such as a mouse, start switched off.
- If several of those devices are connected, the status bar shows the lowest level and the notification lists them all.
- If you swipe the notification away, it comes back the next time the level changes or the headphones reconnect.
- If the circle is missing, go to **Settings > Notifications > Status bar** and check that notification icons aren't set to **None**.

## How it works

| File | What it does |
| --- | --- |
| `BatteryReceiver` | Android starts it when a battery level changes or a device connects or disconnects. |
| `BatteryService` | Keeps the app running while a device is connected, so the icon goes away afterwards. |
| `Headphone` | Finds the paired devices and reads their levels. |
| `Disconnected` | Remembers which devices Android said have disconnected. |
| `DeviceList` | Remembers which devices you switched on or off. |
| `BatteryNotification` | Draws the circle and posts it as the notification's icon. |
| `MainActivity` | Asks for the permissions and holds the settings. |

`BluetoothDevice.getBatteryLevel()` and `isConnected()` are called by name because the public SDK doesn't list them. Android marks both as system APIs, which apps are allowed to call.

## Build

Every push to `main` builds the APK on GitHub and publishes it as a release. To build it yourself, open the folder in Android Studio.
