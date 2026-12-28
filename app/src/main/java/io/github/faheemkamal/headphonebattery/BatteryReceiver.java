package io.github.faheemkamal.headphonebattery;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Android starts this when a battery level or connection changes, even if the app is closed. */
public final class BatteryReceiver extends BroadcastReceiver {

    /** BluetoothDevice.ACTION_BATTERY_LEVEL_CHANGED, which the public SDK doesn't list. */
    static final String BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (BATTERY_LEVEL_CHANGED.equals(action)
                || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            BatteryNotification.update(context, Headphone.findConnected(context));
        }
    }
}
