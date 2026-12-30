package io.github.faheemkamal.headphonebattery;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

/** The notification whose icon shows the battery level as a circle in the status bar. */
final class BatteryNotification {

    static final int ID = 1;
    private static final String CHANNEL = "battery";
    private static final String SETTINGS = "settings";
    private static final String CHIP = "chip";

    /** Notification.EXTRA_REQUEST_PROMOTED_ONGOING, which is newer than the SDK used here. */
    private static final String REQUEST_CHIP = "android.requestPromotedOngoing";

    /** What the notification said last, or null. */
    private static String shown;

    private BatteryNotification() {}

    /** Shows the lowest known level among the connected headphones, or nothing if there is none. */
    static void update(Context context, List<Headphone> connected) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        Notification notification = build(context, connected);
        shown = notification == null ? null : describe(notification);
        if (notification == null) {
            BatteryService.stop();
            manager.cancel(ID);
            return;
        }
        manager.notify(ID, notification);
        BatteryService.start(context);
    }

    /** Leaves the notification alone if it is right, so it doesn't return after a swipe. */
    static void updateIfChanged(Context context, List<Headphone> connected) {
        Notification notification = build(context, connected);
        if (notification == null || !describe(notification).equals(shown)) {
            update(context, connected);
        }
    }

    private static String describe(Notification notification) {
        return notification.extras.getString(Notification.EXTRA_TITLE)
                + "\n" + notification.extras.getString(Notification.EXTRA_TEXT);
    }

    /** The notification for these devices, or null if none has a known level. */
    static Notification build(Context context, List<Headphone> connected) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        List<Headphone> known = new ArrayList<>(connected);
        known.removeIf(headphone -> headphone.level == Headphone.UNKNOWN);
        if (known.isEmpty()) {
            return null;
        }
        known.sort(Comparator.comparingInt(headphone -> headphone.level));
        Headphone lowest = known.get(0);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
                .setContentTitle(lowest.describe(context))
                .setContentIntent(PendingIntent.getActivity(context, 0,
                        new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);

        if (known.size() > 1) {
            StringJoiner others = new StringJoiner(", ");
            for (Headphone headphone : known.subList(1, known.size())) {
                others.add(headphone.describe(context));
            }
            builder.setContentText(others.toString());
        }

        if (isChipOn(context) && manager.canPostPromotedNotifications()) {
            Bundle request = new Bundle();
            request.putBoolean(REQUEST_CHIP, true);
            builder.addExtras(request)
                    .setShortCriticalText(context.getString(R.string.percent, lowest.level))
                    .setSmallIcon(R.drawable.ic_headphones);
        } else {
            builder.setSmallIcon(circleIcon(context, lowest.level));
        }

        manager.createNotificationChannel(channel(context));
        return builder.build();
    }

    /** For a moment, when the service must show something but the devices have just gone. */
    static Notification empty(Context context) {
        context.getSystemService(NotificationManager.class)
                .createNotificationChannel(channel(context));
        return new Notification.Builder(context, CHANNEL)
                .setContentTitle(context.getString(R.string.app_name))
                .setSmallIcon(R.drawable.ic_headphones)
                .build();
    }

    static boolean isChipOn(Context context) {
        return settings(context).getBoolean(CHIP, false);
    }

    static void setChipOn(Context context, boolean on) {
        settings(context).edit().putBoolean(CHIP, on).apply();
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE);
    }

    /**
     * Makes no sound, but keeps the default importance: Android 17 leaves the icons of less
     * important notifications out of the status bar unless the user asks for all of them.
     */
    private static NotificationChannel channel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL,
                context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setShowBadge(false);
        return channel;
    }

    /**
     * Draws the level as a ring, clockwise from the top, that empties as the battery does. Android colors the
     * icon black or white to suit the status bar, and keeps the empty part fainter.
     */
    private static Icon circleIcon(Context context, int level) {
        int size = Math.round(48 * context.getResources().getDisplayMetrics().density);
        float stroke = 0.17f * size;
        float edge = 0.06f * size + stroke / 2;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(Color.WHITE);

        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float sweep = 3.6f * level;
        canvas.drawArc(edge, edge, size - edge, size - edge, -90, sweep, false, paint);
        paint.setAlpha(80);
        canvas.drawArc(edge, edge, size - edge, size - edge, -90 + sweep, 360 - sweep, false, paint);
        return Icon.createWithBitmap(bitmap);
    }
}
