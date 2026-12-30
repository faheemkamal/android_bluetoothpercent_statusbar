package io.github.faheemkamal.headphonebattery;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The devices to show. Audio devices are on the list from the start and others are not. This only
 * remembers, by address, which ones were added or removed by hand.
 */
final class DeviceList {

    private DeviceList() {}

    static boolean contains(Context context, String address, boolean isAudio) {
        return choices(context).getBoolean(address, isAudio);
    }

    static void add(Context context, String address) {
        choices(context).edit().putBoolean(address, true).apply();
    }

    static void remove(Context context, String address) {
        choices(context).edit().putBoolean(address, false).apply();
    }

    private static SharedPreferences choices(Context context) {
        return context.getSharedPreferences("devices", Context.MODE_PRIVATE);
    }
}
