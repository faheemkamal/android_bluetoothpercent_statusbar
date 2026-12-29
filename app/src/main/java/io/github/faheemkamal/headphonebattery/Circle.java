package io.github.faheemkamal.headphonebattery;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;

/**
 * The battery circle at the right of the status bar: a ring that empties as the battery does.
 *
 * <p>Android puts every notification icon on the left and only lets its own icons on the right, so
 * the circle is a small window behind the status bar, which is see-through. It needs the "Display
 * over other apps" permission.
 */
@SuppressLint("ViewConstructor") // Only created here, never from a layout file.
final class Circle extends View {

    /** The distance from the right edge, in dp. */
    static final int DEFAULT_OFFSET = 118;

    private static final String OFFSET = "circle_offset";
    private static final int SIZE = 16;

    /** The circle on the screen now, or null. */
    @SuppressLint("StaticFieldLeak") // Holds a context made for this window, not an activity.
    private static Circle shown;

    private final WindowManager windows;
    private final float density = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int level;
    private boolean barVisible = true;

    static boolean isAllowed(Context context) {
        return Settings.canDrawOverlays(context);
    }

    /** Shows this level, or no circle for {@link Headphone#UNKNOWN}. */
    static void show(Context context, int level) {
        if (shown != null && (level == Headphone.UNKNOWN || !isAllowed(context))) {
            shown.windows.removeViewImmediate(shown);
            shown = null;
        }
        if (level == Headphone.UNKNOWN || !isAllowed(context)) {
            return;
        }
        if (shown == null) {
            Display display = context.getSystemService(DisplayManager.class)
                    .getDisplay(Display.DEFAULT_DISPLAY);
            Circle circle = new Circle(context.getApplicationContext().createWindowContext(
                    display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null));
            circle.windows.addView(circle, circle.layout());
            shown = circle;
            // From the background, Android only allows the service once the circle can be seen.
            circle.postDelayed(() -> KeepRunning.start(circle.getContext()), 2000);
        }
        shown.level = level;
        shown.setContentDescription(context.getString(R.string.percent, level));
        shown.invalidate();
    }

    static int offset(Context context) {
        return settings(context).getInt(OFFSET, DEFAULT_OFFSET);
    }

    static void setOffset(Context context, int dp) {
        settings(context).edit().putInt(OFFSET, dp).apply();
        if (shown != null) {
            shown.place();
        }
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences(BatteryNotification.SETTINGS, Context.MODE_PRIVATE);
    }

    private Circle(Context context) {
        super(context);
        windows = context.getSystemService(WindowManager.class);
        paint.setStyle(Paint.Style.STROKE);
    }

    /** The status bar can have another height after the screen turns. */
    @Override
    protected void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        place();
    }

    /** Hides the circle along with the status bar, such as in full-screen video. */
    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        barVisible = insets.isVisible(WindowInsets.Type.statusBars());
        invalidate();
        return insets;
    }

    private void place() {
        if (isAttachedToWindow()) {
            windows.updateViewLayout(this, layout());
        }
    }

    private WindowManager.LayoutParams layout() {
        WindowManager.LayoutParams layout = new WindowManager.LayoutParams(
                Math.round(SIZE * density), statusBarHeight(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.RIGHT;
        layout.x = Math.round(offset(getContext()) * density);
        layout.setFitInsetsTypes(0);
        layout.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        // Touches only pass through a window that is a little see-through.
        layout.alpha = getContext().getSystemService(InputManager.class)
                .getMaximumObscuringOpacityForTouch();
        layout.setTitle("Headphone battery circle");
        return layout;
    }

    /** Works the height out as Android does, because the status bar can start after this app. */
    @SuppressLint({"DiscouragedApi", "InternalInsetResource"})
    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int bar = id == 0 ? 0 : getResources().getDimensionPixelSize(id);
        int cutout = windows.getMaximumWindowMetrics().getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout()).top;
        return Math.max(bar, cutout);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!barVisible) {
            return;
        }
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
