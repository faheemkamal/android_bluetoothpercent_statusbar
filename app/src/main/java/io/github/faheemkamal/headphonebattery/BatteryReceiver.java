package io.github.faheemkamal.headphonebattery;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/** Android starts this when a battery level or connection changes, even if the app is closed. */
public final class BatteryReceiver extends BroadcastReceiver {

    /** BluetoothDevice.ACTION_BATTERY_LEVEL_CHANGED, which the public SDK doesn't list. */
    static final String BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";

    /** How long Android may take to finish a disconnection after announcing it. */
    static final int SETTLE_MILLIS = 3000;

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Disconnected.clear(context);
        } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                || BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
            Disconnected.note(context, intent);
        } else if (!BATTERY_LEVEL_CHANGED.equals(action)
                && !BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
            return;
        }
        BatteryNotification.update(context, Headphone.findConnected(context));

        if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
            // Look again once the disconnection is complete.
            PendingResult result = goAsync();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                BatteryNotification.update(context, Headphone.findConnected(context));
                if (result != null) {
                    result.finish();
                }
            }, SETTLE_MILLIS);
        }
    }
}
