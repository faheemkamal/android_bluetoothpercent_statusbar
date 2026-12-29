package io.github.faheemkamal.headphonebattery;

import android.Manifest;
import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.util.Log;

/**
 * Stops Android from closing the app, and the circle with it, while headphones are connected.
 *
 * <p>Such a service must have a notification, but Android leaves it out of the notification shade
 * when the app has no notification permission. Only the chip asks for that one. If it was given,
 * this service stays off so that no notification appears.
 */
public final class KeepRunning extends Service {

    private static final String TAG = "HeadphoneBattery";
    private static final int ID = 2;

    static void start(Context context) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            stop(context);
            return;
        }
        try {
            context.startForegroundService(new Intent(context, KeepRunning.class));
        } catch (IllegalStateException e) {
            // Not allowed from the background until the circle shows. Circle then tries again.
            Log.w(TAG, "Couldn't start the service", e);
        }
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, KeepRunning.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = BatteryNotification.forService(this);
        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        if (intent == null) {
            // Android closed the app after all and has now restarted it, so draw the circle again.
            BatteryNotification.update(this, Headphone.findConnected(this));
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
