package io.github.faheemkamal.headphonebattery;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothClass.Device.Major;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.ParcelUuid;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** A connected Bluetooth audio device and its battery level. */
@SuppressLint("MissingPermission") // findConnected() checks for the permission first.
final class Headphone {

    /** The level of a device that doesn't report its battery to Android. */
    static final int UNKNOWN = -1;

    private static final List<ParcelUuid> AUDIO_SERVICES = Arrays.asList(
            ParcelUuid.fromString("0000110b-0000-1000-8000-00805f9b34fb"), // Stereo audio
            ParcelUuid.fromString("0000111e-0000-1000-8000-00805f9b34fb"), // Hands-free calls
            ParcelUuid.fromString("00001850-0000-1000-8000-00805f9b34fb"), // LE Audio
            ParcelUuid.fromString("0000fdf0-0000-1000-8000-00805f9b34fb")); // Hearing aids

    final String name;

    /** 0 to 100, or {@link #UNKNOWN}. */
    final int level;

    private Headphone(String name, int level) {
        this.name = name;
        this.level = level;
    }

    /** Lists the audio devices connected right now. Empty without the Nearby devices permission. */
    static List<Headphone> findConnected(Context context) {
        List<Headphone> connected = new ArrayList<>();
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null
                || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {
            return connected;
        }
        Set<BluetoothDevice> paired = adapter.getBondedDevices();
        if (paired == null) {
            return connected;
        }
        for (BluetoothDevice device : paired) {
            if (Boolean.TRUE.equals(call(device, "isConnected")) && isAudio(device)) {
                connected.add(new Headphone(nameOf(device), levelOf(device)));
            }
        }
        return connected;
    }

    /** For example "WH-1000XM5: 82%". */
    String describe(Context context) {
        return level == UNKNOWN
                ? context.getString(R.string.device_without_level, name)
                : context.getString(R.string.device_with_level, name, level);
    }

    /** True for headphones, earbuds, speakers and hearing aids, but not watches or keyboards. */
    private static boolean isAudio(BluetoothDevice device) {
        BluetoothClass deviceClass = device.getBluetoothClass();
        int type = deviceClass == null ? Major.UNCATEGORIZED : deviceClass.getMajorDeviceClass();
        if (type != Major.UNCATEGORIZED && type != Major.MISC) {
            return type == Major.AUDIO_VIDEO;
        }
        // Some LE earbuds and hearing aids state no type, so go by the services they offer.
        ParcelUuid[] services = device.getUuids();
        return services != null && !Collections.disjoint(Arrays.asList(services), AUDIO_SERVICES);
    }

    private static String nameOf(BluetoothDevice device) {
        String name = device.getAlias();
        return name == null || name.isEmpty() ? device.getAddress() : name;
    }

    private static int levelOf(BluetoothDevice device) {
        Object level = call(device, "getBatteryLevel");
        return level instanceof Integer percent && percent >= 0 ? percent : UNKNOWN;
    }

    /**
     * Calls a BluetoothDevice method by name. Android marks isConnected() and getBatteryLevel() as
     * system APIs: apps are allowed to call them, but the public SDK doesn't list them.
     */
    private static Object call(BluetoothDevice device, String method) {
        try {
            return BluetoothDevice.class.getMethod(method).invoke(device);
        } catch (ReflectiveOperationException e) {
            Log.w("HeadphoneBattery", "Couldn't call BluetoothDevice." + method, e);
            return null;
        }
    }
}
