package com.dave.asciispider;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.Arrays;

final class SpiderStats {
    enum Counter {
        SESSIONS("sessions", "Visible sessions"),
        FRAMES("frames", "Frames drawn"),
        JUMPS("jumps", "Leaps"),
        BITES("bites", "Fang strikes"),
        TAPS("taps", "Tap interactions"),
        TIME("visibleMillis", "Time visible");

        final String key;
        final String label;

        Counter(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    record Size(int width, int height) { }

    record Measurements(int samples, double p50, double p95, double simMs,
                        double renderMs, double redrawFps, Size resolution,
                        Size innerScreen, Size coverScreen) { }

    private static final Counter[] COUNTERS = Counter.values();
    private static final int SAMPLE_LIMIT = 120;
    private static final long CHECKPOINT_MILLIS = 30_000L;
    private static final long MAX_VISIBLE_GAP_NANOS = 2_000_000_000L;
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final Handler CHECKPOINTS = new Handler(Looper.getMainLooper());
    private static final Runnable CHECKPOINT = SpiderStats::checkpoint;
    private static final long[] totals = new long[COUNTERS.length];
    private static final long[] simulation = new long[SAMPLE_LIMIT];
    private static final long[] render = new long[SAMPLE_LIMIT];
    private static final long[] intervals = new long[SAMPLE_LIMIT];

    private static SharedPreferences prefs;
    private static boolean active;
    private static boolean drewFrame;
    private static boolean dirty;
    private static long previousTime;
    private static long remainingNanos;
    private static int nextSample;
    private static int sampleCount;
    private static Size resolution;
    private static Size innerScreen;
    private static Size coverScreen;

    private SpiderStats() { }

    static synchronized void begin(Context app) {
        if (active) return;
        load(app);
        active = true;
        drewFrame = false;
        CHECKPOINTS.postDelayed(CHECKPOINT, CHECKPOINT_MILLIS);
    }

    static synchronized void frame(long timeNanos, long simNanos, long renderNanos,
                                   int width, int height, boolean inner) {
        if (!active) return;
        long interval = 0;
        if (!drewFrame) {
            increment(Counter.SESSIONS, 1);
            drewFrame = true;
            previousTime = timeNanos;
        } else {
            long elapsed = timeNanos - previousTime;
            if (elapsed > 0) {
                previousTime = timeNanos;
                if (elapsed <= MAX_VISIBLE_GAP_NANOS) {
                    interval = elapsed;
                    long accumulated = remainingNanos + elapsed;
                    increment(Counter.TIME, accumulated / NANOS_PER_MILLI);
                    remainingNanos = accumulated % NANOS_PER_MILLI;
                }
            }
        }
        increment(Counter.FRAMES, 1);
        simulation[nextSample] = Math.max(0L, simNanos);
        render[nextSample] = Math.max(0L, renderNanos);
        intervals[nextSample] = interval;
        nextSample = (nextSample + 1) % SAMPLE_LIMIT;
        sampleCount = Math.min(sampleCount + 1, SAMPLE_LIMIT);
        Size screen = inner ? innerScreen : coverScreen;
        if (screen == null || screen.width() != width || screen.height() != height) {
            screen = new Size(width, height);
            if (inner) innerScreen = screen;
            else coverScreen = screen;
        }
        resolution = screen;
    }

    static synchronized void jump() {
        if (active) increment(Counter.JUMPS, 1);
    }

    static synchronized void bite() {
        if (active) increment(Counter.BITES, 1);
    }

    static synchronized void tap() {
        if (active) increment(Counter.TAPS, 1);
    }

    static synchronized void end() {
        if (!active) return;
        active = false;
        CHECKPOINTS.removeCallbacks(CHECKPOINT);
        persist();
    }

    static synchronized long[] counters(Context app) {
        load(app);
        return totals.clone();
    }

    static synchronized void reset(Context app) {
        load(app);
        Arrays.fill(totals, 0L);
        drewFrame = false;
        remainingNanos = 0;
        dirty = true;
        persist();
    }

    static synchronized void merge(Context app, long[] imported) {
        load(app);
        for (int i = 0; i < totals.length; i++) {
            if (imported[i] > totals[i]) {
                totals[i] = imported[i];
                dirty = true;
            }
        }
        persist();
    }

    static synchronized Measurements measurements() {
        if (sampleCount == 0) {
            return new Measurements(0, Double.NaN, Double.NaN, Double.NaN,
                    Double.NaN, Double.NaN, null, null, null);
        }
        double[] elapsed = new double[sampleCount];
        double simulationTotal = 0;
        double renderTotal = 0;
        long intervalTotal = 0;
        int intervalCount = 0;
        for (int i = 0; i < sampleCount; i++) {
            simulationTotal += simulation[i];
            renderTotal += render[i];
            elapsed[i] = (simulation[i] + (double) render[i]) / NANOS_PER_MILLI;
            if (intervals[i] > 0) {
                intervalTotal += intervals[i];
                intervalCount++;
            }
        }
        Arrays.sort(elapsed);
        double redrawFps = intervalCount == 0 ? Double.NaN : 1e9 * intervalCount / intervalTotal;
        return new Measurements(sampleCount, percentile(elapsed, 0.5), percentile(elapsed, 0.95),
                simulationTotal / sampleCount / NANOS_PER_MILLI,
                renderTotal / sampleCount / NANOS_PER_MILLI, redrawFps,
                resolution, innerScreen, coverScreen);
    }

    private static double percentile(double[] sorted, double fraction) {
        return sorted[(int) Math.ceil(sorted.length * fraction) - 1];
    }

    private static void load(Context app) {
        if (prefs != null) return;
        prefs = app.getApplicationContext().getSharedPreferences("stats", Context.MODE_PRIVATE);
        for (Counter counter : COUNTERS) {
            totals[counter.ordinal()] = Math.max(0L, prefs.getLong(counter.key, 0L));
        }
    }

    private static void increment(Counter counter, long amount) {
        if (amount <= 0) return;
        int index = counter.ordinal();
        totals[index] += Math.min(amount, Long.MAX_VALUE - totals[index]);
        dirty = true;
    }

    private static synchronized void checkpoint() {
        if (!active) return;
        persist();
        CHECKPOINTS.removeCallbacks(CHECKPOINT);
        CHECKPOINTS.postDelayed(CHECKPOINT, CHECKPOINT_MILLIS);
    }

    private static void persist() {
        if (!dirty) return;
        SharedPreferences.Editor editor = prefs.edit();
        for (Counter counter : COUNTERS) editor.putLong(counter.key, totals[counter.ordinal()]);
        editor.apply();
        dirty = false;
    }
}
