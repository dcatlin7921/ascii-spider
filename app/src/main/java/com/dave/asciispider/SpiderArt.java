// Palette, projection and attack effects adapted from Jesse C. Hale's jumping spider (MIT).
package com.dave.asciispider;

import static java.lang.Math.*;
import static com.dave.asciispider.Scene.Phase.*;

final class SpiderArt implements Anatomy.Ink {
    interface Ink {
        void glyph(double x, double y, double size, char ch, int rgb, double alpha);
        void light(double x, double y, double w, double h, int rgb, double alpha);
        void black(double left, double top, double right, double bottom);
    }
    private static final int[] COLOR = {0xfffae8, 0xffce72, 0xff8a2e, 0xe8441a, 0xb61a22,
            0xff1c42, 0xbc2c94, 0x5c1876, 0x2e0e26, 0xffbc76, 0x40f5ba};
    private static final double[] ALPHA = {1, .94, .80, .7, .62, .94, .64, .54, .6, .7, 1};
    private final Anatomy anatomy = new Anatomy(this);
    private final Ground ground = new Ground();
    private Ink out;
    private double x, y, unit, size;

    @Override public void emit(double px, double py, char ch, int style) {
        out.glyph(x + px * unit, y + py * unit, style == 0 ? size * 1.12 : size,
                ch, COLOR[style], ALPHA[style]);
    }

    void render(Ink ink, Scene scene, Frame frame, int detail, boolean particles) {
        out = ink;
        double base = frame.scale;
        double c = cos(scene.angle), s = sin(scene.angle);
        double ax = -cos(scene.abdomen) * 43, ay = -sin(scene.abdomen) * 43;
        double groundX = frame.x(scene.x), groundY = frame.y(scene.y);
        double kick = scene.reduced ? 0 : scene.shake * base * .5;
        x = groundX + sin(scene.time * 171) * kick;
        y = groundY + cos(scene.time * 133) * kick;
        // Use the full ballistic zoom at centre, easing it back when landing near an edge.
        double space = min(min(x - frame.left, frame.right - x), min(y - frame.top, frame.bottom - y));
        unit = min(base * scene.zoom, max(base, space / 135));
        y -= min(scene.altitude * .38 * base, max(0, y - frame.top - unit * 128));
        size = max(5.0, unit * (detail == 0 ? 8.8 : detail == 1 ? 7.9 : 7.05));
        ground.draw(out, frame, scene, x + ax * unit, y + (ay - 6) * unit, particles);
        boolean biting = scene.phase == BITE;
        boolean attacking = scene.phase == CROUCH || scene.phase == LEAP || biting;
        double hz = scene.height;
        double backY = ay - (hz + 2) * .38 - 4;
        double glow = (attacking ? 184 : 150) * unit;
        out.light(x + ax * unit, y + backY * unit, glow, glow, 0xd42148,
                (attacking ? .31 : .18) + .075 * scene.pulse);
        out.light(x + 11*c*unit, y + (11*s - 8)*unit, 116*unit, 116*unit,
                attacking ? 0xff301b : 0xe55e18, attacking ? .28 : .13);

        double density = detail == 0 ? .62 : detail == 1 ? 1 : 1.38;
        for (Leg leg : scene.legs) {
            out.light(x + leg.x * unit * .57, y + (leg.y * .57 - 12) * unit,
                    60*unit, 60*unit, 0xff5109, .12);
            leg.draw(anatomy, c, s, hz, scene.phase == CROUCH, density);
        }
        anatomy.abdomen(ax, ay, hz + 2, scene.abdomen, scene.pulse);
        double face = scene.angle + scene.tilt;
        out.light(x + (c * 6 + cos(face) * 28) * unit,
                y + (s * 6 + sin(face) * 28 - 11) * unit,
                38 * unit, 38 * unit, attacking ? 0xff3626 : 0x15dfa6, attacking ? .48 : .25);
        anatomy.head(6 * c, 6 * s, hz + 4, scene.angle, scene.tilt, attacking && !biting,
                biting, scene.time);
        if (frame.topBar) out.black(0, 0, frame.width, frame.top);
        if (frame.bottomBar) out.black(0, frame.bottom, frame.width, frame.height);
    }
}
