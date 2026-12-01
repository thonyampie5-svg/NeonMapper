package com.gameboost.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.view.WindowManager;

final class Stats {
    /** fps menor que 0 significa que el dispositivo no permite medirlo. */
    static String read(Context c, int fps, String separator) {
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
        int hz = Math.round(((WindowManager) c.getSystemService(Context.WINDOW_SERVICE))
                .getDefaultDisplay().getRefreshRate());
        StringBuilder s = new StringBuilder();
        s.append("FPS ").append(fps < 0 ? "--" : String.valueOf(fps));
        s.append(separator).append(hz).append(" Hz");
        s.append(separator).append("RAM ").append(mem.availMem >> 20).append(" / ").append(mem.totalMem >> 20).append(" MB");
        Intent b = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100
                    / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            boolean charging = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            s.append(separator).append(L.t("Bateria ", "Battery ", "Bateria ")).append(level).append('%')
                    .append(charging ? " +" : "");
            s.append(separator).append(b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f).append(" °C");
            s.append(separator).append(b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)).append(" mV");
        }
        return s.toString();
    }

    static int parse(String fps) {
        try {
            return Integer.parseInt(fps);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
