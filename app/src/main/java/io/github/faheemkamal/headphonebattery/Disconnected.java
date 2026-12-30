package io.github.faheemkamal.headphonebattery;

import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * Remembers which devices Android said have disconnected. BluetoothDevice.isConnected() alone isn't
 * enough: it can still say yes just after that message, and it keeps saying yes while a low-energy
 * link stays open after the headphones' main connection has ended.
 */
final class Disconnected {

    private Disconnected() {}

    static boolean contains(Context context, String address) {
        return addresses(context).contains(address);
    }

    /** Whether the message is too old to be about a disconnection that is still going on. */
    static boolean isOld(Context context, String address) {
        long age = System.currentTimeMillis() - addresses(context).getLong(address, 0);
        return age < 0 || age > 10_000;
    }

    static void forget(Context context, String address) {
        addresses(context).edit().remove(address).apply();
    }

    /** Takes note of a connection message. Other messages change nothing. */
    static void note(Context context, Intent intent) {
        BluetoothDevice device =
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        int link = intent.getIntExtra(
                BluetoothDevice.EXTRA_TRANSPORT, BluetoothDevice.TRANSPORT_AUTO);
        if (device == null || link == BluetoothDevice.TRANSPORT_LE) {
            return;
        }
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(intent.getAction())) {
            forget(context, device.getAddress());
        } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(intent.getAction())
                && !Headphone.hasLeAudio(device)) { // LE Audio plays on without the main link.
            addresses(context).edit()
                    .putLong(device.getAddress(), System.currentTimeMillis()).apply();
        }
    }

    /** For when messages may have been missed, such as while the phone was off. */
    static void clear(Context context) {
        addresses(context).edit().clear().apply();
    }

    private static SharedPreferences addresses(Context context) {
        return context.getSharedPreferences("disconnected", Context.MODE_PRIVATE);
    }
}
