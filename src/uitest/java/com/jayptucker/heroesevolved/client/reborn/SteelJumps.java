package com.jayptucker.heroesevolved.client.reborn;

import static com.jayptucker.heroesevolved.reborn.SteelGeometry.CATCHES;
import static com.jayptucker.heroesevolved.reborn.SteelGeometry.END;
import static com.jayptucker.heroesevolved.reborn.SteelGeometry.RUNS;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.world.phys.Vec3;

/**
 * Nobody in the steel's film moves from one place to another without being seen to: every head, chest and hand in it, a quarter of a tick at a time from its
 * first to its last. (A head that is told to look at a point swings right round as the point passes close by it, and somebody whose pose begins anew in the
 * middle of a shot jumps: neither shows in a picture taken every second. Across a cut anybody may be anywhere.)
 */
public final class SteelJumps {
    private SteelJumps() {}

    private static final float STEP = .25F;
    /** A head may turn so many degrees in a tick, a body so many, and a hand may go so far in one, in blocks. */
    private static final double HEAD = 12, BODY = 9, HAND = .45;

    private record Limb(Vec3 face, Vec3 crown, Vec3 front, Vec3 right, Vec3 left) {
        static Limb of(Figure f) {
            f.pose();
            return new Limb(f.face(0, 4, 8).subtract(f.face(0, 4, 0)).normalize(), f.face(0, 8, 0).subtract(f.face(0, 0, 0)).normalize(), f.chest(0, 6, 8).subtract(f.chest(0, 6, 0)).normalize(), f.palm(true), f.palm(false));
        }
    }

    /** Whatever jumps while the film is on: who, what of them, from when to when, and how fast at its worst. */
    public static List<String> all(int friends) {
        List<String> found = new ArrayList<>();
        scan("whoever is hurt", SteelFilm::them, found);
        scan("Guynorman", SteelFilm::guy, found);
        scan("Lily", SteelFilm::lily, found);
        for (int i = 0; i < friends; i++) {
            int who = i;
            scan("friend " + i, t -> SteelFilm.friend(who, t), found);
        }
        return found;
    }
    private static void scan(String who, Function<Float, Figure> at, List<String> found) {
        String[] parts = {"head", "body", "right hand", "left hand"};
        double[] most = {HEAD, BODY, HAND, HAND}, worst = new double[4];
        float[] since = {-1, -1, -1, -1};
        Limb was = Limb.of(at.apply(0F));
        for (float t = STEP; t <= END; t += STEP) {
            Limb now = Limb.of(at.apply(t));
            boolean cut = cut(t);
            double[] goes = {Math.max(turned(was.face, now.face), turned(was.crown, now.crown)), turned(was.front, now.front), was.right.distanceTo(now.right), was.left.distanceTo(now.left)};
            for (int i = 0; i < 4; i++) {
                double fast = goes[i] / STEP;
                // (Lily's eyes are on the jar as she gets under it, and all of her goes down with it.)
                double may = i == 0 && who.equals("Lily") && t > RUNS && t < CATCHES + 2 ? 2 * most[i] : most[i];
                if (!cut && fast > may) { if (since[i] < 0) since[i] = t; worst[i] = Math.max(worst[i], fast); continue; }
                if (since[i] >= 0) found.add(String.format(Locale.ROOT, "%s: %s, %.2f to %.2f, %.2f a tick", who, parts[i], since[i], t, worst[i]));
                since[i] = -1;
                worst[i] = 0;
            }
            was = now;
        }
    }
    private static double turned(Vec3 a, Vec3 b) { return Math.toDegrees(Math.acos(Math.min(1, a.dot(b)))); }
    private static boolean cut(float t) {
        double[] a = SteelFilm.sees(t - STEP), b = SteelFilm.sees(t);
        Vec3 from = new Vec3(a[0], a[1], a[2]), to = new Vec3(b[0], b[1], b[2]);
        return from.distanceTo(to) > .15 || turned(new Vec3(a[3], a[4], a[5]).subtract(from).normalize(), new Vec3(b[3], b[4], b[5]).subtract(to).normalize()) > 8;
    }
}
