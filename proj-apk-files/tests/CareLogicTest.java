package com.minor.app.care;

import java.util.Random;

/** Standalone deterministic & fuzz tests for v3 distance-based CareLogic and ListeningTimer. */
public class CareLogicTest {
    static int checks;
    static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        CareLogic c = new CareLogic(2500, 45000, 2200, 30f);
        check(!c.sample(1000, 35f, true), "35cm (>= 30cm) is safe");
        check(!c.sample(1500, 22f, true), "22cm (< 30cm) starts near timer");
        check(!c.sample(3000, 22f, true), "not yet sustained for 2500ms");
        check(c.sample(4000, 22f, true), "near sustained for 2500ms triggers warning");
        check(!c.sample(4500, 20f, true), "cooldown 1");
        check(!c.sample(6000, 20f, true), "cooldown 2");
        check(!c.sample(8000, 0f, false), "lost face");
        check(!c.sample(49000, 20f, true), "new interval restarts after cooldown");
        check(!c.sample(50000, 20f, true), "wait");
        check(c.sample(51500, 20f, true), "warning fires after cooldown");
        c.reset();
        check(!c.sample(100, Float.NaN, true), "nan invalid");
        check(!c.sample(500, 300f, true), "out-of-range >250cm invalid");
        check(!c.sample(1000, 18f, true), "gap start");
        check(!c.sample(10000, 18f, true), "gap > maxGapMs resets near interval");
        check(!c.sample(9000, 18f, true), "backwards time resets");
        boolean rejected = false;
        try { new CareLogic(-1, 1, 1, 30f); } catch (IllegalArgumentException e) { rejected = true; }
        check(rejected, "invalid setup");

        ListeningTimer t = new ListeningTimer();
        check(t.tick(0, false, true) == 0, "initial inactive");
        check(t.tick(1000, true, true) == 0, "does not count prior inactive period");
        check(t.tick(2000, true, true) == 1000, "count qualifying interval");
        check(t.tick(10000, true, true) == 3500, "large gap capped");
        check(t.tick(11000, false, true) == 3500, "pause");
        check(t.tick(12000, true, true) == 3500, "resume does not count pause");
        check(t.tick(13000, true, false) == 3500, "below threshold");
        t.reset();
        check(t.tick(20000, true, true) == 0, "reset");

        Random r = new Random(144);
        for (int i = 0; i < 10000; i++) {
            float d = Float.intBitsToFloat(r.nextInt());
            c.sample(i * 500L, d, r.nextBoolean());
            checks++;
        }
        System.out.println("PASS: " + checks + " assertions (v3 distance warning timing, cooldown, timer and fuzz)");
    }
}
