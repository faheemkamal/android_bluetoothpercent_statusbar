package io.github.faheemkamal.headphonebattery;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The devices to show. Audio devices are switched on from the start and others are not. This only
 * remembers, by address, which ones were switched by hand.
 */
final class DeviceList {

    private DeviceList() {}

    static boolean contains(Context context, String address, boolean isAudio) {
        return choices(context).getBoolean(address, isAudio);
    }

    static void set(Context context, String address, boolean on) {
        choices(context).edit().putBoolean(address, on).apply();
    }

    private static SharedPreferences choices(Context context) {
        return context.getSharedPreferences("devices", Context.MODE_PRIVATE);
    }
}
