package com.dave.asciispider;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.BatteryManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

final class Prefs {
    static final String[] MODES = {"Auto Hunt", "Stalker"};
    static final String[] FITS = {"Fit", "Zoom", "Fill"};
    static final String[] COLORS = {"Original", "Auto", "Random each session", "Night", "Lava",
            "Ice", "Neon", "Gold", "Negative", "Shifted", "Rainbow"};

    enum Key {
        MODE(0, 0, 1), TOUCH(1), PARTICLES(1), DETAIL(1, 0, 2),
        COLOR(0, 0, 10), STRENGTH(100, 0, 100), HUE(0, 0, 360), SAT(100, 0, 200),
        BRIGHT(100, 50, 150), CONTRAST(100, 50, 150), SMOOTH(0),
        COVER_FIT(1, 0, 2), COVER_Y(48, 25, 75), COVER_TOP(0), COVER_BOTTOM(0), COVER_SAFE(1),
        INNER_FIT(0, 0, 2), INNER_Y(48, 25, 75), INNER_TOP(0), INNER_BOTTOM(0), INNER_SAFE(1),
        FPS(30, 15, 120), BATTERY(1), LOCK(1), REDUCE(0), PRIORITY(0), COUNTER(0);

        final int normal, min, max;
        final String id;

        Key(int normal) { this(normal, 0, 1); }
        Key(int normal, int min, int max) {
            this.normal = normal;
            this.min = min;
            this.max = max;
            id = name().toLowerCase(Locale.ROOT);
        }

        int get(SharedPreferences settings) {
            return Math.max(min, Math.min(max, settings.getInt(id, normal)));
        }

        boolean on(SharedPreferences settings) { return get(settings) != 0; }

        void set(SharedPreferences settings, int value) {
            settings.edit().putInt(id, Math.max(min, Math.min(max, value))).apply();
        }
    }

    static final Key[] COVER = {Key.COVER_FIT, Key.COVER_Y, Key.COVER_TOP, Key.COVER_BOTTOM, Key.COVER_SAFE};
    static final Key[] INNER = {Key.INNER_FIT, Key.INNER_Y, Key.INNER_TOP, Key.INNER_BOTTOM, Key.INNER_SAFE};

    static SharedPreferences of(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static void reset(SharedPreferences p, Key from, Key through) {
        var edit = p.edit();
        for (Key key : java.util.EnumSet.range(from, through)) edit.remove(key.id);
        edit.apply();
    }

    static int cap(Context c, SharedPreferences p, float hz) {
        int charge = c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        int cap = Math.min(Key.FPS.get(p), Math.max(1, Math.round(hz)));
        if (Key.BATTERY.on(p) && charge > 0 && charge <= 20) cap = Math.min(30, cap);
        return cap;
    }

    static JSONObject describe(Context c) throws JSONException {
        SharedPreferences p = of(c);
        JSONObject data = new JSONObject();
        for (Key key : Key.values()) data.put(key.id, key.get(p));
        data.put("mode", MODES[Key.MODE.get(p)]);
        data.put("scheme", COLORS[Key.COLOR.get(p)]);
        data.put("fit", FITS[Key.COVER_FIT.get(p)] + "/" + FITS[Key.INNER_FIT.get(p)]);
        return data.put("playback", "live");
    }
}
