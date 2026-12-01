package com.neon.mapper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashSet;
import java.util.Set;

public class MacroService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Set<Integer> consumed = new HashSet<>();

    @Override protected boolean onKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_UP) return consumed.remove(code);
        if (consumed.contains(code)) return true;
        if (!getSharedPreferences("neon", MODE_PRIVATE).getBoolean("on", false)) return false;
        String name = KeyEvent.keyCodeToString(code).replace("KEYCODE_", "");
        try {
            String text = getSharedPreferences("neon", MODE_PRIVATE).getString("macros", "");
            for (Macro m : Macro.parse(text)) {
                if (!m.key.equals(name)) continue;
                handler.removeCallbacksAndMessages(null);
                long at = 0;
                for (int r = 0; r < m.repeat; r++) {
                    for (Macro.Step s : m.steps) {
                        at += s.delay;
                        handler.postDelayed(() -> gesture(s), at);
                        at += s.duration + 20;
                    }
                }
                consumed.add(code);
                return true;
            }
        } catch (IllegalArgumentException ignored) { }
        return false;
    }

    private void gesture(Macro.Step s) {
        Path p = new Path();
        p.moveTo(s.x, s.y);
        if (s.x != s.x2 || s.y != s.y2) p.lineTo(s.x2, s.y2);
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, s.duration)).build(), null, null);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { handler.removeCallbacksAndMessages(null); }
    @Override public void onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy(); }
}
