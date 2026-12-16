package com.darkangel.piratormenu;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Does exactly one thing: taps a screen position you chose (the game's Exit button). */
public class AutoClickService extends AccessibilityService {
    static volatile AutoClickService inst;

    @Override protected void onServiceConnected() { inst = this; }
    @Override public boolean onUnbind(android.content.Intent i) { inst = null; return super.onUnbind(i); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    static boolean tap(int x, int y) {
        AutoClickService s = inst;
        if (s == null) return false;
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build();
        return s.dispatchGesture(g, null, null);
    }
}
