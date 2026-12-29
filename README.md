# Headphone Battery

Shows the battery level of your Bluetooth headphones as a circle at the right of the Android status bar. The circle empties as the battery does.

- It works while the app is closed. Android wakes it when the level changes, so it doesn't run all the time.
- The circle adds nothing to your notifications.
- It can show **82%** in a chip beside the clock instead. Turn on **Show as a chip** in the app. The chip needs a notification.
- It has no ads and no internet permission.

Needs Android 16 or later.

## Install

1. On your phone, open the [latest release](https://github.com/faheemkamal/android_bluetoothpercent_statusbar/releases/latest) and download `headphone-battery.apk`.
2. Open the file. If Android asks, let your browser install apps.
3. Open **Headphone Battery**, tap **Allow access** and accept.
4. Tap **Open Accessibility** and turn on **Headphone battery circle**. If Android says the setting is restricted, open App info, tap the three dots, choose **Allow restricted settings** and try again.
5. Connect your headphones, then use **Circle position** in the app to move the circle clear of your other icons.

Each build is signed with a new key, so uninstall the old version before you install a newer one.

## Good to know

- Your headphones have to report their battery to Android. To check, connect only them and look at the wide Bluetooth tile in Quick Settings: it should show a percentage.
- Many headphones report in steps of 10%, so the circle can stay the same for a while.
- If several audio devices are connected, you see the lowest level.
- If you swipe the chip's notification away, it comes back the next time the level changes or the headphones reconnect.
- Android puts every notification icon on the left, so an accessibility service draws the circle. It asks for no events and no screen content, so it can't read your screen or what you type.
- The circle hides while the phone is sideways. It stays visible in full-screen apps held upright, because Android doesn't tell it that the status bar is hidden.
- If the chip is missing, go to **Settings > Notifications > Status bar** and check that notification icons aren't set to **None**.

## How it works

| File | What it does |
| --- | --- |
| `BatteryReceiver` | Android starts it when a battery level changes or a device disconnects. |
| `Headphone` | Finds the connected audio devices and reads their levels. |
| `BatteryNotification` | Chooses between the circle and the chip, and posts the chip's notification. |
| `CircleService` | Draws the circle over the status bar. |
| `MainActivity` | Asks for the permissions and holds the settings. |

`BluetoothDevice.getBatteryLevel()` and `isConnected()` are called by name because the public SDK doesn't list them. Android marks both as system APIs, which apps are allowed to call.

## Build

Every push to `main` builds the APK on GitHub and publishes it as a release. To build it yourself, open the folder in Android Studio.
