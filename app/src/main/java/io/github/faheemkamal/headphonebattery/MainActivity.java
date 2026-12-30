package io.github.faheemkamal.headphonebattery;

import android.Manifest;
import android.app.Activity;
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

    private final Runnable refresh = this::refresh;

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Disconnected.note(context, intent);
            refresh();
            status.removeCallbacks(refresh);
            status.postDelayed(refresh, BatteryReceiver.SETTLE_MILLIS);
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
        status.removeCallbacks(refresh);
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

    /** Lists every paired device, each with a switch to show it or not. */
    private void showDevices() {
        devices.removeAllViews();
        for (Headphone device : Headphone.findPaired(this)) {
            View row = getLayoutInflater().inflate(R.layout.device, devices, false);
            Switch name = row.findViewById(R.id.device_switch);
            name.setText(device.name);
            name.setChecked(device.listed);
            name.setOnCheckedChangeListener((view, on) -> {
                DeviceList.set(this, device.address, on);
                view.post(refresh); // Not right now, because this replaces the switch.
            });
            row.<TextView>findViewById(R.id.device_state).setText(
                    !device.connected ? getString(R.string.not_connected)
                    : device.level == Headphone.UNKNOWN ? getString(R.string.connected_without_level)
                    : getString(R.string.percent, device.level));
            devices.addView(row);
        }
        noDevices.setVisibility(devices.getChildCount() == 0 ? View.VISIBLE : View.GONE);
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
