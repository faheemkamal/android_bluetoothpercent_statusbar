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
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

/** Shows the level: as the circle, or as a notification with a chip if that setting is on. */
final class BatteryNotification {

    private static final int ID = 1;
    private static final String CHANNEL = "battery";
    static final String SETTINGS = "settings";
    private static final String CHIP = "chip";

    /** Notification.EXTRA_REQUEST_PROMOTED_ONGOING, which is newer than the SDK used here. */
    private static final String REQUEST_CHIP = "android.requestPromotedOngoing";

    private BatteryNotification() {}

    /** Shows the lowest known level among the connected headphones, or nothing if there is none. */
    static void update(Context context, List<Headphone> connected) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        List<Headphone> known = new ArrayList<>(connected);
        known.removeIf(headphone -> headphone.level == Headphone.UNKNOWN);
        if (known.isEmpty()) {
            manager.cancel(ID);
            hideCircle(context);
            return;
        }
        known.sort(Comparator.comparingInt(headphone -> headphone.level));
        Headphone lowest = known.get(0);

        if (!isChipOn(context)) {
            manager.cancel(ID);
            Circle.show(context, lowest.level);
            if (Circle.isAllowed(context)) {
                KeepRunning.start(context);
            }
            return;
        }
        hideCircle(context);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
                .setContentTitle(lowest.describe(context))
                .setContentIntent(PendingIntent.getActivity(context, 0,
                        new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true);

        if (known.size() > 1) {
            StringJoiner others = new StringJoiner(", ");
            for (Headphone headphone : known.subList(1, known.size())) {
                others.add(headphone.describe(context));
            }
            builder.setContentText(others.toString());
        }

        if (manager.canPostPromotedNotifications()) {
            Bundle request = new Bundle();
            request.putBoolean(REQUEST_CHIP, true);
            builder.addExtras(request)
                    .setShortCriticalText(context.getString(R.string.percent, lowest.level))
                    .setSmallIcon(R.drawable.ic_headphones);
        } else { // Chips are turned off for this app in Settings.
            builder.setSmallIcon(numberIcon(context, lowest.level));
        }

        manager.createNotificationChannel(channel(context));
        manager.notify(ID, builder.build());
    }

    private static void hideCircle(Context context) {
        Circle.show(context, Headphone.UNKNOWN);
        KeepRunning.stop(context);
    }

    /** The notification that {@link KeepRunning} must have, though Android doesn't show it. */
    static Notification forService(Context context) {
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

    /** Draws the level as digits that fill the icon. A percent sign would be too small to read. */
    private static Icon numberIcon(Context context, int level) {
        int size = Math.round(48 * context.getResources().getDisplayMetrics().density);
        String digits = Integer.toString(level);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));

        // Measure at full size, then scale so the digits fit both ways.
        Rect bounds = new Rect();
        paint.setTextSize(size);
        paint.getTextBounds(digits, 0, digits.length(), bounds);
        float scale = Math.min(0.96f * size / bounds.width(), 0.8f * size / bounds.height());
        paint.setTextSize(size * scale);
        paint.getTextBounds(digits, 0, digits.length(), bounds);

        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawText(digits,
                size / 2f - bounds.exactCenterX(), size / 2f - bounds.exactCenterY(), paint);
        return Icon.createWithBitmap(bitmap);
    }
}
