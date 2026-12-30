package io.github.faheemkamal.headphonebattery;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothClass.Device.Major;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.ParcelUuid;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A paired Bluetooth device: usually headphones, but any device can be switched on. */
@SuppressLint("MissingPermission") // findPaired() checks for the permission first.
final class Headphone {

    /** The level of a device that doesn't report its battery to Android. */
    static final int UNKNOWN = -1;

    private static final ParcelUuid LE_AUDIO =
            ParcelUuid.fromString("00001850-0000-1000-8000-00805f9b34fb");

    private static final List<ParcelUuid> AUDIO_SERVICES = Arrays.asList(
            ParcelUuid.fromString("0000110b-0000-1000-8000-00805f9b34fb"), // Stereo audio
            ParcelUuid.fromString("0000111e-0000-1000-8000-00805f9b34fb"), // Hands-free calls
            LE_AUDIO,
            ParcelUuid.fromString("0000fdf0-0000-1000-8000-00805f9b34fb")); // Hearing aids

    private static final int[] AUDIO_PROFILES = {
            BluetoothProfile.A2DP, BluetoothProfile.HEADSET,
            BluetoothProfile.HEARING_AID, BluetoothProfile.LE_AUDIO};

    final String address;
    final String name;
    final boolean connected;

    /** Whether this device is switched on in the app. */
    final boolean listed;

    /** 0 to 100, or {@link #UNKNOWN}. */
    final int level;

    private Headphone(Context context, BluetoothDevice device, boolean connected) {
        address = device.getAddress();
        name = nameOf(device);
        this.connected = connected;
        listed = DeviceList.contains(context, address, isAudio(device));
        level = connected ? levelOf(device) : UNKNOWN;
    }

    /** Lists the devices to show that are connected right now. */
    static List<Headphone> findConnected(Context context) {
        List<Headphone> found = findPaired(context);
        found.removeIf(headphone -> !headphone.connected || !headphone.listed);
        return found;
    }

    /** Lists every paired device by name. Empty without the Nearby devices permission. */
    static List<Headphone> findPaired(Context context) {
        List<Headphone> found = new ArrayList<>();
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null
                || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {
            return found;
        }
        Set<BluetoothDevice> paired = adapter.getBondedDevices();
        if (paired == null) {
            return found;
        }
        Set<BluetoothDevice> connected = connectedAmong(context, adapter, paired);
        for (BluetoothDevice device : paired) {
            found.add(new Headphone(context, device, connected.contains(device)));
        }
        found.sort(Comparator.comparing(headphone -> headphone.name, String.CASE_INSENSITIVE_ORDER));
        return found;
    }

    /** Android's own answer alone can be wrong for headphones. {@link Disconnected} says why. */
    private static Set<BluetoothDevice> connectedAmong(
            Context context, BluetoothAdapter adapter, Set<BluetoothDevice> paired) {
        boolean anyAudio = false;
        for (int profile : AUDIO_PROFILES) {
            anyAudio |=
                    adapter.getProfileConnectionState(profile) == BluetoothAdapter.STATE_CONNECTED;
        }
        Set<BluetoothDevice> connected = new HashSet<>();
        Set<BluetoothDevice> doubtful = new HashSet<>();
        boolean audioFound = false;
        for (BluetoothDevice device : paired) {
            boolean audio = isAudio(device);
            if (!Boolean.TRUE.equals(call(device, "isConnected")) || (audio && !anyAudio)) {
                continue;
            }
            if (Disconnected.contains(context, device.getAddress())) {
                doubtful.add(device);
            } else {
                connected.add(device);
                audioFound |= audio;
            }
        }
        // Audio is connected but every candidate is said to be gone, so a message was missed.
        for (BluetoothDevice device : doubtful) {
            if (!audioFound && isAudio(device)
                    && Disconnected.isOld(context, device.getAddress())) {
                Disconnected.forget(context, device.getAddress());
                connected.add(device);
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

    static boolean hasLeAudio(BluetoothDevice device) {
        ParcelUuid[] services = device.getUuids();
        return services != null && Arrays.asList(services).contains(LE_AUDIO);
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
