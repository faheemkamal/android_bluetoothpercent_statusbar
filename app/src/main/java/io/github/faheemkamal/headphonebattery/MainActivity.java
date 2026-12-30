package io.github.faheemkamal.headphonebattery;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;
import java.util.StringJoiner;

/** Asks for the two permissions, shows the current levels and holds the settings. */
public final class MainActivity extends Activity {

    private static final String[] PERMISSIONS = {
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.POST_NOTIFICATIONS,
    };

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    private TextView status;
    private TextView detail;
    private View allow;
    private View options;
    private View unused;
    private ViewGroup devices;
    private View noDevices;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        detail = findViewById(R.id.detail);
        allow = findViewById(R.id.allow);
        options = findViewById(R.id.options);
        unused = findViewById(R.id.unused);
        devices = findViewById(R.id.devices);
        noDevices = findViewById(R.id.no_devices);
        keepClearOfSystemBars(findViewById(R.id.content));

        allow.setOnClickListener(view -> requestPermissions(PERMISSIONS, 0));
        findViewById(R.id.open_app_info).setOnClickListener(view -> openAppInfo());

        findViewById(R.id.add_device).setOnClickListener(view -> chooseDevice());

        Switch chip = findViewById(R.id.chip);
        chip.setChecked(BatteryNotification.isChipOn(this));
        chip.setOnCheckedChangeListener((view, on) -> {
            BatteryNotification.setChipOn(this, on);
            refresh();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(BatteryReceiver.BATTERY_LEVEL_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        // Exported because these come from Android's Bluetooth app, not from the system itself.
        registerReceiver(changes, filter, Context.RECEIVER_EXPORTED);
        refresh();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(changes);
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        refresh();
        for (int i = 0; i < results.length; i++) {
            // After two refusals Android stops asking, and only App info can turn it back on.
            if (results[i] != PackageManager.PERMISSION_GRANTED
                    && !shouldShowRequestPermissionRationale(permissions[i])) {
                openAppInfo();
                return;
            }
        }
    }

    private void refresh() {
        List<Headphone> connected = Headphone.findConnected(this);
        BatteryNotification.update(this, connected);

        showDevices();

        boolean allowed = hasPermissions();
        allow.setVisibility(allowed ? View.GONE : View.VISIBLE);
        options.setVisibility(allowed ? View.VISIBLE : View.GONE);
        unused.setVisibility(
                getPackageManager().isAutoRevokeWhitelisted() ? View.GONE : View.VISIBLE);

        if (!allowed) {
            status.setText(R.string.permissions_needed);
            detail.setText(R.string.permissions_needed_detail);
        } else if (connected.isEmpty()) {
            status.setText(R.string.none_connected);
            detail.setText(R.string.none_connected_detail);
        } else {
            StringJoiner lines = new StringJoiner("\n");
            boolean anyLevel = false;
            for (Headphone headphone : connected) {
                lines.add(headphone.describe(this));
                anyLevel |= headphone.level != Headphone.UNKNOWN;
            }
            status.setText(lines.toString());
            detail.setText(anyLevel ? R.string.level_shown_detail : R.string.no_level_detail);
        }
    }

    /** Fills the list of devices to show, each with a button to remove it. */
    private void showDevices() {
        devices.removeAllViews();
        for (Headphone device : Headphone.findPaired(this)) {
            if (!device.listed) {
                continue;
            }
            View row = getLayoutInflater().inflate(R.layout.device, devices, false);
            row.<TextView>findViewById(R.id.device_name).setText(device.name);
            row.<TextView>findViewById(R.id.device_state).setText(
                    !device.connected ? getString(R.string.not_connected)
                    : device.level == Headphone.UNKNOWN ? getString(R.string.connected_without_level)
                    : getString(R.string.percent, device.level));
            View remove = row.findViewById(R.id.device_remove);
            remove.setContentDescription(getString(R.string.remove_device, device.name));
            remove.setOnClickListener(view -> {
                DeviceList.remove(this, device.address);
                refresh();
            });
            devices.addView(row);
        }
        noDevices.setVisibility(devices.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    /** Offers the paired devices that aren't on the list. */
    private void chooseDevice() {
        List<Headphone> others = Headphone.findPaired(this);
        others.removeIf(device -> device.listed);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.add_device)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.pair_new, (view, which) ->
                        startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        if (others.isEmpty()) {
            dialog.setMessage(R.string.none_to_add);
        } else {
            String[] names = others.stream().map(device -> device.name).toArray(String[]::new);
            dialog.setItems(names, (view, which) -> {
                DeviceList.add(this, others.get(which).address);
                refresh();
            });
        }
        dialog.show();
    }

    private boolean hasPermissions() {
        for (String permission : PERMISSIONS) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void openAppInfo() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    /** Apps draw behind the status and navigation bars, so pad the content by their size. */
    private static void keepClearOfSystemBars(View content) {
        int margin = content.getPaddingLeft();
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(margin + bars.left, margin + bars.top,
                    margin + bars.right, margin + bars.bottom);
            return insets;
        });
    }
}
