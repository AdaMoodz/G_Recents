package com.adamodz.cityray.recents;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/** Floating entry point plus a short-lived Clear all control over factory Recents. */
public class BubbleService extends Service {
    public static final String ACTION_OPEN_RECENTS = "geely.intent.action.DEFAULT_RECENTS";
    public static final String ACTION_CLEAR_ALL = "com.geely.recents.CLEAR_ALL_TASK";
    public static final String ACTION_REFRESH = "com.cityray.recentsbubble.REFRESH_BUBBLE";
    private static final String CHANNEL = "recents_bubble";
    private static final int NOTIFICATION_ID = 2001;
    private static final int CLEAR_WIDTH = 260;
    private static final int CLEAR_HEIGHT = 58;
    private WindowManager windowManager;
    private View bubble;
    private View clearControl;
    private View cancelControl;
    private final Handler handler = new Handler();
    private final Runnable hideClearRunnable = this::hideClearControl;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIFICATION_ID, notification());
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (Settings.canDrawOverlays(this)) showBubble();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
        } else if (intent != null && ACTION_REFRESH.equals(intent.getAction())) {
            rebuildBubble();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        hideClearControl();
        removeView(bubble);
        bubble = null;
        super.onDestroy();
    }

    private void showBubble() {
        if (bubble != null) return;
        int bubbleSize = bubbleDiameter();
        FrameLayout shell = new FrameLayout(this);
        shell.setBackgroundColor(Color.TRANSPARENT);
        shell.setAlpha(prefs().getInt(MainActivity.PREF_BUBBLE_TRANSPARENCY, 92) / 100f);
        shell.setContentDescription("Open Geely Recents");
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.recents_mark_transparent);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setContentDescription("Open Geely Recents");
        int iconSize = bubbleSize;
        shell.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        shell.setOnClickListener(v -> openRecents());
        shell.setOnTouchListener(new DragListener(shell));
        WindowManager.LayoutParams params = overlayParams(bubbleSize, bubbleSize);
        params.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        params.x = prefs().getInt(MainActivity.PREF_BUBBLE_X, dp(18));
        params.y = prefs().getInt(MainActivity.PREF_BUBBLE_Y, 0);
        keepBubbleOnScreen(params, bubbleSize);
        saveBubblePosition(params);
        windowManager.addView(shell, params);
        bubble = shell;
    }

    private void rebuildBubble() {
        removeView(bubble);
        bubble = null;
        showBubble();
    }

    private void openRecents() {
        try {
            Intent intent = new Intent(ACTION_OPEN_RECENTS);
            intent.addCategory(Intent.CATEGORY_DEFAULT);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            handler.removeCallbacks(hideClearRunnable);
            handler.postDelayed(this::showClearControl, 260);
        } catch (Exception error) {
            Toast.makeText(this, "Geely Recents is not available", Toast.LENGTH_LONG).show();
        }
    }

    private void showClearControl() {
        if (clearControl != null || !Settings.canDrawOverlays(this)) return;
        TextView cancel = new TextView(this);
        cancel.setText("CANCEL");
        cancel.setTextSize(17);
        cancel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        cancel.setTextColor(Color.WHITE);
        cancel.setGravity(Gravity.CENTER);
        cancel.setContentDescription("Close Recents without clearing apps");
        GradientDrawable cancelBackground = new GradientDrawable();
        // Dark gray at 30% opacity keeps this secondary action visually quiet.
        cancelBackground.setColor(Color.argb(77, 65, 69, 78));
        cancelBackground.setCornerRadius(dp(29));
        cancel.setBackground(cancelBackground);
        cancel.setElevation(dp(8));
        cancel.setOnClickListener(v -> cancelRecents());
        WindowManager.LayoutParams cancelParams = overlayParams(dp(CLEAR_WIDTH), dp(CLEAR_HEIGHT));
        cancelParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        // Clear all occupies 54–112dp above the bottom.  Keep Cancel a full
        // 40dp higher, clearly above the factory-style Clear all control.
        cancelParams.y = dp(164);
        windowManager.addView(cancel, cancelParams);
        cancelControl = cancel;

        TextView button = new TextView(this);
        button.setText("CLEAR ALL");
        button.setTextSize(17);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setTextColor(Color.rgb(9, 19, 30));
        button.setGravity(Gravity.CENTER);
        button.setContentDescription("Clear all recent apps");
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(103, 216, 255));
        background.setCornerRadius(dp(29));
        button.setBackground(background);
        button.setElevation(dp(10));
        button.setOnClickListener(v -> clearAll());
        WindowManager.LayoutParams params = overlayParams(dp(CLEAR_WIDTH), dp(CLEAR_HEIGHT));
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.y = dp(54);
        windowManager.addView(button, params);
        clearControl = button;
        handler.postDelayed(hideClearRunnable, 12000);
    }

    private void clearAll() {
        Intent clear = new Intent(ACTION_CLEAR_ALL);
        clear.setPackage("com.geely.recents");
        sendBroadcast(clear);
        handler.postDelayed(this::returnToHome, 300);
        handler.postDelayed(this::hideClearControl, 360);
    }

    private void cancelRecents() {
        hideClearControl();
        returnToHome();
    }

    /** Dismiss the factory's empty Recents state as soon as its clear request has been delivered. */
    private void returnToHome() {
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(home);
        } catch (Exception ignored) {
            // The HU always has a Home activity, but do not disturb the clear request if it is unavailable.
        }
    }

    private void hideClearControl() {
        handler.removeCallbacks(hideClearRunnable);
        removeView(clearControl);
        clearControl = null;
        removeView(cancelControl);
        cancelControl = null;
    }

    private WindowManager.LayoutParams overlayParams(int width, int height) {
        return new WindowManager.LayoutParams(width, height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
    }

    private void removeView(View view) {
        if (view == null || windowManager == null) return;
        try {
            windowManager.removeView(view);
        } catch (IllegalArgumentException ignored) {
            // View was already removed by the system.
        }
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Recents Bubble", NotificationManager.IMPORTANCE_MIN);
        channel.setDescription("Keeps the Recents Bubble ready.");
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(channel);
    }

    private Notification notification() {
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_recents)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text))
                .setOngoing(true)
                .build();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Maps the requested 5–100% range to a safe 48–112dp touch target. */
    private int bubbleDiameter() {
        int percent = Math.max(5, Math.min(100, prefs().getInt(MainActivity.PREF_BUBBLE_SIZE, 50)));
        return dp(48 + Math.round((percent - 5) * 64f / 95f));
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
    }

    private void saveBubblePosition(WindowManager.LayoutParams params) {
        prefs().edit().putInt(MainActivity.PREF_BUBBLE_X, params.x).putInt(MainActivity.PREF_BUBBLE_Y, params.y).apply();
    }

    /** Restores the last position, or the left-centre reference anchor, without letting it disappear. */
    private void keepBubbleOnScreen(WindowManager.LayoutParams params, int bubbleSize) {
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        int maxX = Math.max(0, width - bubbleSize);
        int maxY = Math.max(0, (height - bubbleSize) / 2);
        params.x = Math.max(0, Math.min(maxX, params.x));
        params.y = Math.max(-maxY, Math.min(maxY, params.y));
    }

    private class DragListener implements View.OnTouchListener {
        private final View target;
        private float downRawX;
        private float downRawY;
        private int startX;
        private int startY;
        private boolean dragged;

        DragListener(View target) {
            this.target = target;
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            WindowManager.LayoutParams params = (WindowManager.LayoutParams) target.getLayoutParams();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startX = params.x;
                    startY = params.y;
                    dragged = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) {
                        dragged = true;
                        params.x = startX + Math.round(dx);
                        params.y = startY + Math.round(dy);
                        keepBubbleOnScreen(params, target.getWidth());
                        windowManager.updateViewLayout(target, params);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragged) {
                        target.performClick();
                    } else {
                        saveBubblePosition(params);
                    }
                    return true;
                default:
                    return true;
            }
        }
    }
}
