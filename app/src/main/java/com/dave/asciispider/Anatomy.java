/*
 * Adapted from HaleHound ASCII Jumping Spider, copyright (c) 2026 Jesse C. Hale.
 * MIT License. https://github.com/JesseCHale/HaleHound-ASCII-Jumping-Spider
 */
package com.dave.asciispider;

final class Anatomy {
    interface Ink {
        void emit(double x, double y, char ch, int style);
    }

    private static final double PROJ_Z = 0.38;
    private static final double TAU = Math.PI * 2;
    private static final String LEG_FUR = "·:',`*";

    // Local forward offset, lateral offset and radius. The first two are the principal eyes.
    private static final double[][] EYES = {
            {22.5, -5.4, 4.8}, {22.5, 5.4, 4.8},
            {19.5, -12.6, 2.8}, {19.5, 12.6, 2.8},
            {9.0, -15.5, 1.7}, {9.0, 15.5, 1.7},
            {1.0, -14.8, 2.2}, {1.0, 14.8, 2.2}
    };

    private static final Fur ABDOMEN = buildAbdomen();
    private static final Fur HEAD;
    private static final int FACE_SEED;

    static {
        XorShift random = new XorShift(8888);
        HEAD = buildHead(random);
        FACE_SEED = random.state;
    }

    private final Ink ink;
    private final XorShift random = new XorShift(1);

    Anatomy(Ink ink) {
        this.ink = ink;
    }

    void abdomen(double cx, double cy, double cz, double angle, double heartPulse) {
        drawFur(ABDOMEN, cx, cy - cz * PROJ_Z, Math.cos(angle), Math.sin(angle), heartPulse > 0.65);
    }

    void head(double cx, double cy, double cz, double angle, double headTilt,
              boolean lunging, boolean biting, double time) {
        double direction = angle + headTilt;
        double cos = Math.cos(direction);
        double sin = Math.sin(direction);
        double sy = cy - cz * PROJ_Z;
        drawFur(HEAD, cx, sy, cos, sin, false);
        random.reset(FACE_SEED);
        drawChelicerae(cx, sy, direction, cos, sin, lunging, biting);
        drawEyes(cx, sy, cos, sin, lunging);
        drawPalps(cx, cy, cz, direction, cos, sin, lunging, time);
    }

    void limb(double x0, double y0, double z0, double x1, double y1, double z1,
              double x2, double y2, double z2, double r0, double r1, double density, int seed) {
        random.reset(seed);
        double dx01 = x1 - x0;
        double dy01 = y1 - y0;
        double dx12 = x2 - x1;
        double dy12 = y2 - y1;
        double chord = Math.hypot(x2 - x0, y2 - y0) + Math.hypot(dx01, dy01) * 0.4;
        int steps = Math.max(8, (int) Math.floor(chord * density));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double omt = 1 - t;
            double a = omt * omt;
            double b = 2 * omt * t;
            double c = t * t;
            double x = a * x0 + b * x1 + c * x2;
            double z = a * z0 + b * z1 + c * z2;
            double y = a * y0 + b * y1 + c * y2 - z * PROJ_Z;

            double dx = 2 * omt * dx01 + 2 * t * dx12;
            double dy = 2 * omt * dy01 + 2 * t * dy12;
            double length = Math.sqrt(dx * dx + dy * dy);
            if (length == 0) {
                length = 1;
            }
            double nx = -dy / length;
            double ny = dx / length;
            double radius = r0 + (r1 - r0) * t;
            boolean bright = Math.sin(t * Math.PI * 3.5) > 0.25;

            int samples = radius > 4.5 ? 5 : radius > 2.5 ? 3 : 2;
            for (int s = 0; s < samples; s++) {
                double u = random.next() + random.next() - 1;
                double px = x + nx * u * radius + (random.next() - 0.5) * 1.1;
                double py = y + ny * u * radius + (random.next() - 0.5) * 1.1;
                double absU = Math.abs(u);

                int style;
                if (bright && absU < 0.65) {
                    style = absU < 0.3 ? 1 : 2;
                } else if (absU < 0.42) {
                    style = z > 30 ? 2 : 3;
                } else if (absU < 0.78) {
                    style = random.next() < 0.5 ? 3 : 4;
                } else {
                    style = 8;
                }
                ink.emit(px, py, LEG_FUR.charAt((i * 3 + s) % LEG_FUR.length()), style);
            }

            if (i > 2 && i < steps - 2 && i % 4 == 0) {
                int side = i % 8 == 0 ? 1 : -1;
                double hair = radius + 2.2 + random.next() * 3;
                ink.emit(x + nx * side * hair, y + ny * side * hair, side > 0 ? '\'' : ',', bright ? 1 : 3);
            }
        }
    }

    private static Fur buildAbdomen() {
        Fur fur = new Fur(1380);
        XorShift random = new XorShift(7777);
        // Keep the original resting fur sequence. Mark pulse highlights with their own stream.
        XorShift pulse = new XorShift(7777 ^ 0x9e3779b9);
        for (int i = 0; i < 1380; i++) {
            double a = random.next() * TAU;
            double r = Math.pow(random.next(), 0.56);
            double nx = Math.cos(a) * r;
            double ny = Math.sin(a) * r;
            double x = nx * 34;
            double y = ny * 26 * (1 + 0.14 * nx - 0.18 * Math.max(0, -nx));
            double z = Math.sqrt(Math.max(0, 1 - r * r));
            double absY = Math.abs(ny);

            boolean center = nx > -0.14 && nx < 0.34 && absY < 0.34 - (nx + 0.14) * 0.52;
            boolean rear = Math.hypot((nx + 0.42) * 1.4, (absY - 0.24) * 1.8) < 0.22;
            boolean basal = nx > 0.48 && nx < 0.86 && absY < 0.72 && r > 0.56;
            if (center) {
                fur.add(x, y, z * 8, random.next() < 0.5 ? '+' : ':', random.next() < 0.65 ? 5 : 1);
                fur.spark[fur.count - 1] = pulse.next() < 0.35;
            } else if (rear) {
                fur.add(x, y, z * 8, random.next() < 0.5 ? ':' : '·', random.next() < 0.5 ? 1 : 5);
            } else if (basal) {
                fur.add(x, y, z * 8, random.next() < 0.5 ? '·' : '\'', random.next() < 0.55 ? 1 : 2);
            } else if (r > 0.84) {
                double flare = 1 + random.next() * 0.14;
                if (random.next() < 0.82) {
                    fur.add(x * flare, y * flare, z * 6, random.next() < 0.5 ? '\'' : '.',
                            random.next() < 0.45 ? 2 : 3);
                }
            } else {
                int style = random.next() < 0.42 ? 8 : random.next() < 0.72 ? 7 : random.next() < 0.88 ? 4 : 6;
                fur.add(x, y, z * 8, random.next() < 0.65 ? '·' : '.', style);
            }
        }
        return fur;
    }

    private static Fur buildHead(XorShift random) {
        Fur fur = new Fur(760);
        for (int i = 0; i < 760; i++) {
            double u = random.next() * 2 - 1;
            double v = random.next() * 2 - 1;
            double sq = Math.pow(Math.abs(u), 2.8) + Math.pow(Math.abs(v), 2.8);
            if (sq > 1) {
                continue;
            }
            double r = Math.pow(sq, 1 / 2.8);
            double x = u * 25;
            double y = v * 22 * (1 + 0.08 * Math.max(0, u));
            double z = Math.sqrt(Math.max(0, 1 - r * r));

            if (u > 0.66 && Math.abs(v) < 0.85) {
                fur.add(x, y, z * 9.5, random.next() < 0.5 ? '\'' : ':', random.next() < 0.55 ? 1 : 2);
            } else if (r > 0.80) {
                double flare = 1 + random.next() * 0.11;
                fur.add(x * flare, y * flare, z * 7.5, random.next() < 0.5 ? '\'' : '·',
                        random.next() < 0.5 ? 2 : 3);
            } else {
                int style = random.next() < 0.45 ? 8 : random.next() < 0.78 ? 4 : 3;
                fur.add(x, y, z * 9.5, '.', style);
            }
        }
        return fur;
    }

    private void drawFur(Fur fur, double cx, double cy, double cos, double sin, boolean pulse) {
        for (int i = 0; i < fur.count; i++) {
            double x = fur.x[i];
            double y = fur.y[i];
            boolean lit = pulse && fur.spark[i];
            ink.emit(cx + x * cos - y * sin, cy + x * sin + y * cos - fur.height[i],
                    lit ? '*' : fur.glyph[i], lit ? 0 : fur.style[i]);
        }
    }

    private void drawChelicerae(double cx, double cy, double direction, double cos, double sin,
                                boolean lunging, boolean biting) {
        boolean attacking = lunging || biting;
        double flare = lunging ? 0.34 : biting ? 0.10 : 0.14;
        double reach = lunging ? 12 : 8.5;
        double brightChance = attacking ? 0.5 : 0.72;
        int brightStyle = attacking ? 5 : 10;
        for (int side = -1; side <= 1; side += 2) {
            double x = cx + 22 * cos - side * 6.5 * sin;
            double y = cy + 22 * sin + side * 6.5 * cos - 4;
            double tipX = x + Math.cos(direction + side * flare) * reach;
            double tipY = y + Math.sin(direction + side * flare) * reach;
            for (int k = 0; k < 22; k++) {
                double t = random.next();
                double px = x + (tipX - x) * t + (random.next() - 0.5) * 3.8;
                double py = y + (tipY - y) * t + (random.next() - 0.5) * 3.8;
                ink.emit(px, py, k % 3 == 0 ? '*' : ':', random.next() < brightChance ? brightStyle : 0);
            }
            if (attacking) {
                double fangX = tipX + Math.cos(direction - side * 0.2) * 8;
                double fangY = tipY + Math.sin(direction - side * 0.2) * 8;
                ink.emit(fangX, fangY, '*', 0);
                ink.emit((tipX + fangX) * 0.5, (tipY + fangY) * 0.5, '+', 5);
            }
        }
    }

    private void drawEyes(double cx, double cy, double cos, double sin, boolean lunging) {
        for (int i = 0; i < EYES.length; i++) {
            boolean main = i < 2;
            double[] eye = EYES[i];
            double x = cx + eye[0] * cos - eye[1] * sin;
            double y = cy + eye[0] * sin + eye[1] * cos - (main ? 7.5 : 8.5);
            double radius = eye[2];
            int rim = main ? 24 : 12;
            int rimStyle = lunging ? 5 : main ? 1 : 2;
            for (int k = 0; k < rim; k++) {
                double a = (double) k / rim * TAU;
                ink.emit(x + Math.cos(a) * radius, y + Math.sin(a) * radius, main ? '·' : '.', rimStyle);
            }
            int fill = main ? 14 : 4;
            for (int k = 0; k < fill; k++) {
                double a = random.next() * TAU;
                double d = Math.sqrt(random.next()) * (radius * 0.72);
                ink.emit(x + Math.cos(a) * d, y + Math.sin(a) * d, '.', lunging ? 5 : 8);
            }
            ink.emit(x - radius * 0.34, y - radius * 0.36, main ? '*' : '·', 0);
            if (main) {
                ink.emit(x + radius * 0.25, y + radius * 0.25, '.', 1);
            }
        }
    }

    private void drawPalps(double cx, double cy, double cz, double direction, double cos, double sin,
                           boolean lunging, double time) {
        for (int side = -1; side <= 1; side += 2) {
            double wave = Math.sin(time * (lunging ? 18 : 6.2) + side * 1.3) * (lunging ? 0.35 : 0.24);
            double lift = Math.max(0, Math.sin(time * 5 + side * 1.7)) * 9;
            double x0 = cx + 18 * cos - side * 12 * sin;
            double y0 = cy + 18 * sin + side * 12 * cos;
            double a1 = direction + side * (0.58 + (lunging ? 0.35 : 0)) + wave;
            double a2 = direction + side * (0.14 + (lunging ? 0.25 : 0)) + wave * 0.7;
            limb(x0, y0, cz + 6,
                    x0 + Math.cos(a1) * 16, y0 + Math.sin(a1) * 16, cz + 14 + lift,
                    x0 + Math.cos(a2) * 26, y0 + Math.sin(a2) * 26, cz + 6 + lift * 0.7,
                    3.8, 2.6, 1.35, 9200 + (side + 2) * 199);
        }
    }

    private static final class Fur {
        final double[] x;
        final double[] y;
        final double[] height;
        final char[] glyph;
        final byte[] style;
        final boolean[] spark;
        int count;

        Fur(int capacity) {
            x = new double[capacity];
            y = new double[capacity];
            height = new double[capacity];
            glyph = new char[capacity];
            style = new byte[capacity];
            spark = new boolean[capacity];
        }

        void add(double localX, double localY, double localHeight, char ch, int color) {
            x[count] = localX;
            y[count] = localY;
            height[count] = localHeight;
            glyph[count] = ch;
            style[count] = (byte) color;
            count++;
        }
    }

    private static final class XorShift {
        int state;

        XorShift(int seed) {
            reset(seed);
        }

        void reset(int seed) {
            state = seed == 0 ? 1 : seed;
        }

        double next() {
            state ^= state << 13;
            state ^= state >>> 17;
            state ^= state << 5;
            return (state & 0xffffffffL) / 4294967296.0;
        }
    }
}
