package com.arpan.ytbubble;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.Toast;

/** Keeps the floating bubble on screen (over YouTube or any other app). */
public class BubbleService extends Service {

    public static final String ACTION_STOP = "com.arpan.ytbubble.STOP";
    private static final String CHANNEL = "bubble";

    public static volatile boolean running;

    private WindowManager wm;
    private ImageView bubble;
    private WindowManager.LayoutParams lp;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        startAsForeground();
        addBubble();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (bubble != null && wm != null) {
            try { wm.removeView(bubble); } catch (Exception ignored) { }
        }
        super.onDestroy();
    }

    // ---------------------------------------------------------------- notification

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Floating bubble", NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, BubbleService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("YT Notes Bubble is on")
                .setContentText("Copy a YouTube link, then tap the bubble")
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_stat), "Stop bubble", stop).build())
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    // ---------------------------------------------------------------- bubble

    private void addBubble() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }
        wm = getSystemService(WindowManager.class);
        final int size = Ui.dp(this, 56);
        final int pad = Ui.dp(this, 10);

        bubble = new ImageView(this);
        bubble.setImageResource(R.drawable.ic_logo);
        bubble.setBackgroundResource(R.drawable.bubble_bg);
        bubble.setPadding(pad, pad, pad, pad);
        bubble.setElevation(Ui.dp(this, 6));
        bubble.setContentDescription("YT Notes Bubble");

        DisplayMetrics dm = getResources().getDisplayMetrics();
        lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = Prefs.bubbleX(this, dm.widthPixels - size);
        lp.y = Prefs.bubbleY(this, dm.heightPixels / 3);
        clamp(size);

        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved, longFired;
            final int slop = Ui.dp(BubbleService.this, 8);
            final Runnable longPress = () -> {
                longFired = true;
                Toast.makeText(BubbleService.this, "Bubble closed", Toast.LENGTH_SHORT).show();
                stopSelf();
            };

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = lp.x;
                        startY = lp.y;
                        moved = false;
                        longFired = false;
                        handler.postDelayed(longPress, 800);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (!moved && Math.hypot(dx, dy) > slop) {
                            moved = true;
                            handler.removeCallbacks(longPress);
                        }
                        if (moved) {
                            lp.x = startX + (int) dx;
                            lp.y = startY + (int) dy;
                            safeUpdate();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        handler.removeCallbacks(longPress);
                        if (longFired) return true;
                        if (!moved) {
                            openPanel();
                        } else {
                            snapToEdge(size);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        handler.removeCallbacks(longPress);
                        return true;
                }
                return false;
            }
        });

        wm.addView(bubble, lp);
    }

    private void openPanel() {
        Intent i = new Intent(this, PanelActivity.class)
                .setAction(PanelActivity.ACTION_FROM_BUBBLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open the panel: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void snapToEdge(int size) {
        int w = getResources().getDisplayMetrics().widthPixels;
        lp.x = (lp.x + size / 2 < w / 2) ? 0 : w - size;
        clamp(size);
        safeUpdate();
        Prefs.setBubblePos(this, lp.x, lp.y);
    }

    private void clamp(int size) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        lp.x = Math.max(0, Math.min(lp.x, dm.widthPixels - size));
        lp.y = Math.max(0, Math.min(lp.y, dm.heightPixels - size * 2));
    }

    private void safeUpdate() {
        try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
    }
}
