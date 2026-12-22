package com.dave.asciispider;

import static org.junit.Assert.*;
import org.junit.Test;

public final class SceneTest {
    private static long tick(int k) { return k * 1_000_000_000L / 60; }

    @Test public void tapCoilsLeapsBitesThreeTimesAndRecoils() {
        Scene s = new Scene();
        s.mode(Scene.STALKER);
        s.tap(.75, -.8);
        assertEquals(Scene.Phase.CROUCH, s.phase);
        double apex = 0, zoom = 0;
        int observed = 0;
        for (int k = 0; k <= 120; k++) {
            s.advance(tick(k));
            observed |= 1 << s.phase.ordinal();
            apex = Math.max(apex, s.altitude);
            zoom = Math.max(zoom, s.zoom);
            if (s.phase == Scene.Phase.BITE) {
                assertEquals(.75, s.x, 1e-8);
                assertEquals(-.8, s.y, 1e-8);
            }
        }
        assertEquals((1 << Scene.Phase.values().length) - 1, observed);
        assertEquals(135, apex, 1);
        assertEquals(1.56, zoom, .01);
        assertEquals(1, s.jumps);
        assertEquals(3, s.bites);
        assertTrue(s.y > -.8);
        assertEquals(0, s.altitude, 0);
        assertEquals(Scene.Phase.IDLE, s.phase);
    }

    @Test public void visibleTimeIgnoresPauseAndDuplicateDisplays() {
        Scene s = new Scene();
        s.advance(0);
        s.tap(.7, .4);
        s.advance(tick(12));
        s.advance(tick(24));
        assertEquals(Scene.Phase.LEAP, s.phase);
        double age = s.time, pos = s.x;
        s.pause();
        s.advance(tick(5000));
        s.advance(tick(5000));
        s.advance(tick(4999));
        assertEquals(age, s.time, 0);
        assertEquals(pos, s.x, 0);
        s.advance(tick(5006));
        assertEquals(age + .1, s.time, 1e-8);
    }

    @Test public void redrawRateDoesNotChangeTheHunt() {
        Scene reference = new Scene();
        for (int rate : new int[]{15, 30, 60, 120}) {
            Scene s = new Scene();
            for (int i = 0; i <= rate * 60; i++) s.advance(i * 1_000_000_000L / rate);
            assertTrue(s.jumps >= 6 && s.bites >= 18);
            if (rate == 15) reference = s;
            assertEquals(reference.x, s.x, 0);
            assertEquals(reference.y, s.y, 0);
            assertEquals(reference.bites, s.bites);
            assertEquals(reference.angle, s.angle, 0);
            for (int i = 0; i < 8; i++)
                assertEquals(reference.legs[i].x, s.legs[i].x, 0);
        }
    }

    @Test public void stalkingTracksADragAndNeverAutoJumps() {
        Scene s = new Scene();
        s.mode(Scene.STALKER);
        s.aim(-.95, .9);
        for (int k = 0; k <= 240; k++) s.advance(tick(k));
        assertTrue(s.y > .65 && s.x < -.6);
        double x = s.x, y = s.y;
        for (int k = 241; k <= 1250; k++) s.advance(tick(k));
        assertEquals(0, s.jumps);
        assertTrue(Math.hypot(s.x - x, s.y - y) > .12);
    }

    @Test public void queuedTapKeepsFullBitesAndReducedMotionSuppressesZoom() {
        Scene s = new Scene();
        s.reduced = true;
        s.mode(Scene.STALKER);
        s.tap(-4, 3);
        for (int k = 0; k < 400; k++) {
            s.advance(tick(k));
            if (k == 39) s.tap(4, -3);
            assertTrue(Math.abs(s.x) <= 1 && Math.abs(s.y) <= 1);
            assertTrue(s.altitude <= 25 && s.shake == 0 && s.zoom == 1);
        }
        assertEquals(2, s.jumps);
        assertEquals(6, s.bites);
        assertEquals(1, s.scars[1].x, 0);
        assertEquals(-1, s.scars[1].y, 0);
    }

    @Test public void dragDuringALeapTakesEffectAfterRecoil() {
        Scene s = new Scene();
        s.tap(.95, .8);
        for (int i = 0; i <= 25; i++) s.advance(tick(i));
        assertEquals(Scene.Phase.LEAP, s.phase);
        s.mode(Scene.STALKER);
        s.aim(-.95, -.8);
        for (int i = 26; i <= 350; i++) s.advance(tick(i));
        assertEquals(.95, s.scars[0].x, 0);
        assertEquals(.8, s.scars[0].y, 0);
        assertEquals(1, s.jumps);
        assertTrue(s.x < -.6 && s.y < -.5);
    }

    @Test public void simulatedHourMaintainsGaitAndHuntAcrossLayoutChanges() {
        Scene s = new Scene();
        Frame f = new Frame();
        for (int i = 0; i <= 3600 * 60; i++) {
            if (i % 1800 == 0) {
                boolean cover = i % 3600 == 0;
                f.set(cover ? 968 : 2184, cover ? 2376 : 1968,
                        0, 64, 0, 48, (i / 1800) % 3, 48, false, false);
                s.bounds(f);
            }
            s.advance(tick(i));
            assertTrue(Math.abs(s.x) <= 1 && Math.abs(s.y) <= 1);
            assertTrue(Math.abs(s.abdomen - s.angle) < .321);
            assertTrue(s.bites <= s.jumps * 3 && s.bites >= (s.jumps - 1) * 3);
            if (s.phase == Scene.Phase.IDLE && i % 4 == 0) {
                for (int j = 0; j < 8; j++) {
                    Leg leg = s.legs[j];
                    double yaw = Math.IEEEremainder(Math.atan2(leg.y, leg.x) - s.angle, 2 * Math.PI);
                    assertTrue(j < 4 ? yaw < 0 : yaw > 0);
                    assertTrue(Math.hypot(leg.x, leg.y) > 50);
                }
            }
        }
        assertEquals(3600, s.time, 1e-5);
        assertTrue(s.jumps > 350);
    }

    @Test public void bothLayoutsPreserveRoomToRoamAndRoundTripTouch() {
        for (int[] shape : new int[][]{{968,2376}, {2184,1968}, {2376,968}}) {
            for (int fit = 0; fit < 3; fit++) for (int position : new int[]{25,48,75}) {
                Frame f = new Frame();
                f.set(shape[0], shape[1], 52, 92, 18, 48, fit, position, true, true);
                assertTrue(f.rx > 0 && f.ry > 0);
                assertTrue(f.x(-1) - f.left >= 130*f.scale && f.right - f.x(1) >= 130*f.scale);
                assertTrue(f.y(-1) - f.top >= 130*f.scale && f.bottom - f.y(1) >= 130*f.scale);
                assertEquals(-.7, (f.x(-.7)-f.cx)/f.rx, 1e-8);
                assertEquals(.3, (f.y(.3)-f.cy)/f.ry, 1e-8);
            }
        }
    }

    @Test public void densestFramesFitTheGlBatchAcrossRepeatedStrikes() {
        Frame f = new Frame();
        f.set(968, 2376, 0, 0, 0, 0, 0, 50, true, true);
        Scene s = new Scene();
        s.bounds(f);
        SpiderArt art = new SpiderArt();
        Counter ink = new Counter();
        for (int k = 0; k < 600; k++) {
            if (k % 90 == 0) s.tap(k % 180 == 0 ? -1 : 1, k % 180 == 0 ? 1 : -1);
            s.advance(tick(k));
            ink.count = 0;
            art.render(ink, s, f, 2, true);
            assertTrue(ink.count > 2000 && ink.count < 18000);
        }
    }

    private static final class Counter implements SpiderArt.Ink {
        int count;
        public void glyph(double x, double y, double size, char ch, int rgb, double a) {
            if (!(Double.isFinite(x) && Double.isFinite(y) && size > 0 && a >= 0 && a <= 1))
                fail("Invalid character geometry or opacity");
            count++;
        }
        public void light(double x, double y, double w, double h, int rgb, double a) { count++; }
        public void black(double l, double t, double r, double b) { count++; }
    }
}
