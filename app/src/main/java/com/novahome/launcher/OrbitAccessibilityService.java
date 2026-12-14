package com.novahome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/** Minimal phone-control service for Orbit (Home / Back / Recents). */
public class OrbitAccessibilityService extends AccessibilityService {
    private static OrbitAccessibilityService instance;

    public static boolean isConnected() {
        return instance != null;
    }

    public static boolean perform(int globalAction) {
        OrbitAccessibilityService s = instance;
        if (s == null) return false;
        return s.performGlobalAction(globalAction);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Only global actions are used; no screen scraping.
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }
}
