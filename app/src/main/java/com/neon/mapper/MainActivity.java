package com.neon.mapper;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import rikka.shizuku.Shizuku;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.app.NotificationManager;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;

public class MainActivity extends Activity {
    private static final int CYAN = Color.rgb(0, 229, 255), PINK = Color.rgb(255, 46, 196);
    private SharedPreferences prefs;
    private LinearLayout page;
    private TextView stats, link;
    private IShell shell;
    private boolean bound;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Shizuku.UserServiceArgs args;
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            shell = IShell.Stub.asInterface(b); linkText("Shizuku: conectado");
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            shell = null; bound = false; linkText("Shizuku: desconectado");
        }
    };
    private final Shizuku.OnBinderReceivedListener received = () -> connect(false);
    private final Shizuku.OnBinderDeadListener dead = () -> {
        shell = null; bound = false; linkText("Shizuku: detenido");
    };
    private final Shizuku.OnRequestPermissionResultListener result = (code, grant) -> {
        if (grant == PackageManager.PERMISSION_GRANTED) connect(false);
        else linkText("Shizuku: permiso denegado");
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("neon", MODE_PRIVATE);
        LinearLayout root = column();
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(7, 9, 24), Color.rgb(24, 8, 40)}));
        root.setFitsSystemWindows(true);
        TextView title = label("NEON // MAPPER", 26, CYAN);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setShadowLayer(18, 0, 0, CYAN);
        title.setPadding(dp(16), dp(16), dp(16), dp(8));
        root.addView(title);
        link = label("Shizuku: sin conexión (toca para conectar)", 13, PINK);
        link.setPadding(dp(16), dp(4), dp(16), dp(10));
        link.setOnClickListener(v -> connect(true));
        root.addView(link);
        LinearLayout tabs = new LinearLayout(this);
        String[] names = {"Macros", "Pantalla", "Mouse", "Juegos", "Estado"};
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            Button t = button(names[i], PINK, v -> show(n));
            t.setTextSize(12);
            tabs.addView(t, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        root.addView(tabs);
        page = column();
        page.setPadding(dp(16), dp(8), dp(16), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        show(0);
        args = new Shizuku.UserServiceArgs(new ComponentName(getPackageName(), ShellService.class.getName()))
                .daemon(false).processNameSuffix("shell").version(2);
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addBinderDeadListener(dead);
        Shizuku.addRequestPermissionResultListener(result);
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeBinderDeadListener(dead);
        Shizuku.removeRequestPermissionResultListener(result);
        if (bound && Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true);
        ui.removeCallbacksAndMessages(null);
        worker.shutdown();
        super.onDestroy();
    }

    private void linkText(String s) { ui.post(() -> link.setText(s)); }

    private void connect(boolean ask) {
        if (!Shizuku.pingBinder()) { linkText("Shizuku no está iniciado. Ábrelo, inícialo y toca aquí"); return; }
        if (Shizuku.isPreV11() || Shizuku.getVersion() < 11) { linkText("Actualiza Shizuku"); return; }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            linkText("Shizuku: toca para dar permiso");
            if (ask) Shizuku.requestPermission(1);
            return;
        }
        if (shell == null) {
            linkText("Shizuku: conectando...");
            Shizuku.bindUserService(args, connection);
            bound = true;
        }
    }

    private interface Call { String run(IShell s) throws Exception; }

    private void call(Call c) {
        IShell s = shell;
        if (s == null) { toast("Primero conecta Shizuku"); connect(true); return; }
        worker.execute(() -> {
            String out;
            try { out = c.run(s); } catch (Exception e) { out = "Error: " + e.getMessage(); }
            final String msg = out.trim();
            ui.post(() -> toast(msg.length() > 300 ? msg.substring(0, 300) : msg));
        });
    }

    private void sh(String command) { call(s -> s.run(command)); }

    private void grantAll() {
        new AlertDialog.Builder(this).setTitle("Dar permisos con Shizuku")
            .setMessage("Se activará:\n• Servicio de accesibilidad para macros\n• Ajustes restringidos\n• Control de No molestar\n• Excepción de ahorro de batería para esta app")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Activar", (d, w) -> {
                String pkg = getPackageName();
                String svc = pkg + "/" + MacroService.class.getName();
                sh("appops set " + pkg + " ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null; "
                    + "cur=$(settings get secure enabled_accessibility_services); "
                    + "case \":$cur:\" in *\":" + svc + ":\"*) ;; *) "
                    + "if [ \"$cur\" = null ] || [ -z \"$cur\" ]; then n=\"" + svc + "\"; else n=\"$cur:" + svc + "\"; fi; "
                    + "settings put secure enabled_accessibility_services \"$n\";; esac; "
                    + "settings put secure accessibility_enabled 1; "
                    + "cmd notification allow_dnd " + pkg + "; "
                    + "cmd deviceidle whitelist +" + pkg);
            }).show();
    }

    private void games() {
        note("Elige un juego. El modo rendimiento requiere Android 12 o superior y depende del fabricante y del juego.");
        TextView chosen = label(prefs.getString("game", "Ningún juego elegido"), 16, CYAN);
        page.addView(chosen);
        action("Elegir juego", v -> {
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            TreeMap<String, String> apps = new TreeMap<>();
            for (ResolveInfo r : getPackageManager().queryIntentActivities(main, 0))
                apps.put(r.loadLabel(getPackageManager()) + "\n" + r.activityInfo.packageName, r.activityInfo.packageName);
            String[] names = apps.keySet().toArray(new String[0]);
            new AlertDialog.Builder(this).setItems(names, (d, i) -> {
                prefs.edit().putString("game", apps.get(names[i])).apply();
                chosen.setText(apps.get(names[i]));
            }).show();
        });
        gameAction("Modo rendimiento", "cmd game mode performance ");
        gameAction("Modo normal", "cmd game mode standard ");
        gameAction("Precompilar juego (puede tardar)", "cmd package compile -m speed -f ");
        action("Abrir juego", v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(prefs.getString("game", ""));
            if (i == null) toast("Elige un juego"); else startActivity(i);
        });
        action("Cerrar apps en segundo plano", v -> sh("am kill-all"));
        action("Animaciones rápidas", v -> animations("0.5"));
        action("Animaciones normales", v -> animations("1"));
    }

    private void animations(String v) {
        sh("settings put global window_animation_scale " + v + " && settings put global transition_animation_scale " + v
                + " && settings put global animator_duration_scale " + v);
    }

    private void gameAction(String title, String command) {
        action(title, v -> {
            String g = prefs.getString("game", "");
            if (!g.matches("[A-Za-z0-9_.]+")) toast("Elige un juego"); else sh(command + g);
        });
    }

    private void show(int n) {
        page.removeAllViews();
        page.setAlpha(0);
        page.animate().alpha(1).setDuration(220).start();
        stats = null;
        if (n == 0) macros(); else if (n == 1) screen(); else if (n == 2) mouse(); else if (n == 3) games(); else status();
    }

    private void macros() {
        Switch on = new Switch(this);
        on.setText("Macros activas");
        on.setTextColor(Color.WHITE);
        on.setChecked(prefs.getBoolean("on", false));
        on.setOnCheckedChangeListener((v, c) -> prefs.edit().putBoolean("on", c).apply());
        page.addView(on);
        note("Una macro por línea:\nToque: TECLA = x,y,espera_ms\nDeslizar: TECLA = x,y,x2,y2,duración,espera\nRepetir: TECLA*5 = ...\nSepara los pasos con ;\n\nEjemplo: F = 900,500,0 ; 1100,500,120\n\nPara ver coordenadas activa \"Ubicación del puntero\" en Opciones de desarrollador. Algunos juegos prohíben las macros y pueden suspender tu cuenta.");
        EditText box = input(prefs.getString("macros", ""), "F = 900,500,0");
        box.setMinLines(5);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        page.addView(box);
        action("Guardar macros", v -> {
            try {
                int c = Macro.parse(box.getText().toString()).size();
                prefs.edit().putString("macros", box.getText().toString()).apply();
                toast(c + " macro(s) guardadas");
            } catch (IllegalArgumentException e) { toast(e.getMessage()); }
        });
        action("Dar todos los permisos con Shizuku", v -> grantAll());
        action("Activar accesibilidad a mano", v -> open(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    private void screen() {
        note("Se aplica con Shizuku. Si no confirmas en 15 segundos, la pantalla vuelve sola a su estado original.");
        EditText w = number("Ancho (ej. 720)"), h = number("Alto (ej. 1600)"), d = number("Densidad DPI de pantalla (ej. 320)");
        page.addView(w); page.addView(h); page.addView(d);
        action("Probar resolución", v -> {
            int x = value(w), y = value(h), z = value(d);
            if (x < 480 || x > 4000 || y < 480 || y > 4000 || z < 120 || z > 640) {
                toast("Usa ancho/alto 480-4000 y densidad 120-640"); return;
            }
            if (shell == null) { toast("Primero conecta Shizuku"); connect(true); return; }
            call(sv -> sv.tryDisplay(x, y, z));
            AlertDialog dialog = new AlertDialog.Builder(this).setTitle("¿Conservar resolución?")
                    .setMessage("Se restaurará en 15 segundos.")
                    .setPositiveButton("Conservar", (a, b) -> call(sv -> { sv.keepDisplay(); return "Guardada"; }))
                    .setNegativeButton("Restaurar", (a, b) -> restore()).show();
            ui.postDelayed(dialog::dismiss, 14000);
        });
        action("Restaurar pantalla original", v -> restore());
        note("Tasa de refresco (solo en pantallas y fabricantes compatibles)");
        for (int hz : new int[]{60, 90, 120, 144})
            action(hz + " Hz", v -> sh("settings put system min_refresh_rate " + hz
                    + " && settings put system peak_refresh_rate " + hz));
        action("Refresco automático", v -> sh("settings delete system min_refresh_rate; settings delete system peak_refresh_rate"));
    }

    private void restore() {
        call(s -> { s.keepDisplay(); return s.run("wm size reset && wm density reset"); });
    }

    private void mouse() {
        note("El DPI físico del mouse solo se cambia con su botón DPI o el programa del fabricante. Lo que sí se ajusta en Android es la velocidad del puntero, de -7 a 7.");
        TextView val = label("Velocidad: 0", 18, CYAN);
        SeekBar bar = new SeekBar(this);
        bar.setMax(14); bar.setProgress(7);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { val.setText("Velocidad: " + (p - 7)); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        page.addView(val); page.addView(bar);
        action("Aplicar velocidad", v -> sh("settings put system pointer_speed " + (bar.getProgress() - 7)));
        action("Abrir ajustes del teléfono", v -> open(Settings.ACTION_SETTINGS));
    }

    private void status() {
        stats = label("", 16, Color.WHITE);
        page.addView(stats);
        refresh();
        action("Actualizar", v -> refresh());
        action("Ahorro de batería (desactívalo para jugar)", v -> open(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        action("Permiso de No molestar", v -> open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        action("Alternar No molestar", v -> {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (!nm.isNotificationPolicyAccessGranted()) { toast("Primero concede el permiso"); return; }
            boolean off = nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL;
            nm.setInterruptionFilter(off ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    : NotificationManager.INTERRUPTION_FILTER_ALL);
            toast(off ? "No molestar activado" : "No molestar desactivado");
        });
    }

    private void refresh() {
        if (stats == null) return;
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        int bat = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        stats.setText("RAM libre: " + m.availMem / 1048576 + " MB de " + m.totalMem / 1048576
                + " MB\nBatería: " + bat + "%\nPantalla: " + getResources().getDisplayMetrics().widthPixels
                + " x " + getResources().getDisplayMetrics().heightPixels);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private TextView label(String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private void note(String s) {
        TextView t = label(s, 14, Color.rgb(190, 200, 230)); t.setPadding(0, dp(8), 0, dp(12)); page.addView(t);
    }
    private Button button(String s, int color, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        GradientDrawable g = new GradientDrawable(); g.setColor(Color.argb(40, 255, 255, 255));
        g.setCornerRadius(dp(14)); g.setStroke(dp(1), color);
        b.setBackground(g); b.setOnClickListener(l); return b;
    }
    private void action(String s, View.OnClickListener l) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12);
        page.addView(button(s, CYAN, l), p);
    }
    private EditText input(String text, String hint) {
        EditText e = new EditText(this); e.setText(text); e.setHint(hint);
        e.setTextColor(Color.WHITE); e.setHintTextColor(Color.GRAY); return e;
    }
    private EditText number(String hint) { EditText e = input("", hint); e.setInputType(InputType.TYPE_CLASS_NUMBER); return e; }
    private int value(EditText e) {
        try { return Integer.parseInt(e.getText().toString()); } catch (NumberFormatException x) { return -1; }
    }
    private void open(String a) {
        try { startActivity(new Intent(a)); } catch (ActivityNotFoundException e) { toast("No disponible en este teléfono"); }
    }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
