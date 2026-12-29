package io.github.faheemkamal.headphonebattery;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Draws the battery circle at the right of the status bar.
 *
 * <p>Android puts every notification icon on the left and only lets its own icons on the right, so
 * the circle is a small window over the status bar. An accessibility service may show one without
 * any notification, and Android keeps it running. This one asks for no events and can't read the
 * screen; see res/xml/circle_service.xml.
 */
public final class CircleService extends AccessibilityService {

    /** The distance from the right edge, in dp. */
    static final int DEFAULT_OFFSET = 110;

    private static final String OFFSET = "circle_offset";

    /** The running service, or null while it is turned off in Settings. */
    private static CircleService running;

    /** Told when the service turns on or off, so the open app can update. */
    private static Runnable listener;

    private Circle circle;

    static void setListener(Runnable onChange) {
        listener = onChange;
    }

    private static void setRunning(CircleService service) {
        running = service;
        if (listener != null) {
            listener.run();
        }
    }

    static boolean isRunning() {
        return running != null;
    }

    /** Shows this level, or no circle for {@link Headphone#UNKNOWN}. */
    static void show(int level) {
        if (running != null) {
            running.draw(level);
        }
    }

    static int offset(Context context) {
        return settings(context).getInt(OFFSET, DEFAULT_OFFSET);
    }

    static void setOffset(Context context, int dp) {
        settings(context).edit().putInt(OFFSET, dp).apply();
        if (running != null) {
            running.place();
        }
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences(BatteryNotification.SETTINGS, MODE_PRIVATE);
    }

    @Override
    protected void onServiceConnected() {
        setRunning(this);
        BatteryNotification.update(this, Headphone.findConnected(this));
    }

    @Override
    public void onDestroy() {
        draw(Headphone.UNKNOWN);
        setRunning(null);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        BatteryNotification.update(this, Headphone.findConnected(this));
        place(); // The status bar can have another height now.
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    private void draw(int level) {
        WindowManager windows = getSystemService(WindowManager.class);
        // Hidden while the phone is sideways, so that it doesn't sit on top of full-screen video.
        boolean sideways = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        if (level == Headphone.UNKNOWN || sideways) {
            if (circle != null) {
                windows.removeViewImmediate(circle);
                circle = null;
            }
            return;
        }
        if (circle == null) {
            circle = new Circle(this);
            windows.addView(circle, layout(windows));
        }
        circle.setLevel(level);
    }

    private void place() {
        if (circle != null) {
            WindowManager windows = getSystemService(WindowManager.class);
            WindowManager.LayoutParams now = (WindowManager.LayoutParams) circle.getLayoutParams();
            WindowManager.LayoutParams next = layout(windows);
            if (next.x != now.x || next.height != now.height) {
                windows.updateViewLayout(circle, next);
            }
        }
    }

    private WindowManager.LayoutParams layout(WindowManager windows) {
        float density = getResources().getDisplayMetrics().density;
        WindowManager.LayoutParams layout = new WindowManager.LayoutParams(
                Math.round(Circle.SIZE * density), statusBarHeight(windows),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.RIGHT;
        layout.x = Math.round(offset(this) * density);
        layout.setFitInsetsTypes(0);
        layout.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        layout.setTitle("Headphone battery circle");
        return layout;
    }

    /**
     * Works the height out as Android does, because the service can start before the status bar and
     * windows above the bar aren't told when it changes.
     */
    @SuppressLint({"DiscouragedApi", "InternalInsetResource"})
    private int statusBarHeight(WindowManager windows) {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int bar = id == 0 ? 0 : getResources().getDimensionPixelSize(id);
        int cutout = windows.getMaximumWindowMetrics().getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout()).top;
        return Math.max(bar, cutout);
    }

    /** A ring that empties as the battery does. */
    private static final class Circle extends View {

        static final int SIZE = 16;

        private final float density = getResources().getDisplayMetrics().density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int level;

        Circle(Context context) {
            super(context);
            paint.setStyle(Paint.Style.STROKE);
        }

        void setLevel(int level) {
            this.level = level;
            setContentDescription(getContext().getString(R.string.percent, level));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float radius = SIZE * density / 2 - 2.5f * density;
            float x = getWidth() / 2f;
            float y = getHeight() / 2f;
            // White with a black outline, because the status bar behind can be light or dark. The
            // empty part stays clear: any shade there looks like the full part on some background.
            drawArc(canvas, x, y, radius, Color.BLACK, 5, 8);
            drawArc(canvas, x, y, radius, Color.WHITE, 3, 0);
        }

        /** Draws the full part, clockwise from the top and longer by some degrees at each end. */
        private void drawArc(Canvas canvas, float x, float y, float radius,
                int color, float width, float extra) {
            paint.setColor(color);
            paint.setStrokeWidth(width * density);
            canvas.drawArc(x - radius, y - radius, x + radius, y + radius,
                    -90 - extra, Math.min(3.6f * level + 2 * extra, 360), false, paint);
        }
    }
}
