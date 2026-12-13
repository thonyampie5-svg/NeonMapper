package com.whiskymaper.app;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Corre dentro de Shizuku (uid shell): lee teclado/mando e inyecta toques multitáctiles. */
public class Engine extends IEngine.Stub {
    private final Object lock = new Object();
    private final LinkedHashMap<Integer, float[]> pointers = new LinkedHashMap<>();
    private final Set<Integer> keys = new HashSet<>();
    private final Set<String> readers = new HashSet<>();
    private final Map<String, Pad> pads = new HashMap<>();
    private final Set<Integer> turbo = new HashSet<>();
    private Profile profile = new Profile();
    private final Set<Integer> looking = new HashSet<>();
    private final Map<Integer, Integer> turn = new HashMap<>();
    private int width = 1, height = 1;
    private volatile boolean running, listening;
    private volatile int lastKey;
    private float lx, ly, rx, ry, hatX, hatY;
    private long downTime;
    private Object inputManager;
    private Method inject;

    private static final class Pad {
        final Map<Integer, int[]> axes = new HashMap<>();
    }

    public Engine() {
        Thread ticker = new Thread(this::tick, "wm-tick");
        ticker.setDaemon(true);
        ticker.start();
        Thread scanner = new Thread(() -> {
            while (true) {
                if (running || listening) scan();
                SystemClock.sleep(2500);
            }
        }, "wm-scan");
        scanner.setDaemon(true);
        scanner.start();
    }

    @Override public void destroy() { stop(); System.exit(0); }

    @Override public String exec(String command) {
        try {
            Process p = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            p.waitFor();
            return out.toString();
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    @Override public String start(String config, int w, int h) {
        synchronized (lock) {
            releaseAll();
            profile = Profile.parse(config);
            turn.clear();
            width = Math.max(1, w);
            height = Math.max(1, h);
            try {
                prepareInjector();
            } catch (Exception e) {
                return "Inyección no disponible: " + e.getClass().getSimpleName();
            }
            listening = false;
            running = true;
        }
        scan();
        synchronized (lock) {
            return readers.isEmpty() ? "Sin teclado ni mando conectado" : "Motor activo (" + readers.size() + " entradas)";
        }
    }

    @Override public void stop() {
        synchronized (lock) {
            running = false;
            listening = false;
            releaseAll();
        }
    }

    @Override public void listen() {
        synchronized (lock) {
            running = false;
            releaseAll();
            lastKey = 0;
            listening = true;
        }
        scan();
    }

    @Override public int takeKey() {
        int k = lastKey;
        lastKey = 0;
        return k;
    }

    /** Botones flotantes en pantalla (turbo y macro). */
    @Override public void press(int index, boolean down) {
        synchronized (lock) {
            if (running && index >= 0 && index < profile.controls.size()) act(index, profile.controls.get(index), down);
        }
    }

    // ---------- entrada ----------

    private void scan() {
        String path = null;
        Pad pad = new Pad();
        boolean wanted = false;
        String section = "";
        for (String raw : (exec("getevent -p") + "\nadd device 0: end").split("\n")) {
            String line = raw.trim();
            if (line.startsWith("add device")) {
                if (path != null && wanted) open(path, pad);
                int at = line.indexOf("/dev/");
                path = at < 0 ? null : line.substring(at).trim();
                pad = new Pad();
                wanted = false;
                section = "";
                continue;
            }
            int colon = line.indexOf("):");
            if (colon > 0) {
                section = line.substring(0, 3);
                line = line.substring(colon + 2).trim();
            } else if (line.startsWith("name:") || line.startsWith("events:") || line.startsWith("input props:")) {
                section = "";
            }
            if (section.equals("KEY")) {
                for (String code : line.split("\\s+")) {
                    // teclado (KEY_W = 0x11) o mando (BTN_SOUTH = 0x130)
                    if (code.equals("0011") || code.equals("0130")) wanted = true;
                }
            } else if (section.equals("ABS") && line.contains("min ")) {
                try {
                    int code = Integer.parseInt(line.substring(0, 4), 16);
                    int min = Integer.parseInt(line.split("min ")[1].split(",")[0].trim());
                    int max = Integer.parseInt(line.split("max ")[1].split(",")[0].trim());
                    pad.axes.put(code, new int[]{min, max});
                } catch (RuntimeException ignored) { }
            }
        }
    }

    private void open(String path, Pad pad) {
        synchronized (lock) {
            if (!readers.add(path)) return;
            pads.put(path, pad);
        }
        Thread t = new Thread(() -> read(path, pad), "wm-read");
        t.setDaemon(true);
        t.start();
    }

    private void read(String path, Pad pad) {
        int size = android.os.Process.is64Bit() ? 24 : 16;
        byte[] buf = new byte[size];
        try (DataInputStream in = new DataInputStream(new FileInputStream(new File(path)))) {
            while (true) {
                in.readFully(buf);
                ByteBuffer b = ByteBuffer.wrap(buf).order(ByteOrder.nativeOrder());
                int type = b.getShort(size - 8) & 0xffff;
                int code = b.getShort(size - 6) & 0xffff;
                int value = b.getInt(size - 4);
                synchronized (lock) {
                    if (type == 1 && value != 2) key(code, value == 1);
                    else if (type == 3) axis(pad, code, value);
                }
            }
        } catch (Exception ignored) {
            synchronized (lock) {
                readers.remove(path);
                pads.remove(path);
                releaseAll();
            }
        }
    }

    private void axis(Pad pad, int code, int value) {
        if (code == 16 || code == 17) {
            float old = code == 16 ? hatX : hatY;
            if (code == 16) hatX = value; else hatY = value;
            int neg = code == 16 ? 546 : 544, pos = code == 16 ? 547 : 545;
            if (old < 0) key(neg, false);
            if (old > 0) key(pos, false);
            if (value < 0) key(neg, true);
            if (value > 0) key(pos, true);
            return;
        }
        int[] range = pad.axes.get(code);
        if (range == null || range[1] <= range[0]) return;
        float unit = (value - range[0]) / (float) (range[1] - range[0]);
        float v = unit * 2f - 1f;
        boolean gasBrake = pad.axes.containsKey(9) || pad.axes.containsKey(10);
        boolean rxry = !gasBrake && pad.axes.containsKey(3) && pad.axes.containsKey(4);
        if (code == 0) lx = v;
        else if (code == 1) ly = v;
        else if (code == (rxry ? 3 : 2)) rx = v;
        else if (code == (rxry ? 4 : 5)) ry = v;
        else {
            // gatillos analógicos
            int key = 0;
            if (code == 10 || (rxry && code == 2)) key = 312;
            if (code == 9 || (rxry && code == 5)) key = 313;
            if (key != 0) {
                boolean down = unit > 0.35f;
                if (down != keys.contains(key)) key(key, down);
            }
        }
    }

    private void key(int code, boolean down) {
        boolean changed = down ? keys.add(code) : keys.remove(code);
        if (!changed) return;
        if (down && listening) lastKey = code;
        if (!running) return;
        for (int i = 0; i < profile.controls.size(); i++) {
            Profile.Control c = profile.controls.get(i);
            if (c.key == code && c.type != Profile.STICK && c.type != Profile.CAMERA) act(i, c, down);
        }
    }

    // ---------- acciones ----------

    private void act(int index, Profile.Control c, boolean down) {
        int id = 100 + index;
        float x = c.x * width, y = c.y * height;
        switch (c.type) {
            case Profile.TAP:
                if (down) touchDown(id, x, y); else touchUp(id);
                break;
            case Profile.TURBO:
                if (down) turbo.add(index);
                else { turbo.remove(index); touchUp(id); }
                break;
            case Profile.MACRO:
                if (down) macro(index, c);
                break;
            case Profile.SWIPE:
                if (down) swipe(id, x, y, y - c.size * height);
                break;
            case Profile.ZOOM:
                // cada pulsación alterna acercar y alejar
                if (down) pinch(index, x, y, c.size * height, turn.merge(index, 1, Integer::sum) % 2 == 1);
                break;
            case Profile.ORDER:
                if (down && !c.steps.isEmpty()) {
                    int n = turn.merge(index, 1, Integer::sum) - 1;
                    float[] s = c.steps.get(n % c.steps.size());
                    touchDown(id, s[0] * width, s[1] * height);
                } else if (!down) touchUp(id);
                break;
            case Profile.LOOK:
                if (down) looking.add(index);
                else { looking.remove(index); touchUp(id); }
                break;
            default:
                break;
        }
    }

    private void pinch(int index, float x, float y, float radius, boolean out) {
        final Profile p = profile;
        final int a = 100 + index, b = 400 + index;
        final float from = out ? radius * .25f : radius, to = out ? radius : radius * .25f;
        new Thread(() -> {
            synchronized (lock) {
                if (!running || p != profile || pointers.containsKey(a)) return;
                touchDown(a, x - from, y);
                touchDown(b, x + from, y);
            }
            for (int i = 1; i <= 10; i++) {
                SystemClock.sleep(8);
                float r = from + (to - from) * i / 10f;
                synchronized (lock) {
                    touchMove(a, x - r, y);
                    touchMove(b, x + r, y);
                }
            }
            synchronized (lock) {
                touchUp(b);
                touchUp(a);
            }
        }, "wm-zoom").start();
    }

    private void macro(int index, Profile.Control c) {
        final Profile p = profile;
        final List<float[]> steps = new ArrayList<>(c.steps);
        new Thread(() -> {
            int n = 0;
            for (float[] s : steps) {
                int id = 200 + index * 16 + (n++ % 16);
                synchronized (lock) {
                    if (!running || p != profile) return;
                    touchDown(id, s[0] * width, s[1] * height);
                }
                SystemClock.sleep(28);
                synchronized (lock) { touchUp(id); }
                SystemClock.sleep((long) s[2]);
            }
        }, "wm-macro").start();
    }

    private void swipe(int id, float x, float y, float toY) {
        final Profile p = profile;
        new Thread(() -> {
            synchronized (lock) {
                if (!running || p != profile) return;
                touchDown(id, x, y);
            }
            for (int i = 1; i <= 8; i++) {
                SystemClock.sleep(8);
                synchronized (lock) { touchMove(id, x, y + (toY - y) * i / 8f); }
            }
            synchronized (lock) { touchUp(id); }
        }, "wm-swipe").start();
    }

    private void tick() {
        float camX = 0, camY = 0;
        long frame = 0;
        while (true) {
            SystemClock.sleep(running ? 8 : 40);
            frame++;
            synchronized (lock) {
                if (!running) continue;
                for (int i = 0; i < profile.controls.size(); i++) {
                    Profile.Control c = profile.controls.get(i);
                    int id = 100 + i;
                    float cx = c.x * width, cy = c.y * height, radius = c.size * height;
                    if (c.type == Profile.STICK) {
                        float dx = (keys.contains(32) || keys.contains(547) ? 1 : 0) - (keys.contains(30) || keys.contains(546) ? 1 : 0);
                        float dy = (keys.contains(31) || keys.contains(545) ? 1 : 0) - (keys.contains(17) || keys.contains(544) ? 1 : 0);
                        if (dx == 0 && dy == 0 && Math.hypot(lx, ly) > 0.16) { dx = lx; dy = ly; }
                        float len = (float) Math.hypot(dx, dy);
                        if (len > 1) { dx /= len; dy /= len; }
                        if (len > 0) {
                            if (!pointers.containsKey(id)) touchDown(id, cx, cy);
                            else touchMove(id, cx + dx * radius, cy + dy * radius);
                        } else touchUp(id);
                    } else if (c.type == Profile.CAMERA || c.type == Profile.LOOK) {
                        boolean active = c.type == Profile.LOOK ? looking.contains(i) : looking.isEmpty();
                        if (!active) { touchUp(id); continue; }
                        float ax = (keys.contains(106) ? 1 : 0) - (keys.contains(105) ? 1 : 0);
                        float ay = (keys.contains(108) ? 1 : 0) - (keys.contains(103) ? 1 : 0);
                        if (ax == 0 && ay == 0 && Math.hypot(rx, ry) > 0.14) {
                            float mag = (float) Math.min(1, Math.hypot(rx, ry));
                            ax = rx * (0.45f + 0.55f * mag);
                            ay = ry * (0.45f + 0.55f * mag);
                        }
                        if (ax == 0 && ay == 0) { touchUp(id); continue; }
                        if (!pointers.containsKey(id)) {
                            camX = cx;
                            camY = cy;
                            touchDown(id, camX, camY);
                            continue;
                        }
                        camX += ax * profile.sensX * height * 0.011f;
                        camY += ay * profile.sensY * height * 0.011f;
                        if (Math.hypot(camX - cx, camY - cy) > radius) touchUp(id);
                        else touchMove(id, camX, camY);
                    } else if (c.type == Profile.TURBO && turbo.contains(i) && frame % 4 == 0) {
                        if (pointers.containsKey(id)) touchUp(id); else touchDown(id, cx, cy);
                    }
                }
            }
        }
    }

    // ---------- inyección ----------

    private void prepareInjector() throws Exception {
        if (inject != null) return;
        Class<?> cls;
        try {
            cls = Class.forName("android.hardware.input.InputManagerGlobal");
        } catch (ClassNotFoundException e) {
            cls = Class.forName("android.hardware.input.InputManager");
        }
        inputManager = cls.getMethod("getInstance").invoke(null);
        inject = cls.getMethod("injectInputEvent", InputEvent.class, int.class);
    }

    private void touchDown(int id, float x, float y) {
        if (pointers.containsKey(id) || pointers.size() >= 10) return;
        if (pointers.isEmpty()) downTime = SystemClock.uptimeMillis();
        pointers.put(id, new float[]{x, y});
        int index = pointers.size() - 1;
        send(index == 0 ? MotionEvent.ACTION_DOWN
                : MotionEvent.ACTION_POINTER_DOWN | (index << MotionEvent.ACTION_POINTER_INDEX_SHIFT));
    }

    private void touchMove(int id, float x, float y) {
        float[] p = pointers.get(id);
        if (p == null || (p[0] == x && p[1] == y)) return;
        p[0] = x;
        p[1] = y;
        send(MotionEvent.ACTION_MOVE);
    }

    private void touchUp(int id) {
        if (!pointers.containsKey(id)) return;
        int index = new ArrayList<>(pointers.keySet()).indexOf(id);
        send(pointers.size() == 1 ? MotionEvent.ACTION_UP
                : MotionEvent.ACTION_POINTER_UP | (index << MotionEvent.ACTION_POINTER_INDEX_SHIFT));
        pointers.remove(id);
    }

    private void releaseAll() {
        turbo.clear();
        looking.clear();
        for (Integer id : new ArrayList<>(pointers.keySet())) touchUp(id);
    }

    private void send(int action) {
        int n = pointers.size();
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
        int i = 0;
        // el id de puntero debe ser estable y pequeño
        for (Map.Entry<Integer, float[]> e : pointers.entrySet()) {
            float[] p = e.getValue();
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = pointerId(e.getKey());
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = p[0];
            coords[i].y = p[1];
            coords[i].pressure = 1f;
            coords[i].size = 1f;
            i++;
        }
        MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, n, props, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            inject.invoke(inputManager, event, 0);
        } catch (Exception ignored) {
        } finally {
            event.recycle();
        }
        ids.keySet().retainAll(pointers.keySet());
    }

    private final Map<Integer, Integer> ids = new HashMap<>();

    private int pointerId(int key) {
        Integer known = ids.get(key);
        if (known != null) return known;
        int free = 0;
        while (ids.containsValue(free)) free++;
        ids.put(key, free);
        return free;
    }
}
