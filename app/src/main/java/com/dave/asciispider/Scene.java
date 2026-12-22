// The crouch, ballistic leap, three bites and recoil follow Jesse C. Hale's jumping spider (MIT).
package com.dave.asciispider;

import static java.lang.Math.*;

/** One clock shared by the applied surfaces. Body positions are fractions of the roaming area. */
final class Scene {
    static final int HUNT = 0, STALKER = 1;
    enum Phase { IDLE, CROUCH, LEAP, BITE, RECOIL }
    static final double DT = 1.0 / 60;
    static final double FIRST_FOLLOWUP = .20, SECOND_FOLLOWUP = .41;
    static final double INITIAL_ANGLE = 1.19;

    // A scar is fixed to the ground. Its sparks and veins use its age, never the draw count.
    static final class Scar {
        double x, y, angle, born = -10;
    }
    final Scar[] scars = {new Scar(), new Scar(), new Scar(), new Scar()};
    final Leg[] legs = new Leg[8];
    Phase phase = Phase.IDLE;
    int mode, jumps, bites;
    boolean reduced;
    double time, x, y, vx, vy, angle = INITIAL_ANGLE, abdomen = INITIAL_ANGLE, tilt;
    double altitude, height = 14, zoom = 1, pulse, shake;
    double aimX, aimY, startX, startY, silkAngle, silk;
    double elapsed, duration;
    private double reachX = 80, reachY = 180;
    private double pauseLeft = .8, runLeft, dragUntil, nextJump = 3.35;
    private double queuedX, queuedY, heart, dragX, dragY;
    private boolean queued;
    private int hits;
    private long last = -1, remainder, seed = 57179;

    Scene() {
        for (int i = 0; i < legs.length; i++) legs[i] = new Leg(i, angle);
    }

    static double clamp(double value, double min, double max) {
        return max(min, min(max, value));
    }

    private double random() {
        seed = seed * 16807 % 2147483647;
        return seed / 2147483647.0;
    }

    void bounds(Frame frame) {
        reachX = frame.rx / frame.scale;
        reachY = frame.ry / frame.scale;
    }

    void resumeAt(double t, double u, double v, double heading) {
        time = t;
        nextJump = t + 3.35;
        x = aimX = clamp(u, -1, 1);
        y = aimY = clamp(v, -1, 1);
        angle = abdomen = heading;
        for (Leg leg : legs) leg.plant(angle);
    }

    void mode(int value) {
        if (value == mode) return;
        mode = value;
        dragUntil = 0;
        if (mode == HUNT) nextJump = time + 2.2;
    }

    void aim(double u, double v) {
        if (mode != STALKER) return;
        dragX = clamp(u, -1, 1);
        dragY = clamp(v, -1, 1);
        dragUntil = time + 6;
        if (phase == Phase.IDLE) {
            pauseLeft = 0;
            runLeft = .6;
        }
    }

    void tap(double u, double v) {
        u = clamp(u, -1, 1);
        v = clamp(v, -1, 1);
        if (phase == Phase.IDLE || phase == Phase.CROUCH) {
            strike(u, v);
        } else {
            // A new destination can wait for landing. Never teleport out of a leap.
            queued = true;
            queuedX = u;
            queuedY = v;
        }
    }

    private void strike(double u, double v) {
        phase = Phase.CROUCH;
        elapsed = dragUntil = pauseLeft = runLeft = vx = vy = 0;
        startX = x;
        startY = y;
        aimX = u;
        aimY = v;
        silkAngle = abdomen;
        silk = 1;
        queued = false;
    }

    void pause() { last = -1; }

    void advance(long now) {
        if (last >= 0) {
            if (now <= last) return;
            // Integer ticks give identical simulation time at 15, 30, 60 and 120 Hz.
            remainder += min(now - last, 250_000_000L) * 60;
            while (remainder >= 1_000_000_000L) {
                step();
                remainder -= 1_000_000_000L;
            }
        }
        last = now;
    }

    private void target(boolean jump) {
        // Reject short hops when there is room to travel. Bounded even in a shallow layout.
        double distance = min(jump ? 175 : 88, max(reachX, reachY) * .84);
        for (int i = 0; i < 8; i++) {
            aimX = (random() - .5) * 1.86;
            aimY = (random() - .5) * 1.86;
            if (hypot((aimX - x) * reachX, (aimY - y) * reachY) > distance) break;
        }
    }

    private void bite() {
        if (hits == 0) {
            Scar scar = scars[(jumps - 1) % scars.length];
            scar.born = time;
            scar.x = x;
            scar.y = y;
            scar.angle = angle;
        }
        hits++;
        bites++;
        shake = reduced ? 0 : 10 - hits * 2;
    }

    private void step() {
        double dt = reduced ? DT * .60 : DT;
        time += dt;
        double lastX = x, lastY = y;
        double targetAngle = angle, targetTilt = 0, body = 14 + sin(time * 3) * 1.4;
        double bpm = 95, magnification = 1;
        shake = max(0, shake - dt * 34);
        if (phase == Phase.IDLE) {
            silk = max(0, silk - dt * .45);
            if (queued) strike(queuedX, queuedY);
            else if (mode == HUNT && time >= nextJump) {
                target(true);
                strike(aimX, aimY);
            }
        }
        if (phase != Phase.IDLE) elapsed += dt;
        switch (phase) {
            case IDLE -> {
                boolean follows = time < dragUntil;
                if (follows) {
                    aimX = dragX;
                    aimY = dragY;
                }
                if (pauseLeft <= 0 && runLeft <= 0) {
                    if (!follows) target(false);
                    runLeft = .42 + random() * .52;
                }
                double dx = (aimX - x) * reachX, dy = (aimY - y) * reachY;
                double distance = hypot(dx, dy);
                if (distance > 1) targetAngle = atan2(dy, dx);
                bpm = 90 + max(0, 1 - distance / 420) * 70;
                if (pauseLeft > 0 || distance < (follows ? 28 : 17)) {
                    pauseLeft -= dt;
                    if (runLeft > 0) {
                        pauseLeft = .38 + random() * .62;
                        runLeft = 0;
                    }
                    vx *= .76;
                    vy *= .76;
                    targetTilt = sin(time * 2.55) * .18;
                } else {
                    runLeft -= dt;
                    // Pivot first. The planted feet catch up before the next burst.
                    double speed = clamp(distance * 2.4, 64, 185) * max(0, cos(targetAngle - angle));
                    vx += (cos(angle) * speed - vx) * (dt * 15);
                    vy += (sin(angle) * speed - vy) * (dt * 15);
                    if (runLeft <= 0) pauseLeft = .36 + random() * .66;
                }
                x = clamp(x + vx * dt / reachX, -1, 1);
                y = clamp(y + vy * dt / reachY, -1, 1);
            }
            case CROUCH -> {
                double dx = (aimX - x) * reachX, dy = (aimY - y) * reachY;
                if (hypot(dx, dy) > 1) targetAngle = atan2(dy, dx);
                body = 6;
                targetTilt = sin(elapsed * 38) * .14;
                magnification = 1.06;
                bpm = 196;
                if (elapsed + 1e-8 >= .30) {
                    duration = clamp(hypot(dx, dy) / 780, .24, .42);
                    phase = Phase.LEAP;
                    elapsed = 0;
                    jumps++;
                }
            }
            case LEAP -> {
                double u = min(1, elapsed / duration);
                double travel = 1 - pow(1 - u, 1.4);
                x = startX + (aimX - startX) * travel;
                y = startY + (aimY - startY) * travel;
                double arc = 4 * u * (1 - u);
                altitude = arc * (reduced ? 25 : 135);
                magnification = 1 + arc * .56;
                body = 14;
                bpm = 236;
                if (u >= 1) {
                    x = aimX;
                    y = aimY;
                    phase = Phase.BITE;
                    elapsed = 0;
                    hits = 0;
                    bite();
                }
            }
            case BITE -> {
                if ((hits == 1 && elapsed + 1e-8 >= FIRST_FOLLOWUP)
                        || (hits == 2 && elapsed + 1e-8 >= SECOND_FOLLOWUP)) bite();
                body = 9 + 4 * sin(elapsed * 30);
                magnification = 1.22;
                bpm = 250;
                if (elapsed >= .72) {
                    phase = Phase.RECOIL;
                    elapsed = 0;
                }
            }
            case RECOIL -> {
                double u = min(1, elapsed / .34);
                altitude = sin(u * PI) * (reduced ? 5 : 28);
                x = clamp(x - cos(angle) * 145 * (1 - u) * dt / reachX, -1, 1);
                y = clamp(y - sin(angle) * 145 * (1 - u) * dt / reachY, -1, 1);
                bpm = 162;
                if (u >= 1) {
                    phase = Phase.IDLE;
                    elapsed = altitude = 0;
                    pauseLeft = time < dragUntil ? 0 : .65;
                    nextJump = time + 3.0 + random() * 4.0;
                }
            }
        }
        double turn = dt * (phase == Phase.IDLE ? 11 : 22);
        angle += IEEEremainder(targetAngle - angle, PI * 2) * turn;
        // A fast pivot should trail the abdomen without swinging it through the rear legs.
        double lag = IEEEremainder(angle - abdomen, PI * 2) * (1 - dt * 7.5);
        abdomen = angle - clamp(lag, -.32, .32);
        tilt += (targetTilt - tilt) * dt * 10;
        height += (body - height) * dt * 14;
        zoom = reduced ? 1 : phase == Phase.LEAP ? magnification
                : zoom + (magnification - zoom) * dt * 11;
        heart = (heart + dt * bpm / 60 * PI) % (2 * PI);
        pulse = .5 + .5 * sin(heart);

        int a = 0, b = 0;
        for (Leg leg : legs) if (leg.stepping) {
            if (leg.group == 0) a++; else b++;
        }
        for (Leg leg : legs) {
            boolean canStep = leg.group == 0 ? (b == 0 && a < 3) : (a == 0 && b < 3);
            if (leg.update(this, dt, (x - lastX) * reachX, (y - lastY) * reachY, canStep)) {
                if (leg.group == 0) a++; else b++;
            }
        }
    }
}
