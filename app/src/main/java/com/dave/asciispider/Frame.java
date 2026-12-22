package com.dave.asciispider;

import static java.lang.Math.*;

/** Positions travel with a fold. The two surfaces can use different scales and insets. */
final class Frame {
    static final int SWATCH = 2;
    int width, height;
    double cx, cy, rx, ry, top, bottom, scale, left, right;
    boolean topBar, bottomBar;

    void set(int w, int h, int insetLeft, int up, int insetRight, int down,
             int fit, int position, boolean blackTop, boolean blackBottom) {
        width = w;
        height = h;
        topBar = blackTop;
        bottomBar = blackBottom;
        left = min(w * .25, insetLeft);
        right = w - min(w * .25, insetRight);
        top = min(h * .30, max(up, h * .14));
        bottom = h - min(h * .30, max(down, h * .18));
        cx = (left + right) * .5;
        // Feet rest 112 model units from the centre. Leave extra room to take a step.
        double span = fit == 0 ? .43 : fit == 1 ? .55 : .68;
        scale = min(right - left, bottom - top) * span / 224;
        double margin = 131 * scale;
        rx = (right - left) * .5 - margin;
        double range = (bottom - top) * .5 - margin;
        double shift = range * (position - 50) / 32.0;
        cy = (bottom + top) * .5 + shift;
        ry = range - abs(shift);
    }

    // The short settings strip has no clock or dock. Use its full height to show colour and fur.
    void swatch(int w, int h) {
        set(w, h, 0, 0, 0, 0, 0, 50, false, false);
        top = 0;
        bottom = h;
        scale = min(w, h) / 320.;
        cy = h * .5;
        rx = w * .5 - 131 * scale;
        ry = h * .5 - 131 * scale;
    }

    double x(double u) { return cx + rx * u; }
    double y(double v) { return cy + ry * v; }
}
