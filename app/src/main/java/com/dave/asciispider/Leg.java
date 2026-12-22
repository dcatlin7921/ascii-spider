// Paired limb dimensions and joint solver adapted from Jesse C. Hale's jumping spider (MIT).
package com.dave.asciispider;

import static java.lang.Math.*;

final class Leg {
    private record Pair(double baseX, double baseY, double bearing, double reach, double femur,
                        double tibia, double girth, double tip, double flightAngle, double flightReach) {}
    private static final Pair[] PAIRS = {
            new Pair(16, 14, .42, 112, 58, 68, 6.2, 1.6, .34, 118),
            new Pair( 6, 17, 1.15, 92, 48, 56, 4.8, 1.3, .94, 96),
            new Pair(-5, 17, 1.965, 86, 45, 52, 4.5, 1.2, 2.12, 96),
            new Pair(-14, 13, 2.52, 108, 56, 66, 5.4, 1.4, 2.66, 116)
    };
    private final Pair pair;
    private final int side, index, number;
    final int group;
    double x, y, lift;
    boolean stepping;
    private double fromX, fromY, goalX, goalY, step;

    Leg(int i, double angle) {
        index = i;
        number = i % 4;
        pair = PAIRS[number];
        side = i < 4 ? -1 : 1;
        group = (number + i / 4) % 2;
        plant(angle);
    }

    void plant(double angle) {
        x = cos(angle + side * pair.bearing) * pair.reach;
        y = sin(angle + side * pair.bearing) * pair.reach;
        stepping = false;
        lift = 0;
    }

    private void pose(double angle, double radius, double z, double weight) {
        x += (cos(angle) * radius - x) * weight;
        y += (sin(angle) * radius - y) * weight;
        lift = z;
        stepping = false;
    }

    // Offsets are relative to the body. Cancel its displacement to plant a foot on the ground.
    boolean update(Scene s, double dt, double dx, double dy, boolean canStep) {
        boolean began = stepFoot(s, dt, dx, dy, canStep);
        if (s.phase != Scene.Phase.BITE && s.phase != Scene.Phase.LEAP) {
            // A foot may remain planted through a short turn. A snap turn can carry the
            // socket past it, so recover within this leg’s sector before the feet cross.
            double rest = s.angle + side * pair.bearing;
            double yaw = IEEEremainder(atan2(y, x) - rest, 2 * PI);
            double radius = hypot(x, y);
            double limit = number < 2 ? .19 : .155;
            if (abs(yaw) > limit || radius < pair.reach * .64) {
                double heading = rest + Scene.clamp(yaw, -limit, limit);
                x = cos(heading) * max(radius, pair.reach * .64);
                y = sin(heading) * max(radius, pair.reach * .64);
                lift = max(lift, .26);
            }
        }
        return began;
    }

    private boolean stepFoot(Scene s, double dt, double dx, double dy, boolean canStep) {
        double rest = s.angle + side * pair.bearing;
        if (s.phase == Scene.Phase.LEAP) {
            pose(s.angle + side * pair.flightAngle, pair.flightReach, .65, 1);
        } else if (s.phase == Scene.Phase.CROUCH) {
            pose(rest, pair.reach * (number == 3 ? .72 : .80), number == 0 ? .55 : 0, dt * 18);
        } else if (s.phase == Scene.Phase.BITE && number < 2) {
            pose(s.angle + side * (number == 0 ? .22 : .62),
                    (number == 0 ? 74 : 84) + sin(s.elapsed * 28) * 6, 0, dt * 22);
        } else if (s.phase == Scene.Phase.RECOIL) {
            pose(rest, pair.reach, .32 * sin(PI * min(1, s.elapsed / .34)), dt * 17);
        } else {
            x -= dx;
            y -= dy;
            if (stepping) {
                fromX -= dx;
                fromY -= dy;
                goalX -= dx;
                goalY -= dy;
                step = min(1, step + dt * 11.5);
                double ease = step * step * (3 - 2 * step);
                x = fromX + (goalX - fromX) * ease;
                y = fromY + (goalY - fromY) * ease;
                lift = sin(step * PI);
                if (step >= 1) stepping = false;
            } else {
                lift = max(0, lift - dt * 10);
                double tx = cos(rest) * pair.reach + s.vx * .14;
                double ty = sin(rest) * pair.reach + s.vy * .14;
                double error = hypot(tx - x, ty - y);
                if ((error > 26 && canStep) || error > 45) {
                    stepping = true;
                    step = 0;
                    fromX = x;
                    fromY = y;
                    goalX = tx;
                    goalY = ty;
                    return true;
                }
            }
        }
        return false;
    }

    void draw(Anatomy art, double c, double s, double z, boolean crouch, double density) {
        double mx = pair.baseX * c - side * pair.baseY * s;
        double my = pair.baseX * s + side * pair.baseY * c;
        double reach = pair.femur + pair.tibia;
        double d = Scene.clamp(hypot(x - mx, y - my), reach * .44, reach * .94);
        double bearing = atan2(y - my, x - mx);
        double fx = mx + cos(bearing) * d, fy = my + sin(bearing) * d, fz = lift * 24;
        double cosKnee = (pair.femur * pair.femur + d * d - pair.tibia * pair.tibia)
                / (2 * pair.femur * d);
        // Keep the middle knees apart as the spider turns through the vertical.
        double bend = side * switch (number) {
            case 0 -> .52;
            case 1 -> .17;
            case 2 -> -.11;
            default -> -.42;
        };
        double knee = bearing + acos(Scene.clamp(cosKnee, -1, 1)) * bend;
        double kx = mx + cos(knee) * pair.femur, ky = my + sin(knee) * pair.femur;
        double kz = z + (crouch ? 38 : 26) + lift * 22;
        art.limb(mx, my, z, (mx + kx) * .5, (my + ky) * .5, (z + kz) * .5 + 7,
                kx, ky, kz, pair.girth, pair.girth * .68, 1.25 * density, 3000 + index * 773);
        art.limb(kx, ky, kz, kx * .56 + fx * .44, ky * .56 + fy * .44, kz * .72 + fz * .28 + 5,
                fx, fy, fz, pair.girth * .64, pair.tip, 1.20 * density, 5000 + index * 773);
    }
}
