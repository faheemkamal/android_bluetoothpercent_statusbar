package io.github.faheemkamal.headphonebattery;

import android.app.Notification;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

/**
 * Holds the notification while a device is connected. Without it, some phones close the app and
 * don't wake it for a disconnection, which leaves an old level on the screen. With it, the app keeps
 * running to notice, and Android removes the notification if the app is closed after all.
 */
public final class BatteryService extends Service {

    private static final String TAG = "HeadphoneBattery";
    private static final int CHECK_MILLIS = 60_000;

    /** The service that holds the notification now, or null. Only used on the main thread. */
    private static BatteryService running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final BatteryReceiver changes = new BatteryReceiver();
    private final Runnable check = this::check;
    private int lastStart;

    static void start(Context context) {
        if (running != null) {
            return;
        }
        try {
            context.startForegroundService(new Intent(context, BatteryService.class));
        } catch (IllegalStateException e) {
            // Not allowed from the background just now. The plain notification stays instead.
            Log.w(TAG, "Couldn't start the service", e);
        }
    }

    /** A start still on its way isn't stopped here: onStartCommand() finds nothing to show. */
    static void stop() {
        if (running != null) {
            running.finish();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter filter = new IntentFilter(BatteryReceiver.BATTERY_LEVEL_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        // Exported because these come from Android's Bluetooth app, not from the system itself.
        registerReceiver(changes, filter, Context.RECEIVER_EXPORTED);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        lastStart = startId;
        Notification notification =
                BatteryNotification.build(this, Headphone.findConnected(this));
        try {
            // Android requires this call after every start, even if there is nothing to show.
            startForeground(BatteryNotification.ID,
                    notification != null ? notification : BatteryNotification.empty(this),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (IllegalStateException | SecurityException e) {
            Log.w(TAG, "Couldn't keep the service running", e);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (notification == null) {
            finish();
            return START_NOT_STICKY;
        }
        running = this;
        handler.removeCallbacks(check);
        handler.postDelayed(check, CHECK_MILLIS);
        return START_STICKY;
    }

    /** In case a message from Android never came. */
    private void check() {
        BatteryNotification.updateIfChanged(this, Headphone.findConnected(this));
        if (running == this) {
            handler.postDelayed(check, CHECK_MILLIS);
        }
    }

    private void finish() {
        if (running == this) {
            running = null;
        }
        handler.removeCallbacks(check);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf(lastStart); // Does nothing if a newer start is on its way.
    }

    @Override
    public void onDestroy() {
        if (running == this) {
            running = null;
        }
        handler.removeCallbacks(check);
        unregisterReceiver(changes);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
