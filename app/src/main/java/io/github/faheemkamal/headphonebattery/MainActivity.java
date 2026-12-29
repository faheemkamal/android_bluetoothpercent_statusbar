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
import android.view.WindowInsets;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;
import java.util.StringJoiner;

/** Asks for the permissions, shows the current levels and holds the settings. */
public final class MainActivity extends Activity {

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
    private View circleSetup;
    private View circlePosition;
    private View chipHelp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        detail = findViewById(R.id.detail);
        allow = findViewById(R.id.allow);
        options = findViewById(R.id.options);
        unused = findViewById(R.id.unused);
        keepClearOfSystemBars(findViewById(R.id.content));

        circleSetup = findViewById(R.id.circle_setup);
        circlePosition = findViewById(R.id.circle_position);
        chipHelp = findViewById(R.id.chip_help);

        allow.setOnClickListener(view -> requestPermissions(neededPermissions(), 0));
        findViewById(R.id.open_app_info).setOnClickListener(view -> openAppInfo());
        findViewById(R.id.circle_app_info).setOnClickListener(view -> openAppInfo());
        findViewById(R.id.circle_turn_on).setOnClickListener(view ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        setUpSlider(findViewById(R.id.circle_slider));

        Switch chip = findViewById(R.id.chip);
        chip.setChecked(BatteryNotification.isChipOn(this));
        chip.setOnCheckedChangeListener((view, on) -> {
            BatteryNotification.setChipOn(this, on);
            refresh();
            if (!hasPermissions()) {
                requestPermissions(neededPermissions(), 0);
            }
        });
    }

    /** Spans the screen, so the circle sits roughly above the slider's thumb. */
    private void setUpSlider(SeekBar slider) {
        int max = getResources().getConfiguration().screenWidthDp;
        slider.setMax(max);
        slider.setProgress(max - CircleService.offset(this));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    CircleService.setOffset(MainActivity.this, max - progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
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
        CircleService.setListener(this::refresh);
        refresh();
    }

    @Override
    protected void onStop() {
        CircleService.setListener(null);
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

        boolean allowed = hasPermissions();
        allow.setVisibility(allowed ? View.GONE : View.VISIBLE);
        options.setVisibility(
                isGranted(Manifest.permission.BLUETOOTH_CONNECT) ? View.VISIBLE : View.GONE);
        boolean chip = BatteryNotification.isChipOn(this);
        boolean circle = CircleService.isRunning();
        circleSetup.setVisibility(!chip && !circle ? View.VISIBLE : View.GONE);
        circlePosition.setVisibility(!chip && circle ? View.VISIBLE : View.GONE);
        chipHelp.setVisibility(chip ? View.VISIBLE : View.GONE);
        unused.setVisibility(
                getPackageManager().isAutoRevokeWhitelisted() ? View.GONE : View.VISIBLE);

        if (!allowed) {
            status.setText(R.string.permissions_needed);
            detail.setText(BatteryNotification.isChipOn(this)
                    ? R.string.permissions_needed_chip_detail
                    : R.string.permissions_needed_detail);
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
            detail.setText(!anyLevel ? R.string.no_level_detail
                    : chip || circle ? R.string.level_shown_detail : R.string.circle_off_detail);
        }
    }

    /** The circle needs no notification, so only the chip asks for that permission. */
    private String[] neededPermissions() {
        return BatteryNotification.isChipOn(this)
                ? new String[] {Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.POST_NOTIFICATIONS}
                : new String[] {Manifest.permission.BLUETOOTH_CONNECT};
    }

    private boolean isGranted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasPermissions() {
        for (String permission : neededPermissions()) {
            if (!isGranted(permission)) {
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
