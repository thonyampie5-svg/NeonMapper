package com.darkcat.app;

import java.util.regex.Pattern;

/** Lista cerrada de acciones permitidas. Todo lo que no este aqui se rechaza. */
final class Tweaks {
    private static final Pattern PKG = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");

    private Tweaks() {}

    static String[] command(String action, String arg) {
        if (action == null) return null;
        String a = arg == null ? "" : arg;
        switch (action) {
            case "kill_all": return new String[]{"am", "kill-all"};
            case "trim": return new String[]{"pm", "trim-caches", "999999999999"};
            case "compile": return pkg(a) ? new String[]{"cmd", "package", "compile", "-m", "speed", "-f", a} : null;
            case "game_perf": return pkg(a) ? new String[]{"cmd", "game", "mode", "performance", a} : null;
            case "game_std": return pkg(a) ? new String[]{"cmd", "game", "mode", "standard", a} : null;
            case "dnd": return a.equals("priority") || a.equals("off") ? new String[]{"cmd", "notification", "set_dnd", a} : null;
            case "fixed": return a.equals("true") || a.equals("false")
                    ? new String[]{"cmd", "power", "set-fixed-performance-mode-enabled", a} : null;
            case "get":
            case "delete": {
                String[] p = a.split(" ");
                return p.length == 2 && known(p[0], p[1]) ? new String[]{"settings", action, p[0], p[1]} : null;
            }
            case "put": {
                String[] p = a.split(" ");
                return p.length == 3 && known(p[0], p[1]) && valid(p[1], p[2])
                        ? new String[]{"settings", "put", p[0], p[1], p[2]} : null;
            }
            default: return null;
        }
    }

    static boolean pkg(String s) { return PKG.matcher(s).matches(); }

    private static boolean known(String ns, String key) {
        switch (key) {
            case "window_animation_scale":
            case "transition_animation_scale":
            case "animator_duration_scale": return ns.equals("global");
            case "long_press_timeout":
            case "multi_press_timeout": return ns.equals("secure");
            case "peak_refresh_rate":
            case "min_refresh_rate":
            case "pointer_speed":
            case "show_touches":
            case "pointer_location":
            case "auto_adjust_touch": return ns.equals("system");
            case "refresh_rate_mode":
            case "miui_refresh_rate": return ns.equals("secure");
            case "user_refresh_rate": return ns.equals("secure") || ns.equals("system");
            case "low_power":
            case "wifi_scan_always_enabled":
            case "ble_scan_always_enabled": return ns.equals("global");
            default: return false;
        }
    }

    /** Rangos seguros para cada ajuste. El valor original del telefono tambien debe caber aqui. */
    private static boolean valid(String key, String value) {
        if (!value.matches("-?\\d{1,5}(\\.\\d{1,8})?")) return false;
        double v = Double.parseDouble(value);
        switch (key) {
            case "window_animation_scale":
            case "transition_animation_scale":
            case "animator_duration_scale": return v >= 0 && v <= 10;
            case "long_press_timeout": return v >= 150 && v <= 3000;
            case "multi_press_timeout": return v >= 150 && v <= 2000;
            case "peak_refresh_rate":
            case "min_refresh_rate":
            case "user_refresh_rate":
            case "miui_refresh_rate": return v >= 0 && v <= 240;
            case "refresh_rate_mode": return v >= 0 && v <= 3;
            case "pointer_speed": return v >= -7 && v <= 7;
            default: return v == 0 || v == 1;
        }
    }
}
