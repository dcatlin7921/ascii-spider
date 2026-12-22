// Safety silk, particle motion and branching venom trails after Jesse C. Hale (MIT).
package com.dave.asciispider;

import static java.lang.Math.*;

/** All marks are evaluated at the same visible time, even across a fold or a frozen preview. */
final class Ground {
    private static final double TAU = 2 * PI;
    private static final int GOLD = 0xffbd6d, RED = 0xff2149;
    private SpiderArt.Ink out;
    private double unit, font;
    private int seed;

    private double random() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xffffffffL) / 4294967296.0;
    }

    void draw(SpiderArt.Ink ink, Frame f, Scene s, double spinnerX, double spinnerY, boolean particles) {
        out = ink;
        unit = f.scale;
        font = max(6, unit * 8);
        if (particles) embers(f, s.time);
        double x = f.x(s.x), y = f.y(s.y);
        double ax = f.x(s.startX), ay = f.y(s.startY);
        if (s.silk > 0) {
            double px = ax - cos(s.silkAngle) * unit * 43;
            double py = ay - (sin(s.silkAngle) * 43 + 6) * unit;
            int n = max(6, (int)(hypot(spinnerX - px, spinnerY - py) / (unit * 2.35)));
            out.light(px, py, font*4, font*4, GOLD, .21*s.silk);
            out.glyph(px, py, font * 1.24, '+', 0xffdb8b, s.silk);
            for (int i = 1; i < n; i++) {
                double u = (double)i / n;
                out.glyph(px + (spinnerX - px) * u,
                        py + (spinnerY - py) * u + (1 - s.silk) * sin(PI*u) * 9*unit,
                        font, i % 4 == 0 ? '·' : '.', 0xffcd87, (.56 + .3 * sin(u*17 - s.time*14))*s.silk);
            }
        }
        if (s.phase == Scene.Phase.CROUCH) {
            ring(f.x(s.aimX), f.y(s.aimY), 30 - s.elapsed * 85, .95, GOLD);
        }
        if (s.phase == Scene.Phase.LEAP) {
            ring(ax, ay, 8 + 290*s.elapsed, 1 - s.elapsed * 3.4, GOLD);
            double radius = (40 - s.altitude * .14) * unit;
            out.light(x, y, radius * 2.8, radius * 1.4, 0x09020d, .9);
            for (int i = 1; i <= 6; i++) {
                double u = (s.elapsed - .026*i) / s.duration;
                if (u <= 0) break;
                double q = pow(1-u, 1.4);
                out.light(f.x(s.aimX + (s.startX - s.aimX)*q),
                        f.y(s.aimY + (s.startY - s.aimY)*q) - 4*u*(1-u)*unit*(s.reduced ? 9 : 51),
                        unit*72, unit*59, 0xe42a32, (7-i) * (s.reduced ? .014 : .04));
            }
        }
        for (int i = 0; i < s.scars.length; i++) {
            Scene.Scar scar = s.scars[i];
            double age = s.time - scar.born;
            if (age >= 5.2) continue;
            double px = f.x(scar.x) + cos(scar.angle) * 33 * unit;
            double py = f.y(scar.y) + (sin(scar.angle) * 33 - 9) * unit;
            int key = 41801 * (i+1);
            veins(px, py, age, key);
            burst(px, py, age, key, 58, 300, 254, particles, s.reduced);
            burst(px, py, age - Scene.FIRST_FOLLOWUP, key + 9, 36, 220, 195, particles, s.reduced);
            burst(px, py, age - Scene.SECOND_FOLLOWUP, key + 21, 28, 180, 152, particles, s.reduced);
        }
    }

    private void embers(Frame f, double time) {
        seed = 67541;
        for (int i = 0; i < 74; i++) {
            double angle = TAU * random() + time * 1.55;
            double x = (random() * f.width + unit * sin(angle) * 5 + f.width) % f.width;
            double y = f.height - (random() * f.height + time * unit * (5 + 14*random())) % f.height;
            double opacity = .48 + sin(angle) * .26;
            int color = i % 4 == 0 ? GOLD : 0xf55931;
            if (i % 6 == 0) out.light(x, y, font * 2.4, font * 2.4, color, .16 * opacity);
            out.glyph(x, y, font * (.72 + random()*.94), i % 12 == 0 ? '+' : i % 5 == 0 ? ':' : '·',
                    color, opacity);
        }
    }

    private void ring(double x, double y, double radius, double fade, int rgb) {
        if (fade <= 0) return;
        int count = max(22, (int)(TAU * radius / 6));
        for (int k = 0; k < count; k++) {
            double a = k * TAU / count;
            out.glyph(x + cos(a) * radius * unit, y + sin(a) * radius * unit,
                    font, fade > .54 ? '+' : '·', rgb, fade);
        }
    }

    private void burst(double x, double y, double age, int key, int n, double speed, int maxR,
                       boolean particles, boolean reduced) {
        if (age < 0 || age > 1.2) return;
        double alpha = reduced ? .33 : 1;
        double r = 9 + age * 390;
        ring(x, y, r, alpha * (1 - r / maxR), RED);
        if (age < .24) out.light(x, y, unit * 235, unit * 235, RED, alpha * (.44 - age*1.8));
        if (!particles) return;
        seed = key;
        double drag = (1 - pow(.06, age)) / -log(.06);
        for (int i = 0; i < n; i++) {
            double a = random() * TAU, distance = speed * (.25 + .95*random()) * drag;
            double life = .45 + .75 * random() - age;
            double fall = random() < .35 ? 47.5 * age * age : 0;
            if (life <= 0) continue;
            out.glyph(x + cos(a)*distance*unit, y + (sin(a)*distance + fall)*unit,
                    font * 1.24, life < .35 ? '.' : "*+·".charAt(i % 3), i % 3 == 0 ? GOLD : RED,
                    alpha * min(1, life * 3));
        }
    }

    private void veins(double x, double y, double age, int key) {
        double fade = 1 - age / 5.2, growth = min(1, age * 4.5);
        seed = key;
        out.light(x, y, unit * 95, unit * 95, RED, fade * .19);
        for (int sign = -1; sign <= 1; sign += 2)
            out.glyph(x + sign * unit * 6, y, font, '@', 0xffad73, fade);
        for (int i = 0; i < 14; i++) {
            double a = TAU * i / 14 + (random() - .5)*.35;
            double length = (36 + random()*72) * growth;
            double bend = (random() - .5)*.8, split = .45 + .35*random();
            int n = max(5, (int)(length / 3.5));
            for (int k = 1; k <= n; k++) {
                double t = (double)k / n;
                if (t > fade*1.5) break;
                double angle = a + bend*t + sin(t*14 + a*5)*.14;
                double px = x + cos(angle)*length*t*unit;
                double py = y + sin(angle)*length*t*unit;
                out.glyph(px, py, font, t < .35 ? '+' : t < .7 ? ':' : '.', RED, fade * (1-.5*t));
                if (t > split && k % 2 == 0) {
                    double fork = (t - split) / (1 - split) * length * .34 * unit;
                    out.glyph(px + cos(angle + .6)*fork, py + sin(angle + .6)*fork,
                            font, '.', 0xee453b, fade*.7);
                }
            }
        }
    }
}
