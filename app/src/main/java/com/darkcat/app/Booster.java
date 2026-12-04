package com.darkcat.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/** Game Booster: acciones reales y reversibles. Informa de lo que el sistema acepto, sin prometer FPS. */
final class Booster {
    interface Result { void done(String message); }
    private interface Step { void run(Runnable next); }
    private interface Flag { void accept(boolean good); }

    static final String[] KEYS = {"bo_ram", "bo_dnd", "bo_perf", "bo_anim"};
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String[] ANIM = {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"};
    private static final List<String> OWNED = Arrays.asList("dnd", "global window_animation_scale",
            "global transition_animation_scale", "global animator_duration_scale");

    private Booster() {}

    static boolean enabled(Context c, String key) { return Ui.prefs(c).getBoolean(key, true); }
    static boolean active(Context c) { return Ui.prefs(c).getBoolean("boosted", false); }

    private static List<String> games(Context c) {
        return new ArrayList<>(new TreeSet<>(Ui.prefs(c).getStringSet("games", Collections.<String>emptySet())));
    }

    private static void line(StringBuilder b, String s) { if (b.length() > 0) b.append('\n'); b.append(s); }

    static void on(Context c, Result result) {
        final Shell shell = Shell.get();
        if (!shell.ready()) { result.done(c.getString(R.string.need_ready)); return; }
        final StringBuilder log = new StringBuilder();
        List<Step> steps = new ArrayList<>();
        if (enabled(c, "bo_ram")) steps.add(next -> {
            final long before = Ui.freeMb(c);
            shell.exec("kill_all", "", out -> MAIN.postDelayed(() -> {
                line(log, out.startsWith("ERROR") ? c.getString(R.string.bo_skip, c.getString(R.string.bo_ram))
                        : c.getString(R.string.boost_done, before, Ui.freeMb(c)));
                next.run();
            }, 1200));
        });
        if (enabled(c, "bo_dnd")) steps.add(next -> shell.dnd(c, true, out -> {
            line(log, out.startsWith("ERROR") ? c.getString(R.string.bo_skip, c.getString(R.string.bo_dnd))
                    : c.getString(R.string.bo_dnd_ok));
            next.run();
        }));
        if (enabled(c, "bo_perf")) steps.add(next -> {
            final List<String> list = games(c);
            if (list.isEmpty()) { next.run(); return; }
            final int[] ok = {0};
            perf(shell, list, 0, "game_perf", ok, () -> {
                line(log, c.getString(R.string.bo_perf_ok, ok[0], list.size()));
                next.run();
            });
        });
        if (enabled(c, "bo_anim")) steps.add(next -> anim(c, shell, 0, good -> {
            line(log, good ? c.getString(R.string.bo_anim_ok) : c.getString(R.string.bo_skip, c.getString(R.string.bo_anim)));
            next.run();
        }));
        run(steps, 0, () -> {
            Ui.prefs(c).edit().putBoolean("boosted", true).apply();
            result.done(log.toString());
        });
    }

    static void off(Context c, Result result) {
        final Shell shell = Shell.get();
        if (!shell.ready()) { result.done(c.getString(R.string.need_ready)); return; }
        perf(shell, games(c), 0, "game_std", new int[1], () -> shell.restoreOnly(c, OWNED, out -> {
            Ui.prefs(c).edit().putBoolean("boosted", false).apply();
            result.done(c.getString(out.startsWith("ERROR") ? R.string.failed : R.string.bo_off_done));
        }));
    }

    private static void run(List<Step> steps, int i, Runnable end) {
        if (i >= steps.size()) end.run(); else steps.get(i).run(() -> run(steps, i + 1, end));
    }

    private static void perf(Shell shell, List<String> pkgs, int i, String action, int[] ok, Runnable end) {
        if (i >= pkgs.size()) { end.run(); return; }
        shell.exec(action, pkgs.get(i), out -> {
            if (!out.startsWith("ERROR")) ok[0]++;
            perf(shell, pkgs, i + 1, action, ok, end);
        });
    }

    private static void anim(Context c, Shell shell, int i, Flag done) {
        if (i >= ANIM.length) { done.accept(true); return; }
        shell.put(c, "global", ANIM[i], "0.5", out -> {
            if (out.startsWith("ERROR")) done.accept(false); else anim(c, shell, i + 1, done);
        });
    }
}
