package com.darkcat.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ = 7, REVERT_SECONDS = 15;
    private static final int ACCENT = Color.parseColor("#19C99B");

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final StringBuilder log = new StringBuilder();
    private SharedPreferences prefs;
    private IWmService service;
    private int[] nativeSize;
    private boolean dark, stretch, binding, capturing;
    private int progress;
    private TextView factorView, nativeView, projView, statusView;
    private Button activate, restore, captureButton;
    private AlertDialog confirmDialog;
    private CountDownTimer countdown;

    private final Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
            new ComponentName("com.darkcat.app", WmService.class.getName()))
            .daemon(false).processNameSuffix("wm").version(1);

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            service = IWmService.Stub.asInterface(b);
            note("service connected");
            call(() -> service.readSize(), out -> {
                nativeSize = Projection.parseNative(out);
                refresh();
            });
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            service = null; binding = false; refresh();
        }
    };

    private final Shizuku.OnBinderReceivedListener received = this::connect;
    private final Shizuku.OnBinderDeadListener dead = () -> { service = null; binding = false; refresh(); };
    private final Shizuku.OnRequestPermissionResultListener permission = (code, result) -> { connect(); refresh(); };

    @Override protected void attachBaseContext(Context base) {
        String lang = base.getSharedPreferences("darkcat", MODE_PRIVATE).getString("lang", "es");
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.setLocale(new Locale(lang));
        super.attachBaseContext(base.createConfigurationContext(c));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("darkcat", MODE_PRIVATE);
        dark = prefs.getBoolean("dark", true);
        stretch = prefs.getBoolean("stretch", true);
        progress = prefs.getInt("progress", 14);
        build();
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addBinderDeadListener(dead);
        Shizuku.addRequestPermissionResultListener(permission);
    }

    @Override protected void onResume() { super.onResume(); connect(); refresh(); }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeBinderDeadListener(dead);
        Shizuku.removeRequestPermissionResultListener(permission);
        if (countdown != null) countdown.cancel();
        if (confirmDialog != null) confirmDialog.dismiss();
        // Si queda una prueba sin confirmar, destroy() restaura la pantalla
        if (binding) try { Shizuku.unbindUserService(args, connection, true); } catch (Exception ignored) {}
        io.shutdown();
        super.onDestroy();
    }

    private boolean running() {
        try { return Shizuku.pingBinder() && !Shizuku.isPreV11(); } catch (Exception e) { return false; }
    }

    private boolean granted() {
        return running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    }

    private void connect() {
        if (granted() && service == null && !binding) {
            try { binding = true; Shizuku.bindUserService(args, connection); }
            catch (Exception e) { binding = false; note(e.toString()); }
        }
        refresh();
    }

    private void authorize() {
        if (!running()) {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) startActivity(i); else toast(getString(R.string.need_shizuku));
        } else if (!granted()) {
            Shizuku.requestPermission(REQ);
        } else connect();
    }

    private double factor() { return (101 + progress) / 100.0; }

    private void refresh() {
        if (factorView == null) return;
        factorView.setText(String.format(Locale.US, "%.2fx", factor()));
        if (nativeSize == null) {
            nativeView.setText("—"); projView.setText("—");
        } else {
            int[] p = Projection.compute(nativeSize, factor(), stretch);
            nativeView.setText(nativeSize[0] + " × " + nativeSize[1]);
            projView.setText(p[0] + " × " + p[1]);
        }
        statusView.setText(!running() ? R.string.shizuku_off : !granted() ? R.string.shizuku_ask : R.string.shizuku_ok);
        boolean ready = granted() && service != null && nativeSize != null;
        activate.setEnabled(ready);
        restore.setEnabled(granted() && service != null);
        activate.setAlpha(ready ? 1f : .4f);
    }

    private void apply() {
        if (service == null || nativeSize == null) return;
        int[] p = Projection.compute(nativeSize, factor(), stretch);
        note("apply " + p[0] + "x" + p[1]);
        call(() -> service.apply(p[0], p[1], REVERT_SECONDS), out -> {
            if (out.startsWith("ERROR")) { toast(out); return; }
            askToKeep();
        });
    }

    private void askToKeep() {
        confirmDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.keep_title)
                .setMessage(getString(R.string.keep_msg, REVERT_SECONDS))
                .setCancelable(false)
                .setPositiveButton(R.string.keep, (d, w) -> {
                    countdown.cancel();
                    call(() -> { service.confirm(); return ""; }, o -> note("confirmed"));
                })
                .setNegativeButton(R.string.restore, (d, w) -> { countdown.cancel(); reset(); })
                .show();
        countdown = new CountDownTimer(REVERT_SECONDS * 1000L, 1000) {
            @Override public void onTick(long ms) { confirmDialog.setMessage(getString(R.string.keep_msg, (int) (ms / 1000) + 1)); }
            @Override public void onFinish() { confirmDialog.dismiss(); note("auto revert"); }
        }.start();
    }

    private void reset() {
        if (service == null) return;
        call(() -> service.reset(), out -> { note("reset"); if (out.startsWith("ERROR")) toast(out); });
    }

    private interface Job { String run() throws Exception; }
    private interface Done { void accept(String out); }

    private void call(Job job, Done done) {
        io.execute(() -> {
            String result;
            try { result = job.run(); } catch (Exception e) { result = "ERROR: " + e; }
            final String out = result;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (out.startsWith("ERROR")) note(out);
                done.accept(out);
            });
        });
    }

    // ---------- Captura de problemas: solo eventos de esta app, y solo si el usuario la inicia ----------
    private void toggleCapture() {
        if (!capturing) {
            new AlertDialog.Builder(this).setTitle(R.string.capture).setMessage(R.string.capture_info)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.capture_start, (d, w) -> {
                        capturing = true; log.setLength(0);
                        note(Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE);
                        if (nativeSize != null) note("native " + nativeSize[0] + "x" + nativeSize[1]);
                        captureButton.setText(R.string.capture_stop);
                    }).show();
        } else {
            capturing = false;
            captureButton.setText(R.string.capture_start);
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, log.toString());
            startActivity(Intent.createChooser(i, getString(R.string.capture)));
        }
    }

    private void note(String s) {
        if (capturing) log.append(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date())).append(' ').append(s).append('\n');
    }

    // ---------- Interfaz ----------
    private void build() {
        int bg = Color.parseColor(dark ? "#0B0E11" : "#F3F6F7");
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = column();
        root.setPadding(dp(20), dp(24), dp(20), dp(24));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        root.addView(logo, new LinearLayout.LayoutParams(-1, dp(110)));
        TextView title = text("DARK CAT", 32, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = text(getString(R.string.subtitle), 13, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        LinearLayout main = card(root);
        main.addView(text(getString(R.string.multiplier), 12, true));
        factorView = text("", 44, true);
        main.addView(factorView);
        SeekBar bar = new SeekBar(this);
        bar.setMax(29);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { progress = v; prefs.edit().putInt("progress", v).apply(); refresh(); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        main.addView(bar);
        main.addView(text(getString(R.string.nativ), 12, false));
        nativeView = text("", 18, true);
        main.addView(nativeView);
        main.addView(text(getString(R.string.projection), 12, false));
        projView = text("", 18, true);
        main.addView(projView);
        activate = button(main, R.string.activate, v -> apply());
        restore = button(main, R.string.restore, v -> reset());

        LinearLayout shizuku = card(root);
        statusView = text("", 14, true);
        shizuku.addView(statusView);
        button(shizuku, R.string.authorize, v -> authorize());

        LinearLayout settings = card(root);
        settings.addView(text(getString(R.string.mode), 12, true));
        button(settings, stretch ? R.string.mode_stretch : R.string.mode_perf, v -> {
            stretch = !stretch;
            prefs.edit().putBoolean("stretch", stretch).apply();
            ((Button) v).setText(stretch ? R.string.mode_stretch : R.string.mode_perf);
            refresh();
        });
        Switch theme = new Switch(this);
        theme.setText(R.string.dark);
        theme.setTextColor(fg());
        theme.setChecked(dark);
        theme.setPadding(0, dp(14), 0, dp(6));
        theme.setOnCheckedChangeListener((b, on) -> { dark = on; prefs.edit().putBoolean("dark", on).apply(); build(); });
        settings.addView(theme);
        button(settings, R.string.language, v -> {
            String[] codes = {"es", "en", "pt"};
            new AlertDialog.Builder(this).setItems(new String[]{"Español", "English", "Português"}, (d, which) -> {
                prefs.edit().putString("lang", codes[which]).apply();
                recreate();
            }).show();
        });
        captureButton = button(settings, capturing ? R.string.capture_stop : R.string.capture_start, v -> toggleCapture());

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private int fg() { return Color.parseColor(dark ? "#EAF2F0" : "#101617"); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = column();
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(dark ? "#151B1F" : "#FFFFFF"));
        g.setCornerRadius(dp(18));
        c.setBackground(g);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(16);
        parent.addView(c, p);
        return c;
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(fg());
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(LinearLayout parent, int label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.parseColor("#04140F"));
        b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        parent.addView(b, p);
        return b;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
