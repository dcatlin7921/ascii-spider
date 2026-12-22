package com.dave.asciispider;

import static com.dave.asciispider.Prefs.Key.*;

import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.ViewConfiguration;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * A display owns its EGL context and deadlines. Applied displays share a single
 * clock. A trial in a preview never changes statistics or stirs the live spider.
 */
final class SpiderLoop implements Runnable {
    private static final String TAG = "AsciiSpider";
    private static final Scene LIVE = new Scene();
    private static int viewers;
    private final Context app;
    private final boolean applied;
    private final Scene scene;
    private final SharedPreferences prefs;
    private final HandlerThread thread = new HandlerThread("Spider GL");
    private final Handler worker;
    private final SpiderArt art = new SpiderArt();
    private final GlWindow gl = new GlWindow();
    private final Frame frame = new Frame();
    private final Rect insets = new Rect();
    private final int slop;
    private final PowerManager power;
    private final KeyguardManager keyguard;
    private final Display display;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> refresh();
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) { refresh(); }
    };
    private Surface surface;
    private boolean shown, running, frozen, dirty = true, inner, touch, counter, particles;
    private int width, height, profile = -1, detail, fps, retry = 125;
    private int frames;
    private String measured = "";
    private long deadline, powerAt, measuredAt, postedAt;
    private float startX, startY;
    private boolean dragging;
    private long lastTap;
    private final java.util.function.Consumer<Boolean> trouble;
    private boolean failed;
    private volatile boolean closing;

    SpiderLoop(Context c, Display display, boolean applied, java.util.function.Consumer<Boolean> trouble) {
        app = c.getApplicationContext();
        this.display = display;
        this.applied = applied;
        this.trouble = trouble;
        scene = applied ? LIVE : new Scene();
        prefs = Prefs.of(app);
        power = app.getSystemService(PowerManager.class);
        keyguard = app.getSystemService(KeyguardManager.class);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        thread.start();
        worker = new Handler(thread.getLooper());
        prefs.registerOnSharedPreferenceChangeListener(listener);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        // Only system broadcasts. Registration spans exactly the surface owner's life.
        app.registerReceiver(screen, filter);
        if (applied) worker.post(this::restore);
    }

    private void restore() {
        synchronized (scene) {
            if (scene.time != 0 || viewers != 0) return;
            SharedPreferences p = app.getSharedPreferences("state", Context.MODE_PRIVATE);
            scene.mode(MODE.get(prefs));
            if (p.contains("time")) scene.resumeAt(p.getFloat("time", 0), p.getFloat("x", 0),
                    p.getFloat("y", 0), p.getFloat("angle", 0));
        }
    }

    void attach(Surface s, int w, int h) {
        worker.post(() -> {
            if (s != surface || width != w || height != h) {
                gl.close();
                postedAt = 0;
            }
            surface = s;
            width = w;
            height = h;
            update(true);
        });
    }

    void visible(boolean value) {
        worker.post(() -> {
            if (shown == value) return;
            shown = value;
            update(false);
        });
    }

    void insets(Rect padding) {
        worker.post(() -> {
            if (insets.equals(padding)) return;
            insets.set(padding);
            update(true);
        });
    }

    void profile(int value) {
        worker.post(() -> { profile = value; update(true); });
    }

    void freeze(boolean value) {
        worker.post(() -> { frozen = value; update(true); });
    }

    void refresh() {
        worker.post(() -> update(false));
    }

    private boolean active() {
        return shown && !frozen && surface != null && width > 0 && height > 0
                && power.isInteractive() && !(applied && LOCK.on(prefs) && keyguard.isKeyguardLocked());
    }

    private void update(boolean initial) {
        worker.removeCallbacks(this);
        dirty = true;
        setRunning(active());
        deadline = 0;
        retry = 125;
        if (running || (surface != null && (initial || frozen))) draw();
    }

    private void setRunning(boolean value) {
        if (running == value) return;
        running = value;
        measuredAt = 0;
        frames = 0;
        synchronized (scene) {
            if (!applied) {
                scene.pause();
            } else if (value && ++viewers == 1) {
                scene.pause();
                SpiderStats.begin(app);
            } else if (!value && --viewers == 0) {
                scene.pause();
                SpiderStats.end();
                app.getSharedPreferences("state", Context.MODE_PRIVATE).edit()
                        .putFloat("time", (float) scene.time).putFloat("x", (float) scene.x)
                        .putFloat("y", (float) scene.y).putFloat("angle", (float) scene.angle).apply();
            }
        }
        if (applied) Log.d(TAG, value ? "Applied animation active" : "Applied animation paused");
    }

    private void configure() {
        inner = profile < 0 ? (double)Math.min(width, height) / Math.max(width, height) >= .70
                : profile == 1;
        Prefs.Key[] layout = inner ? Prefs.INNER : Prefs.COVER;
        boolean safe = layout[4].on(prefs);
        if (profile == Frame.SWATCH) frame.swatch(width, height);
        else frame.set(width, height, safe ? insets.left : 0, safe ? insets.top : 0,
                    safe ? insets.right : 0, safe ? insets.bottom : 0, layout[0].get(prefs),
                    layout[1].get(prefs), layout[2].on(prefs), layout[3].on(prefs));
        detail = DETAIL.get(prefs);
        touch = TOUCH.on(prefs);
        particles = PARTICLES.on(prefs);
        counter = COUNTER.on(prefs);
        Process.setThreadPriority(PRIORITY.on(prefs) ? Process.THREAD_PRIORITY_BACKGROUND
                : Process.THREAD_PRIORITY_DEFAULT);
        synchronized (scene) {
            scene.mode(MODE.get(prefs));
            scene.reduced = REDUCE.on(prefs) || !ValueAnimator.areAnimatorsEnabled();
        }
        fps = Prefs.cap(app, prefs, display != null ? display.getRefreshRate() : 60f);
        gl.sprites.configure(prefs);
        dirty = false;
        powerAt = SystemClock.uptimeMillis() + 2000;
    }

    @Override public void run() {
        if (SystemClock.uptimeMillis() >= powerAt) {
            setRunning(active());
            dirty = true;
        }
        if (running) draw();
    }

    private void draw() {
        if (closing || surface == null || width <= 0 || height <= 0) return;
        worker.removeCallbacks(this);
        try {
            if (!surface.isValid()) throw new IllegalStateException("Surface unavailable");
            if (!gl.ready()) {
                gl.open(surface);
                dirty = true;
            }
            if (dirty) configure();
            long now, rendered;
            synchronized (scene) {
                now = System.nanoTime();
                int jumps = scene.jumps, bites = scene.bites;
                if (running) {
                    if (!applied || viewers == 1) scene.bounds(frame);
                    scene.advance(now);
                }
                if (applied) {
                    if (jumps != scene.jumps) SpiderStats.jump();
                    for (int i = bites; i < scene.bites; i++) SpiderStats.bite();
                }
                rendered = System.nanoTime();
                gl.sprites.begin(scene);
                art.render(gl.sprites, scene, frame, detail, particles);
            }
            if (counter && running) drawCounter(now);
            if (closing) return;
            gl.sprites.flush(width, height);
            gl.present();
            postedAt = System.nanoTime();
            if (applied && running) SpiderStats.frame(now, rendered - now, postedAt - rendered, width, height, inner);
            retry = 125;
            if (failed && trouble != null) trouble.accept(false);
            failed = false;
        } catch (RuntimeException failure) {
            gl.close();
            Log.w(TAG, "Draw failed, next visible retry in " + retry + " ms", failure);
            if (!failed && trouble != null) trouble.accept(true);
            failed = true;
            if (running) worker.postDelayed(this, retry);
            retry = Math.min(4000, retry * 2);
            return;
        }
        if (running) {
            long now = System.nanoTime(), period = 1_000_000_000L / fps;
            if (deadline == 0) deadline = now;
            deadline += period;
            if (deadline < now - period) deadline = now;
            worker.postDelayed(this, Math.max(1, (deadline - now + 500_000) / 1_000_000));
        }
    }

    private void drawCounter(long now) {
        if (measuredAt == 0) { measuredAt = now; measured = ""; }
        if (now - measuredAt >= 1_000_000_000L) {
            measured = Math.round(frames * 1e9 / (now - measuredAt)) + " fps";
            measuredAt = now;
            frames = 0;
        }
        frames++;
        double font = Math.min(width, height) * .038;
        for (int i = 0; i < measured.length(); i++) {
            char ch = measured.charAt(i);
            if (ch != ' ') gl.sprites.glyph(width * .06 + i * font * .65, Math.max(frame.top + font, height * .205),
                    font, ch, 0xffebd4, .9);
        }
    }

    void input(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> { startX = x; startY = y; dragging = false; }
            case MotionEvent.ACTION_MOVE -> {
                if (Math.hypot(x - startX, y - startY) > slop) dragging = true;
                if (dragging) worker.post(() -> interact(x, y, false));
            }
            case MotionEvent.ACTION_UP -> {
                if (!dragging && Math.hypot(x - startX, y - startY) <= slop) tap(x, y);
            }
            case MotionEvent.ACTION_CANCEL -> dragging = true;
        }
    }

    void tap(float x, float y) {
        // A launcher can send COMMAND_TAP and ACTION_UP for a single gesture.
        long now = SystemClock.uptimeMillis();
        if (now - lastTap < 85) return;
        lastTap = now;
        worker.post(() -> interact(x, y, true));
    }

    private void interact(float x, float y, boolean tap) {
        if (!running || !touch) return;
        double u = (x - frame.cx) / frame.rx, v = (y - frame.cy) / frame.ry;
        synchronized (scene) {
            if (!tap) scene.aim(u, v);
            else {
                scene.tap(u, v);
                if (applied) SpiderStats.tap();
            }
        }
    }

    void redraw() {
        long request = System.nanoTime();
        // A new surface may need the UI transaction to finish before EGL can
        // present. Queue the request on its owner without blocking that transaction.
        worker.post(() -> { if (postedAt < request) draw(); });
    }

    private void releaseSurface() {
        worker.removeCallbacks(this);
        setRunning(false);
        surface = null;
        gl.close();
    }

    void detach() {
        // A wallpaper surface belongs to the system and must be returned synchronously.
        sync(this::releaseSurface);
    }

    private void stopListening() {
        closing = true;
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        app.unregisterReceiver(screen);
    }

    void closePreview(Runnable releaseTexture) {
        stopListening();
        worker.removeCallbacksAndMessages(null);
        worker.post(() -> {
            try {
                releaseSurface();
            } finally {
                releaseTexture.run();
                thread.quitSafely();
            }
        });
    }

    void close() {
        stopListening();
        detach();
        thread.quitSafely();
    }

    private void sync(Runnable task) {
        CountDownLatch done = new CountDownLatch(1);
        if (!worker.post(() -> {
            try { task.run(); }
            finally { done.countDown(); }
        })) return;
        try {
            if (!done.await(1, TimeUnit.SECONDS)) Log.w(TAG, "EGL release timed out");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
