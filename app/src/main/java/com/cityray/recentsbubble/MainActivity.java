package com.adamodz.cityray.recents;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.PowerManager;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Setup screen for a bubble that launches the factory, system-privileged Recents app. */
public class MainActivity extends Activity {
    static final String PREFS = "recents_bubble";
    static final String PREF_BUBBLE_ENABLED = "bubble_enabled";
    static final String PREF_BUBBLE_SIZE = "bubble_size";
    static final String PREF_BUBBLE_TRANSPARENCY = "bubble_transparency";
    static final String PREF_BUBBLE_X = "bubble_x";
    static final String PREF_BUBBLE_Y = "bubble_y";
    static final String PREF_BUBBLE_SETUP = "bubble_setup";
    private static final int BG = Color.rgb(7, 12, 31);
    private static final int SURFACE = Color.rgb(20, 27, 55);
    private static final int SURFACE_RAISED = Color.rgb(31, 38, 73);
    private static final int TEXT = Color.rgb(241, 248, 252);
    private static final int MUTED = Color.rgb(167, 195, 211);
    private static final int ACCENT = Color.rgb(155, 105, 255);
    private TextView permissionState;
    private TextView batteryState;
    private TextView sizeLabel;
    private TextView transparencyLabel;
    private NeonToggle bubbleToggle;
    private NeonToggle keepAliveToggle;
    private SeekBar sizeSlider;
    private SeekBar transparencySlider;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Match the established Cityray Clock behavior: occupy the HU's full
        // 1440 x 1080 canvas instead of Android's smaller content window.
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        setInitialBubbleState();
        buildUi();
        enterImmersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterImmersive();
        startBubbleIfEnabled();
        if (permissionState != null) refreshState();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enterImmersive();
    }

    /** Keeps Cityray's status and navigation bars out of the app canvas. */
    private void enterImmersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.START);
        root.setPadding(dp(56), dp(32), dp(56), dp(40));
        root.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.recents_mark_transparent);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(logo, new LinearLayout.LayoutParams(dp(100), dp(100)));
        LinearLayout headerCopy = new LinearLayout(this);
        headerCopy.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams headerCopyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        headerCopyParams.leftMargin = dp(18);
        header.addView(headerCopy, headerCopyParams);
        TextView title = label("AdaModz CityRay Recents", 34, TEXT, Typeface.BOLD);
        headerCopy.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = label("Quick control for Geely's real Recents cards", 20, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(4);
        headerCopy.addView(subtitle, subtitleParams);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout accessCard = section();
        LinearLayout.LayoutParams accessParams = new LinearLayout.LayoutParams(-1, -2);
        // Leave a clean 1 cm gap under the logo before the settings deck starts.
        accessParams.topMargin = dp(66);
        root.addView(accessCard, accessParams);

        TextView accessHeading = label("ACCESS & PERSISTENCE", 18, ACCENT, Typeface.BOLD);
        accessCard.addView(accessHeading, new LinearLayout.LayoutParams(-1, -2));
        permissionState = label("", 23, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams permissionParams = new LinearLayout.LayoutParams(-1, -2);
        permissionParams.topMargin = dp(12);
        accessCard.addView(permissionState, permissionParams);
        TextView explainer = label("The bubble opens the factory Recents screen. Swipe any card up to force-stop it; Clear all closes Recents and returns to Home.", 19, MUTED, Typeface.NORMAL);
        explainer.setLineSpacing(dp(5), 1f);
        LinearLayout.LayoutParams explainerParams = new LinearLayout.LayoutParams(-1, -2);
        explainerParams.topMargin = dp(10);
        accessCard.addView(explainer, explainerParams);

        batteryState = label("", 18, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams batteryStateParams = new LinearLayout.LayoutParams(-1, -2);
        batteryStateParams.topMargin = dp(16);
        accessCard.addView(batteryState, batteryStateParams);

        Button permit = action("Grant bubble permission", SURFACE_RAISED, TEXT);
        permit.setOnClickListener(v -> requestOverlayPermission());
        LinearLayout.LayoutParams permitParams = new LinearLayout.LayoutParams(-1, dp(72));
        permitParams.topMargin = dp(22);
        accessCard.addView(permit, permitParams);

        keepAliveToggle = addToggleRow(accessCard, "KEEP BUBBLE ACTIVE",
                "Keep it alive through long drives and restarts", Color.rgb(255, 182, 72));
        keepAliveToggle.setOnToggleChanged(this::setPersistentMode);

        bubbleToggle = addToggleRow(accessCard, "RECENTS BUBBLE",
                "Show or hide the floating Recents shortcut", Color.rgb(90, 238, 255));
        bubbleToggle.setOnToggleChanged(this::toggleBubble);

        LinearLayout appearanceCard = section();
        LinearLayout.LayoutParams appearanceParams = new LinearLayout.LayoutParams(-1, -2);
        appearanceParams.topMargin = dp(20);
        root.addView(appearanceCard, appearanceParams);
        TextView appearanceHeading = label("BUBBLE APPEARANCE", 18, ACCENT, Typeface.BOLD);
        appearanceCard.addView(appearanceHeading, new LinearLayout.LayoutParams(-1, -2));

        sizeLabel = label("", 22, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams sizeLabelParams = new LinearLayout.LayoutParams(-1, -2);
        sizeLabelParams.topMargin = dp(18);
        appearanceCard.addView(sizeLabel, sizeLabelParams);
        sizeSlider = rangeSlider();
        appearanceCard.addView(sizeSlider, new LinearLayout.LayoutParams(-1, dp(52)));
        sizeSlider.setOnSeekBarChangeListener(new RangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                saveRange(PREF_BUBBLE_SIZE, progress + 5);
                updateRangeLabels();
            }
        });

        transparencyLabel = label("", 22, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams transparencyLabelParams = new LinearLayout.LayoutParams(-1, -2);
        transparencyLabelParams.topMargin = dp(12);
        appearanceCard.addView(transparencyLabel, transparencyLabelParams);
        transparencySlider = rangeSlider();
        appearanceCard.addView(transparencySlider, new LinearLayout.LayoutParams(-1, dp(52)));
        transparencySlider.setOnSeekBarChangeListener(new RangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                saveRange(PREF_BUBBLE_TRANSPARENCY, progress + 5);
                updateRangeLabels();
            }
        });

        Button resetPosition = action("Reset bubble position", SURFACE_RAISED, TEXT);
        resetPosition.setOnClickListener(v -> {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove(PREF_BUBBLE_X).remove(PREF_BUBBLE_Y).apply();
            refreshBubble();
            Toast.makeText(this, "Bubble position reset", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(-1, dp(68));
        resetParams.topMargin = dp(16);
        appearanceCard.addView(resetPosition, resetParams);

        Button open = action("Open Geely Recents now", SURFACE_RAISED, TEXT);
        open.setOnClickListener(v -> openFactoryRecents());
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(-1, dp(72));
        openParams.topMargin = dp(20);
        root.addView(open, openParams);
        refreshState();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.addView(root);

        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(BG);
        page.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(page);
    }

    private void refreshState() {
        boolean allowed = Settings.canDrawOverlays(this);
        boolean enabled = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(PREF_BUBBLE_ENABLED, false);
        permissionState.setText(allowed ? "Bubble permission is ready" : "Bubble permission is required");
        permissionState.setTextColor(allowed ? ACCENT : MUTED);
        bubbleToggle.setEnabled(allowed);
        bubbleToggle.setChecked(enabled);
        keepAliveToggle.setChecked(isBatteryExempt());
        batteryState.setText(isBatteryExempt() ? "Persistent access: battery optimization is disabled." : "Persistent access: allow battery exemption so the bubble survives long drives.");
        batteryState.setTextColor(isBatteryExempt() ? ACCENT : MUTED);
        int size = prefs().getInt(PREF_BUBBLE_SIZE, 50);
        int transparency = prefs().getInt(PREF_BUBBLE_TRANSPARENCY, 92);
        sizeSlider.setProgress(size - 5);
        transparencySlider.setProgress(transparency - 5);
        updateRangeLabels();
    }

    /** First launch enables the shortcut; later user choices are always preserved. */
    private void setInitialBubbleState() {
        SharedPreferences preferences = prefs();
        if (!preferences.getBoolean(PREF_BUBBLE_SETUP, false)) {
            preferences.edit()
                    .putBoolean(PREF_BUBBLE_SETUP, true)
                    .putBoolean(PREF_BUBBLE_ENABLED, true)
                    .apply();
        }
    }

    private void startBubbleIfEnabled() {
        if (Settings.canDrawOverlays(this)
                && prefs().getBoolean(PREF_BUBBLE_ENABLED, true)) {
            startForegroundService(new Intent(this, BubbleService.class));
        }
    }

    private void requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Bubble permission is already granted", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }

    private void toggleBubble(boolean enable) {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
            bubbleToggle.setChecked(false);
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit().putBoolean(PREF_BUBBLE_ENABLED, enable).apply();
        if (enable) {
            startForegroundService(new Intent(this, BubbleService.class));
        } else {
            stopService(new Intent(this, BubbleService.class));
        }
        refreshState();
    }

    private void setPersistentMode(boolean enable) {
        if (enable) {
            requestBatteryException();
            return;
        }
        if (isBatteryExempt()) {
            Toast.makeText(this, "Android manages this setting in Battery optimization", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void requestBatteryException() {
        if (isBatteryExempt()) {
            Toast.makeText(this, "Battery optimization is already disabled", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception error) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private boolean isBatteryExempt() {
        PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
        return manager != null && manager.isIgnoringBatteryOptimizations(getPackageName());
    }

    private SeekBar rangeSlider() {
        SeekBar slider = new SeekBar(this);
        slider.setMax(95);
        slider.setContentDescription("Bubble setting from 5 to 100 percent");
        return slider;
    }

    private void saveRange(String key, int value) {
        prefs().edit().putInt(key, Math.max(5, Math.min(100, value))).apply();
        refreshBubble();
    }

    private void refreshBubble() {
        if (prefs().getBoolean(PREF_BUBBLE_ENABLED, false) && Settings.canDrawOverlays(this)) {
            Intent refresh = new Intent(this, BubbleService.class).setAction(BubbleService.ACTION_REFRESH);
            startForegroundService(refresh);
        }
    }

    private void updateRangeLabels() {
        sizeLabel.setText("Bubble size  " + prefs().getInt(PREF_BUBBLE_SIZE, 50) + "%");
        transparencyLabel.setText("Bubble transparency  " + prefs().getInt(PREF_BUBBLE_TRANSPARENCY, 92) + "%");
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void openFactoryRecents() {
        try {
            Intent intent = new Intent(BubbleService.ACTION_OPEN_RECENTS);
            intent.addCategory(Intent.CATEGORY_DEFAULT);
            startActivity(intent);
        } catch (Exception error) {
            Toast.makeText(this, "Geely Recents is not available on this HU", Toast.LENGTH_LONG).show();
        }
    }

    private Button action(String text, int background, int foreground) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(21);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setBackground(round(background, 20));
        return button;
    }

    private LinearLayout section() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(28), dp(24), dp(28), dp(26));
        section.setBackground(round(SURFACE, 28));
        return section;
    }

    /** Large native control inspired by NeonBlade's glowing on/off track. */
    private NeonToggle addToggleRow(LinearLayout parent, String title, String description, int accent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(10), dp(14), dp(10));
        row.setBackground(round(SURFACE_RAISED, 22));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = label(title, 19, TEXT, Typeface.BOLD);
        titleView.setLetterSpacing(0.08f);
        words.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        TextView descriptionView = label(description, 15, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(4);
        words.addView(descriptionView, descriptionParams);
        row.addView(words, new LinearLayout.LayoutParams(0, dp(72), 1f));

        NeonToggle toggle = new NeonToggle(this, accent);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(dp(188), dp(72));
        toggleParams.leftMargin = dp(14);
        row.addView(toggle, toggleParams);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(92));
        rowParams.topMargin = dp(12);
        parent.addView(row, rowParams);
        return toggle;
    }

    private TextView label(String text, int size, int color, int style) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans", style));
        return view;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private abstract static class RangeListener implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar bar) { }
        @Override public void onStopTrackingTouch(SeekBar bar) { }
    }

    private interface OnToggleChanged {
        void onChanged(boolean checked);
    }

    private static final class NeonToggle extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF track = new RectF();
        private final int accent;
        private boolean checked;
        private float thumbProgress;
        private float pulse;
        private OnToggleChanged listener;

        NeonToggle(Context context, int accent) {
            super(context);
            this.accent = accent;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setFocusable(true);
            setContentDescription("Off toggle");
            text.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            text.setTextAlign(Paint.Align.CENTER);
        }

        void setOnToggleChanged(OnToggleChanged listener) {
            this.listener = listener;
        }

        void setChecked(boolean checked) {
            this.checked = checked;
            thumbProgress = checked ? 1f : 0f;
            setContentDescription(checked ? "On toggle" : "Off toggle");
            invalidate();
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float inset = dp(4);
            track.set(inset, getHeight() * .12f, getWidth() - inset, getHeight() * .88f);
            float radius = track.height() / 2f;
            int alpha = isEnabled() ? 255 : 88;

            fill.setColor(checked ? blend(accent, Color.rgb(12, 27, 50), .72f) : Color.rgb(24, 32, 58));
            fill.setAlpha(alpha);
            canvas.drawRoundRect(track, radius, radius, fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(dp(2));
            stroke.setColor(checked ? accent : Color.rgb(96, 111, 146));
            stroke.setAlpha(alpha);
            canvas.drawRoundRect(track, radius, radius, stroke);

            float knobRadius = radius - dp(7);
            float left = track.left + radius;
            float right = track.right - radius;
            float knobX = left + ((right - left) * thumbProgress);
            if (checked && pulse > 0f) {
                glow.setStyle(Paint.Style.STROKE);
                glow.setStrokeWidth(dp(2));
                glow.setColor(accent);
                glow.setAlpha((int) (110 * pulse));
                canvas.drawCircle(knobX, track.centerY(), knobRadius + dp(8) + (dp(16) * (1f - pulse)), glow);
            }
            glow.setStyle(Paint.Style.FILL);
            glow.setColor(checked ? accent : Color.rgb(117, 132, 167));
            glow.setAlpha(alpha);
            glow.setShadowLayer(checked ? dp(12) : 0, 0, 0, checked ? accent : Color.TRANSPARENT);
            canvas.drawCircle(knobX, track.centerY(), knobRadius, glow);
            glow.clearShadowLayer();

            text.setTextSize(dp(17));
            text.setColor(TEXT);
            text.setAlpha(alpha);
            canvas.drawText(checked ? "ON" : "OFF", checked ? track.left + (track.width() * .28f) : track.left + (track.width() * .72f),
                    track.centerY() - ((text.ascent() + text.descent()) / 2f), text);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (!isEnabled()) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                performClick();
                return true;
            }
            return true;
        }

        @Override
        public boolean performClick() {
            super.performClick();
            checked = !checked;
            setContentDescription(checked ? "On toggle" : "Off toggle");
            animateToggle();
            if (listener != null) listener.onChanged(checked);
            return true;
        }

        private void animateToggle() {
            float target = checked ? 1f : 0f;
            ValueAnimator slide = ValueAnimator.ofFloat(thumbProgress, target);
            slide.setDuration(190);
            slide.addUpdateListener(animation -> {
                thumbProgress = (float) animation.getAnimatedValue();
                invalidate();
            });
            slide.start();
            if (checked) {
                ValueAnimator burst = ValueAnimator.ofFloat(1f, 0f);
                burst.setDuration(260);
                burst.addUpdateListener(animation -> {
                    pulse = (float) animation.getAnimatedValue();
                    invalidate();
                });
                burst.start();
            }
        }

        private float dp(int value) {
            return value * getResources().getDisplayMetrics().density;
        }

        private static int blend(int first, int second, float firstAmount) {
            float secondAmount = 1f - firstAmount;
            return Color.rgb(Math.round(Color.red(first) * firstAmount + Color.red(second) * secondAmount),
                    Math.round(Color.green(first) * firstAmount + Color.green(second) * secondAmount),
                    Math.round(Color.blue(first) * firstAmount + Color.blue(second) * secondAmount));
        }
    }
}
