package com.darkangel.piratormenu;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.ContextThemeWrapper;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Draws the small icon (top-left) over the game. Tap = open editor. Long-press = tap-position menu. */
public class FloatingService extends Service {
    static volatile boolean running = false;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private ImageView icon;
    private WindowManager.LayoutParams iconLp;
    private LinearLayout panel;
    private WebView web;
    private boolean panelShown = false;
    private View menu;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private int overlayType() {
        return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "STOP".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (running) return START_STICKY;
        running = true;
        startAsForeground();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        buildIcon();
        return START_STICKY;
    }

    private void startAsForeground() {
        String ch = "pm";
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(
                    new NotificationChannel(ch, "Pirator Menu", NotificationManager.IMPORTANCE_MIN));
        }
        Intent stop = new Intent(this, FloatingService.class).setAction("STOP");
        android.app.PendingIntent pi = android.app.PendingIntent.getService(this, 1, stop,
                android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, ch) : new Notification.Builder(this);
        nb.setSmallIcon(R.drawable.ic_float).setContentTitle("Pirator Menu is running")
                .setContentText("Tap to stop the floating icon").setContentIntent(pi);
        Notification n = nb.build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    // ---------- the icon ----------
    private void buildIcon() {
        icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_float);
        icon.setAlpha(0.92f);
        iconLp = new WindowManager.LayoutParams(dp(46), dp(46), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        iconLp.gravity = Gravity.TOP | Gravity.START;
        iconLp.x = dp(6);
        iconLp.y = dp(90);
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        icon.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int sx, sy; boolean moved, longFired;
            final Runnable lp = () -> { longFired = true; showMenu(); };
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = iconLp.x; sy = iconLp.y; dx = e.getRawX(); dy = e.getRawY();
                        moved = false; longFired = false;
                        ui.postDelayed(lp, 600);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawX() - dx) > slop || Math.abs(e.getRawY() - dy) > slop) {
                            moved = true; ui.removeCallbacks(lp);
                            iconLp.x = (int) (sx + e.getRawX() - dx);
                            iconLp.y = (int) (sy + e.getRawY() - dy);
                            wm.updateViewLayout(icon, iconLp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        ui.removeCallbacks(lp);
                        if (!moved && !longFired) showPanel();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        ui.removeCallbacks(lp);
                        return true;
                }
                return false;
            }
        });
        wm.addView(icon, iconLp);
    }

    // ---------- the editor panel ----------
    private void ensurePanel() {
        if (panel != null) return;
        final Context themed = new ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault);
        panel = new LinearLayout(themed) {
            @Override public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                    if (e.getAction() == KeyEvent.ACTION_UP) hidePanel();
                    return true;
                }
                return super.dispatchKeyEvent(e);
            }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xFF0A141D);
        int sb = 0, id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) sb = getResources().getDimensionPixelSize(id);
        panel.setPadding(0, sb, 0, 0);

        TextView close = new TextView(themed);
        close.setText("\u2715  Close");
        close.setTextColor(Color.WHITE);
        close.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        close.setPadding(dp(14), 0, dp(14), 0);
        close.setBackgroundColor(0xFF1A3447);
        close.setOnClickListener(v -> hidePanel());
        panel.addView(close, new LinearLayout.LayoutParams(-1, dp(36)));

        web = Editor.create(themed, this::hidePanel);
        panel.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
    }

    private void showPanel() {
        if (panelShown) return;
        ensurePanel();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, overlayType(),
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        wm.addView(panel, lp);
        panelShown = true;
        icon.setVisibility(View.GONE);
    }

    private void hidePanel() {
        if (!panelShown) return;
        try { wm.removeView(panel); } catch (Exception ignored) { }
        panelShown = false;
        icon.setVisibility(View.VISIBLE);
    }

    // ---------- long-press menu + tap-position calibration ----------
    private void showMenu() {
        dismissMenu();
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF01A3447); bg.setCornerRadius(dp(12)); bg.setStroke(dp(1), 0xFFEAF6FF);
        m.setBackground(bg);
        m.setPadding(dp(6), dp(6), dp(6), dp(6));
        addItem(m, "Set EXIT button position", () -> calibrate(true));
        addItem(m, "Set RE-ENTER position (optional)", () -> calibrate(false));
        addItem(m, "Test EXIT tap", () -> {
            SharedPreferences p = getSharedPreferences("pm", 0);
            if (p.getInt("exitX", -1) < 0) toast("Set the EXIT position first");
            else if (!AutoClickService.tap(p.getInt("exitX", 0), p.getInt("exitY", 0)))
                toast("Auto-click service is OFF");
        });
        addItem(m, "Remove icon", this::stopSelf);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = iconLp.x + dp(52);
        lp.y = iconLp.y;
        m.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_OUTSIDE) dismissMenu(); return false; });
        wm.addView(m, lp);
        menu = m;
    }

    private void addItem(LinearLayout m, String text, Runnable r) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextColor(Color.WHITE); t.setTextSize(15);
        t.setPadding(dp(14), dp(11), dp(14), dp(11));
        t.setOnClickListener(v -> { dismissMenu(); r.run(); });
        m.addView(t);
    }

    private void dismissMenu() {
        if (menu != null) { try { wm.removeView(menu); } catch (Exception ignored) { } menu = null; }
    }

    private void calibrate(boolean exit) {
        final TextView v = new TextView(this);
        v.setText(exit ? "Tap exactly on the game's EXIT button" : "Tap exactly where the game should be tapped to RE-ENTER");
        v.setTextColor(Color.WHITE); v.setTextSize(18); v.setGravity(Gravity.CENTER);
        v.setBackgroundColor(0x99000000);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                getSharedPreferences("pm", 0).edit()
                        .putInt(exit ? "exitX" : "enterX", (int) e.getRawX())
                        .putInt(exit ? "exitY" : "enterY", (int) e.getRawY()).apply();
                try { wm.removeView(v); } catch (Exception ignored) { }
                toast((exit ? "EXIT" : "RE-ENTER") + " saved at " + (int) e.getRawX() + ", " + (int) e.getRawY());
            }
            return true;
        });
        wm.addView(v, lp);
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    @Override public void onDestroy() {
        running = false;
        dismissMenu();
        hidePanel();
        try { if (icon != null) wm.removeView(icon); } catch (Exception ignored) { }
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
