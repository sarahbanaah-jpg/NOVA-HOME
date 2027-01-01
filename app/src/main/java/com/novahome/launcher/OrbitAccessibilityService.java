package com.novahome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full Orbit phone control via Accessibility.
 * - Global: Home, Back, Recents, Notifications
 * - Click node by visible text / content-description
 * - Type into focused editable field
 * - Scroll forward/backward
 * - Read visible screen text (short summary)
 */
public class OrbitAccessibilityService extends AccessibilityService {
    private static OrbitAccessibilityService instance;

    public static boolean isConnected() {
        return instance != null;
    }

    public static OrbitAccessibilityService get() {
        return instance;
    }

    public static boolean perform(int globalAction) {
        OrbitAccessibilityService s = instance;
        if (s == null) return false;
        return s.performGlobalAction(globalAction);
    }

    public static boolean clickByText(String text) {
        OrbitAccessibilityService s = instance;
        if (s == null || text == null || text.trim().isEmpty()) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        try {
            return s.clickMatching(root, text.trim().toLowerCase(Locale.ROOT));
        } finally {
            root.recycle();
        }
    }

    public static boolean typeText(String text) {
        OrbitAccessibilityService s = instance;
        if (s == null || text == null) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        try {
            AccessibilityNodeInfo focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (focus == null) focus = s.findFirstEditable(root);
            if (focus == null) return false;
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            boolean ok = focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            if (!ok) {
                // fallback: paste via clipboard-like focus + TYPE
                focus.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                ok = focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            }
            focus.recycle();
            return ok;
        } finally {
            root.recycle();
        }
    }

    public static boolean scroll(boolean forward) {
        OrbitAccessibilityService s = instance;
        if (s == null) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        try {
            return s.scrollNode(root, forward);
        } finally {
            root.recycle();
        }
    }

    public static String readScreenText(int maxChars) {
        OrbitAccessibilityService s = instance;
        if (s == null) return null;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return null;
        try {
            StringBuilder sb = new StringBuilder();
            s.collectText(root, sb, maxChars <= 0 ? 800 : maxChars);
            String out = sb.toString().replaceAll("\\s+", " ").trim();
            return out.isEmpty() ? null : out;
        } finally {
            root.recycle();
        }
    }

    public static boolean tapCenter() {
        OrbitAccessibilityService s = instance;
        if (s == null || Build.VERSION.SDK_INT < 24) return false;
        int w = s.getResources().getDisplayMetrics().widthPixels;
        int h = s.getResources().getDisplayMetrics().heightPixels;
        return s.tapAt(w / 2f, h / 2f);
    }

    private boolean clickMatching(AccessibilityNodeInfo node, String needle) {
        if (node == null) return false;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        String combined = ((t == null ? "" : t.toString()) + " " + (d == null ? "" : d.toString())).toLowerCase(Locale.ROOT);
        if (combined.contains(needle) && (node.isClickable() || node.isEnabled())) {
            if (node.isClickable()) {
                if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            }
            // try parent clickable
            AccessibilityNodeInfo p = node.getParent();
            int depth = 0;
            while (p != null && depth < 5) {
                if (p.isClickable() && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    p.recycle();
                    return true;
                }
                AccessibilityNodeInfo next = p.getParent();
                p.recycle();
                p = next;
                depth++;
            }
            // gesture tap center of node
            if (Build.VERSION.SDK_INT >= 24) {
                Rect r = new Rect();
                node.getBoundsInScreen(r);
                if (!r.isEmpty()) return tapAt(r.centerX(), r.centerY());
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            boolean ok = clickMatching(child, needle);
            child.recycle();
            if (ok) return true;
        }
        return false;
    }

    private AccessibilityNodeInfo findFirstEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isEditable() || node.isFocused()) {
            return AccessibilityNodeInfo.obtain(node);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo found = findFirstEditable(child);
            child.recycle();
            if (found != null) return found;
        }
        return null;
    }

    private boolean scrollNode(AccessibilityNodeInfo node, boolean forward) {
        if (node == null) return false;
        int action = forward
                ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        if (node.isScrollable() && node.performAction(action)) return true;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            boolean ok = scrollNode(child, forward);
            child.recycle();
            if (ok) return true;
        }
        return false;
    }

    private void collectText(AccessibilityNodeInfo node, StringBuilder sb, int max) {
        if (node == null || sb.length() >= max) return;
        CharSequence t = node.getText();
        if (t != null && t.length() > 0) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
            if (sb.length() > max) {
                sb.setLength(max);
                return;
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            collectText(child, sb, max);
            child.recycle();
            if (sb.length() >= max) return;
        }
    }

    private boolean tapAt(float x, float y) {
        if (Build.VERSION.SDK_INT < 24) return false;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, 50);
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(stroke);
        return dispatchGesture(b.build(), null, null);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        refreshIsland();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Event stream not stored; actions are on-demand only.
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        instance = null;
        refreshIsland();
        super.onDestroy();
    }

    private void refreshIsland() {
        sendBroadcast(new android.content.Intent("com.novahome.launcher.NEXORA_ISLAND_SETTINGS_CHANGED")
                .setPackage(getPackageName()));
    }
}
