package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.SpeedAfterimages;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sunborn.SunbornGeometry;
import com.jayptucker.heroesevolved.sunborn.SunbornUltimates;
import com.jayptucker.heroesevolved.sunborn.Sunburst;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.SunbornShapes.*;
import static com.jayptucker.heroesevolved.sunborn.SunbornGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * Sunborn's moves (docs/sunborn.md) on {@link SunbornShapes}; what they wear and hold is {@link SunbornBody}. Every tick
 * and size here is {@link SunbornGeometry}'s, which the server gives the light by: a focal ring closes on exactly the
 * tick the column lands.
 */
final class SunbornArt {
    /** Afterimages already hung, by their piece's start and wearer: a piece is drawn many times, its image left once. */
    private static final Map<Integer, Long> HUNG = new HashMap<>();
    /** Ticks Second Dawn's beam lasts ({@code SecondDawn.GIVES}). */
    private static final int GIVES = 34;

    private SunbornArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case SUN_MUZZLE -> muzzle(c, a, t);
            case SUN_SLUG -> slug(c, a, t);
            case SUN_HIT -> answer(c, a.origin(), a.target().subtract(a.origin()), t, a.scale(), (int) (a.start() & 63));
            case SUN_RAY -> ray(c, a, t);
            case SUN_SWEEP -> sweep(c, a, t);
            case SUN_FLASH -> flash(c, a, t);
            case SUN_BLIND -> blind(c, a, t);
            case SUN_FLARE -> flare(c, a, t);
            case SUN_SPOT -> spot(c, a, t);
            case SUN_SPOT_HELD -> steered(c, a, t);
            case SUN_SPOT_AT -> scorch(c, a, t);
            case SUN_PRISM -> glass(c, a, t);
            case SUN_PRISM_FLASH -> split(c, a, t);
            case SUN_CRESCENT -> crescent(c, a, t);
            case SUN_AFTERIMAGE -> image(c, a, t);
            case SUN_STEP -> step(c, a, t);
            case SUN_HALO -> halo(c, a, t);
            case SUN_HALO_BURST -> haloBurst(c, a, t);
            case SUN_LAMP -> lamp(c, a, t);
            case SUN_SEARED -> seared(c, a, t);
            case SUN_POOL -> pool(c, a, t);
            case SUN_SEAR -> sear(c, a, t);
            case SUN_SHARE -> share(c, a, t);
            case SUN_DAWN -> dawn(c, a, t);
            case SUN_PROMINENCE -> prominence(c, a, t);
            case SUN_TAKEOFF -> takeoff(c, a, t);
            case SUN_ZENITH -> zenith(c, a, t);
            case SUN_SPENT -> spent(c, a, t);
            case SUN_DRINK -> drinking(c, a, t);
            case SUN_DAWN_BEAM -> dawnBeam(c, a, t);
            case SUN_PILLAR -> pillar(c, a, t);
            case SUN_ARRAY -> array(c, a, t);
            case SUN_ULT_SPEAR -> spear(c, a, t);
            case SUN_ULT_AUREOLE -> aureole(c, a, t);
            case SUN_ULT_DAY -> day(c, a, t);
            default -> { }
        }
    }

    private static float out(Active a, float t, float over) { return 1 - smooth(a.piece().ticks - over, a.piece().ticks, t); }
    private static Vec3 middle(Canvas c, Entity e) { return e.getPosition(c.partial).add(0, e.getBbHeight() * .5, 0); }
    private static Vec3 on(Canvas c, Active a) { Entity e = a.bound(c); return e == null ? a.origin() : middle(c, e); }
    /** The last of a piece that is sent again and again: only it is drawn. {@code same} says two belong to one thing. */
    private interface Same { boolean as(Active a, Active b); }
    private static boolean last(Active a, Same same) {
        for (Active o : SetPieceClient.running(a.piece())) if (o != a && o.start() > a.start() && same.as(a, o)) return false;
        return true;
    }
    private static final Same BODY = (a, b) -> a.entity() == b.entity(), PLACE = (a, b) -> a.origin().distanceToSqr(b.origin()) < .04;

    // =====================================================================================================
    // Sunshot
    // =====================================================================================================

    private static void muzzle(Canvas c, Active a, float t) {
        Vec3 dir = norm(a.target().subtract(a.origin())), at = a.bound(c) instanceof LivingEntity body ? nearest(c, body, a.origin()) : a.origin();
        float s = a.scale() * (a.bound(c) instanceof LivingEntity body && ConjureArt.self(body) ? .6F : 1), lens = fade(t, 4, .3F, 3), after = fade(t, 7, .3F, 6);
        lens(c, at.add(dir.scale(.12)), dir, .24F * s, lens, 0, 0);
        burst(c, at, dir, .08F * s, .7F * s, 8, a.start() % 7, after);
        bloom(c, at, .55F * s, after);
        if (c.glow() && a.scale() > 1.1F && t < 8) c.ring(at.add(dir.scale(.2 + t * .12)), dir, (.2F + t * .09F) * s, .07F * s, 0, TWO_PI, GOLD, .8F * (1 - t / 8));
    }
    /** The hand it left from: whichever is nearer where the server said, as drawn. */
    private static Vec3 nearest(Canvas c, LivingEntity body, Vec3 said) {
        Vec3 r = hand(c, body, true), l = hand(c, body, false), mid = r.lerp(l, .5);
        double toRight = r.distanceToSqr(said), toLeft = l.distanceToSqr(said), toMiddle = mid.distanceToSqr(said);
        return toMiddle < Math.min(toRight, toLeft) * .6 ? mid : toRight <= toLeft ? r : l;
    }

    private static void slug(Canvas c, Active a, float t) {
        float flight = Math.max(1, a.seed()), k = t / flight, s = a.scale();
        Vec3 way = a.target().subtract(a.origin());
        if (k < 1) SunbornShapes.slug(c, a.origin().add(way.scale(k)), way, s, 1, (float) way.length() * k);
        // Where it went hangs in the air a moment, a wide fading streak.
        float streak = .5F * (1 - smooth(flight, flight + 7, t));
        if (streak > 0 && !c.solid()) c.ribbon(new Vec3[] {a.origin(), a.origin().add(way.scale(Math.min(1, k)))}, .16F * s, c.soft() ? DEEP : GOLD, 0, streak * (c.soft() ? under(c) : 1));
    }

    private static void ray(Canvas c, Active a, float t) {
        boolean fired = a.seed() >= 100;
        float f = fade(t, a.piece().ticks, .3F, fired ? 6 : 4);
        shaft(c, a.origin(), a.target(), a.scale() * .5F * (fired ? .55F : 1), f, fired ? smooth(0, 1.5F, t) : 1, .9F, a.seed() % 2 == 1 ? mix(GOLD, ROSE, .4F) : GOLD);
        if (t > 1) answer(c, a.target(), a.origin().subtract(a.target()), t - 1, fired ? 1.2F : .7F, a.seed());
    }

    /** Sun Dogs, prisms and lenses aside: the held beam thrown across in one cut, and the air it cut still bright behind it. */
    private static final float[] SWEPT = {.02F, .4F, .8F, .5F, 0};
    private static void sweep(Canvas c, Active a, float t) {
        Vec3 aim = norm(a.target().subtract(a.origin()).multiply(1, 0, 1)), at = a.bound(c) instanceof LivingEntity body ? body.getPosition(c.partial).add(0, body.getBbHeight() * .7, 0) : a.origin();
        float base = (float) Math.atan2(aim.z, aim.x), k = smooth(0, CUT_TICKS, t), dir = a.seed() >= 0 ? 1 : -1, f = 1 - smooth(CUT_TICKS, a.piece().ticks, t), reach = a.scale();
        float now = base + dir * Mth.lerp(k, -1.05F, 1.05F);
        shaft(c, flat(at, .7, now, 0), flat(at, reach, now, 0), .24F, 1 - smooth(CUT_TICKS, CUT_TICKS + 3, t), 1);
        if (c.solid()) return;
        int n = steps(c, at, 30);
        for (int i = 0; i < n; i++) {
            float f0 = i / (float) n, f1 = (i + 1F) / n, age = t - CUT_TICKS * f0;
            if (f0 > k) break;
            // Soft where the cut began and out where it ends: a flat fan with hard sides reads as card, not light.
            float al = .6F * f * (1 - unit(age / 14)) * (c.soft() ? .8F * under(c) : 1), l0 = al * smooth(0, .3F, f0), l1 = al * smooth(0, .3F, f1), a0 = base + dir * Mth.lerp(f0, -1.05F, 1.05F), a1 = base + dir * Mth.lerp(f1, -1.05F, 1.05F);
            float[] col = c.soft() ? DEEP : mix(CORE, AMBER, unit(age / 10));
            for (int row = 0; row < 4; row++) {
                float r0 = 1 + (reach - 1) * row / 4, r1 = 1 + (reach - 1) * (row + 1) / 4, s0 = SWEPT[row], s1 = SWEPT[row + 1];
                Vec3 p0 = flat(at, r0, a0, 0), p1 = flat(at, r1, a0, 0), p2 = flat(at, r1, a1, 0), p3 = flat(at, r0, a1, 0);
                c.tri(p0, p1, p2, col, s0 * l0, s1 * l0, s1 * l1); c.tri(p0, p2, p3, col, s0 * l0, s1 * l1, s0 * l1);
            }
        }
    }

    // =====================================================================================================
    // Flash
    // =====================================================================================================

    private static void flash(Canvas c, Active a, float t) {
        Vec3 aim = norm(a.target().subtract(a.origin())), at = a.origin();
        float f = fade(t, 12, .4F, 10), reach = (2 + (a.scale() - 2) * easeOut(t / 4)), near = smooth(.6F, 2.4F, (float) at.distanceTo(c.camera()));
        if (a.seed() == 1) {
            if (c.glow()) { c.ring(at.subtract(0, 1.2, 0), reach, .7F * (1 - t / 16), GOLD, .7F * f); c.disc(at.subtract(0, 1.25, 0), UP, reach, CORE, .4F * f, 0); }
            burst(c, at, null, .3F, 3.6F, 18, t * .05F, f * near);
        } else if (!c.solid()) {
            // Nothing at the eye it leaves, so it never blinds its own.
            Vec3[] b = across(aim);
            int n = steps(c, at, 32);
            float k = c.soft() ? .7F * under(c) : 1;
            int cones = minimal() ? 3 : 14;
            // Seen from the side it is a soft band widening from the hand, since a cone there shows its own hard outline; looked
            // along, it is the cones, since a band there turns edge on.
            float along = along(c, at, aim, a.scale());
            for (int band = 0; band < 3 && along < .99F; band++) {
                Vec3[] line = new Vec3[7];
                float[] wide = new float[7], lit = new float[7];
                for (int i = 0; i < 7; i++) {
                    float u = i / 6F;
                    line[i] = at.add(aim.scale(reach * u)); wide[i] = .05F + reach * u * (.78F - .24F * band);
                    lit[i] = (.34F + .16F * band) * f * k * (1 - along) * (float) Math.pow(1 - u, .8);
                }
                c.ribbon(line, wide, c.soft() ? DEEP : band == 0 ? GOLD : band == 1 ? CORE : WHITE, lit);
            }
            for (int i = 0; i < 9 && along < .99F && !c.soft(); i++) {
                // Rays inside it, each its own length, turning slowly round.
                double turn = i * 2.4 + t * .04, off = .12 + .4 * hash(41, i);
                Vec3 end = AuroraShapes.on(at.add(aim.scale(reach * (.6 + .4 * hash(47, i)))), b, turn, reach * off);
                c.ribbon(new Vec3[] {at, at.lerp(end, .5), end}, new float[] {.02F, .05F * reach * .5F, .09F * reach}, CORE, new float[] {.7F * f * (1 - along), .4F * f * (1 - along), 0});
            }
            for (int cone = 0; cone < cones && along > .01F; cone++) {
                double wide = .66 * (cone + 1) / cones;
                float al = along * (.34F - .27F * cone / (cones - 1)) * Math.min(1, 6F / cones) * f * k * (.25F + .75F * near);
                Vec3 far = at.add(aim.scale(reach));
                for (int i = 0; i < n; i++) {
                    float ray = (.5F + .5F * sin(i * 2.7F + t * .3F + cone)) * .3F;
                    c.tri(at, AuroraShapes.on(far, b, i / (double) n * TWO_PI, reach * wide), AuroraShapes.on(far, b, (i + 1.0) / n * TWO_PI, reach * wide), c.soft() ? DEEP : cone * 2 < cones ? CORE : GOLD, al, al * ray, al * ray);
                }
            }
            burst(c, at.add(aim.scale(.3)), aim, .2F, 2.4F, 16, t * .05F, f * near);
        }
        if (c.glow()) { c.glow(at, 1.5F, WHITE, .8F * f * (1 - unit(t / 12)) * near); c.glow(at.add(aim.scale(1.4)).add(0, .6, 0), 3, CORE, .3F * f * (1 - unit(t / 12)) * near, at.y - 1.25); }
    }

    /** Light left in someone's eyes. */
    private static void blind(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || t > a.seed() || !last(a, BODY)) return;
        Vec3 look = foe.getViewVector(c.partial), eyes = foe.getEyePosition(c.partial).add(look.scale(foe.getBbWidth() * .45));
        float s = Math.max(.6F, a.scale()), f = Math.min(1, fade(t, a.seed(), 1, 12));
        if (t < 9) burst(c, eyes, null, .05F, .85F * s, 8, a.entity(), 1 - t / 9);
        bloom(c, eyes, .34F * s, f * (.7F + .3F * sin(clock(c) * .9F + a.entity())));
        if (c.glow()) for (int i = 0; i < 3; i++) {
            // Spots swimming before their eyes.
            float at = clock(c) * .11F + i * 2.1F;
            c.glow(eyes.add(cos(at) * .38 * s, .1 * sin(at * 1.7F) + .16, sin(at) * .38 * s), .12F, GOLD, .7F * f);
        }
    }

    /** A flare: thrown, then it hangs as a little sun and sinks slowly. */
    private static void flare(Canvas c, Active a, float t) {
        boolean signal = a.scale() > 3, thrown = a.scale() <= 1;
        float life = a.seed(), flight = thrown ? 6 : signal ? 24 : 10;
        if (t > life) return;
        Vec3 to = a.target();
        if (t < flight) {
            float k = t / flight;
            Vec3 at = a.origin().lerp(to, k).add(0, (signal ? 0 : 1.6) * Math.sin(Math.PI * k), 0);
            SunbornShapes.slug(c, at, to.subtract(a.origin()), signal ? 2.2F : .9F, 1, 3);
            return;
        }
        if (thrown) return;
        float lit = smooth(flight, flight + 3, t) * (1 - smooth(life - 30, life, t)), s = signal ? 4.5F : 1, breath = .85F + .15F * sin(clock(c) * .5F);
        Vec3 at = to.add(0, signal ? -(t - flight) * .035 : -.05 * Math.sin(t * .04), 0);
        clear(c, at, 2 * s, .9F * lit * breath);
        burst(c, at, null, .24F * s, 1.25F * s, 12, clock(c) * .02F, .8F * lit);
        if (signal && !c.solid()) {
            // It leaves a tall soft streak down the sky, so it can be found from far away.
            c.ribbon(new Vec3[] {at.add(0, 5, 0), at.subtract(0, 26, 0)}, 2.4F, c.soft() ? DEEP : GOLD, .55F * lit * (c.soft() ? under(c) : 1), 0);
        }
        answer(c, at, UP.scale(-1), t - flight, 1.8F * s, 7);
    }

    // =====================================================================================================
    // Sunspot
    // =====================================================================================================

    private static void spot(Canvas c, Active a, float t) {
        float focus = a.seed() & 0xFFFF, r = a.scale(), k = unit(t / focus), after = t - focus;
        boolean night = (a.seed() >> 16 & 1) != 0, steer = false;
        for (Active held : SetPieceClient.running(Piece.SUN_SPOT_HELD)) if (held.origin().distanceToSqr(a.origin()) < 1 && held.start() >= a.start()) steer = true;
        // The lens hangs where the light comes from: high up by day, low and small by night, when it is their own.
        float high = night ? 7 : 13, shut = 1 - smooth(COLUMN_TICKS, COLUMN_TICKS + 9, after);
        Vec3 at = a.origin(), lens = at.add(0, high, 0);
        if (focus > 2) {
            lens(c, lens, UP.scale(-1), r * .95F * easeOut(t / 10), (steer ? 1 - smooth(0, 4, after) : shut), after < 0 ? smooth(.2F, 1, k) : 0, high);
            focalRing(c, at, (float) SunbornGeometry.ring(r, k), k, 1 - smooth(0, 3, after));
        }
        if (after < -1) return;
        if (!steer) column(c, at, r * .62F, high, shut * (1 - smooth(COLUMN_TICKS - 4, COLUMN_TICKS + 9, after)), smooth(-1, 1, after), false);
        answer(c, at.add(0, .12, 0), UP, after, Math.min(3, r * .8F), 80);
        if (c.solid()) return;
        for (int i = 0; i < 3; i++) {
            float age = after - i * 4;
            if (age > 0 && age < 18) c.ring(at.add(0, .06, 0), r * .3F + age * r * .075F, .26F, c.soft() ? DEEP : GOLD, .6F * (1 - age / 18) * (c.soft() ? under(c) : 1));
        }
        if (after > 0) c.disc(at.add(0, .04, 0), UP, r * .8F, mix(CORE, AMBER, unit(after / 24)), .5F * (1 - unit(after / 24)), 0);
    }

    /** The column while it is steered: it stands at the newest place the server named, gliding there from the one before. */
    private static void steered(Canvas c, Active a, float t) {
        Active now = null, before = null;
        for (Active at : SetPieceClient.running(Piece.SUN_SPOT_AT)) if ((at.seed() & ~(1 << 30)) == a.entity() && at.start() >= a.start()) { before = now; now = at; }
        boolean closing = now != null && (now.seed() >> 30 & 1) != 0;
        if (now == null && t > 4) return;
        float r = now == null || closing ? a.scale() : now.scale(), f = closing ? 1 - unit(now.age(c.partial) / 8) : 1;
        Vec3 at = now == null ? a.origin() : before == null ? now.origin() : before.origin().lerp(now.origin(), unit(now.age(c.partial) / 2));
        float high = 13;
        column(c, at, r * .62F, high, f, 1, false);
        lens(c, at.add(0, high, 0), UP.scale(-1), r * .95F, f, 0, 0);
        burst(c, at.add(0, .06, 0), UP, r * .5F, r * 1.25F, 12, clock(c) * .05F, .7F * f);
    }
    /** What it has passed over stays bright a moment. */
    private static void scorch(Canvas c, Active a, float t) {
        float k = t / a.piece().ticks;
        if (!c.solid() && a.scale() > .1F) c.disc(a.origin().add(0, .04, 0), UP, a.scale() * .75F, c.soft() ? DEEP : mix(CORE, AMBER, k), (c.soft() ? .3F * under(c) : .32F) * (1 - k), 0);
    }

    // =====================================================================================================
    // Prism
    // =====================================================================================================

    private static void glass(Canvas c, Active a, float t) {
        int life = a.seed() & 0xFFFF;
        boolean running = (a.seed() >> 16 & 1) != 0, stood = (a.seed() >> 17 & 1) != 0;
        if (t > life) return;
        Vec3 way = a.target().subtract(a.origin()), at = running ? a.origin().add(way.scale(.42 * t)) : a.origin();
        float size = a.scale() * easeOut(t / PRISM_FORMS), f = 1 - smooth(life - 6, life, t);
        lens(c, at, running ? way : toCamera(c, at), .6F * a.scale() * easeOut(t / 3), 1 - smooth(3, 7, t), 0, 0);
        if (stood) {
            // Laid flat underfoot, a plate of glass.
            lens(c, at.add(0, .45, 0), UP, 1.15F * easeOut(t / 4), f, 0, 0);
            burst(c, at.add(0, .44, 0), UP, 1.1F, 1.65F, 12, clock(c) * .02F, .5F * f);
            return;
        }
        prism(c, at, size, f);
        if (running && !c.solid()) c.ribbon(new Vec3[] {at, at.subtract(way.scale(Math.min(2.6, t * .42)))}, .7F * a.scale(), c.soft() ? DEEP : GOLD, .4F * f * (c.soft() ? under(c) : 1), 0);
        if (!running && a.scale() < 1.2F && c.glow()) c.disc(at.subtract(0, .1, 0), UP, .9F, GOLD, .14F * f, 0);
    }
    private static void split(Canvas c, Active a, float t) {
        float f = fade(t, 9, .3F, 8);
        bloom(c, a.origin(), 1.2F, f * smooth(.6F, 2, (float) a.origin().distanceTo(c.camera())));
        burst(c, a.origin(), null, .3F, 1.4F, 12, a.start() % 9, f);
    }

    // =====================================================================================================
    // The fighting style and the tree
    // =====================================================================================================

    private static void crescent(Canvas c, Active a, float t) {
        Vec3 aim = a.facing(), side = aim.cross(UP), at = a.at(c).add(0, .9, 0);
        float k = easeOut(t / com.jayptucker.heroesevolved.sunborn.SunbornMotion.CRESCENT_SWEPT), f = 1 - smooth(4, a.piece().ticks, t);
        if (c.solid()) return;
        // A crescent: thick in its middle, nothing at its horns, left hanging where the heel went.
        int n = 24;
        for (int i = 0; i < n; i++) {
            float f0 = i / (float) n, f1 = (i + 1F) / n;
            if (f0 > k) break;
            Vec3[] in = new Vec3[2], out = new Vec3[2];
            for (int e = 0; e < 2; e++) {
                float u = e == 0 ? f0 : f1, w = sin(PI * u) * .55F;
                double ang = Mth.lerp(u, -1.3, 1.3), rise = -.75 + 1.7 * u;
                Vec3 way = aim.scale(Math.cos(ang)).add(side.scale(Math.sin(ang)));
                out[e] = at.add(way.scale(2.15 + t * .05)).add(0, rise, 0); in[e] = at.add(way.scale(2.15 - w + t * .05)).add(0, rise - w * .2, 0);
            }
            float al = .9F * f * (c.soft() ? under(c) : 1);
            float[] col = c.soft() ? DEEP : CORE;
            c.tri(in[0], out[0], out[1], col, .1F * al, al, al); c.tri(in[0], out[1], in[1], col, .1F * al, al, .1F * al);
        }
        if (t < 5) bloom(c, at.add(aim.scale(2.15 * Math.cos(Mth.lerp(k, -1.3, 1.3)))).add(side.scale(2.15 * Math.sin(Mth.lerp(k, -1.3, 1.3)))).add(0, -.75 + 1.7 * k, 0), .6F, 1);
    }

    /** The afterimage is the player: their own skin, armour and held things, hung in the air where they were. */
    private static void image(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        if (a.bound(c) instanceof AbstractClientPlayer body && HUNG.getOrDefault(a.entity(), -1L) != a.start()) {
            if (HUNG.size() > 64) HUNG.clear();
            HUNG.put(a.entity(), a.start());
            SpeedAfterimages.blur(body, at, body.yBodyRot, SpeedAfterimages.GOLD, a.seed(), 1);
        }
        float f = fade(t, a.seed(), 1, 8);
        if (c.glow()) c.glow(at.add(0, 1, 0), 1.1F, GOLD, .3F * f);
        if (t > a.seed() - 6) motes(c, at.add(0, 1, 0), null, 16, t - a.seed() + 6, 14, .1F, 7);
    }

    /** Light from here to there: three wide bands, gone almost as they are seen. */
    private static void step(Canvas c, Active a, float t) {
        float k = easeOut(t / 2), f = 1 - smooth(1, 8, t);
        if (!c.solid() && f > 0) for (double y : new double[] {-.45, .1, .6}) {
            Vec3[] pts = new Vec3[11];
            float[] w = new float[11], core = new float[11], al = new float[11], dim = new float[11];
            for (int i = 0; i <= 10; i++) {
                float u = i / 10F;
                pts[i] = a.origin().lerp(a.target(), u * k).add(0, y, 0);
                w[i] = .56F * sin(PI * Math.min(1, u)) + .08F; core[i] = w[i] * .35F; al[i] = f * (.4F + .6F * u); dim[i] = .6F * al[i] * (c.soft() ? under(c) : 1);
            }
            c.ribbon(pts, w, c.soft() ? DEEP : GOLD, dim);
            if (c.glow()) c.ribbon(pts, core, WHITE, al);
        }
        Vec3 land = a.target().subtract(0, .95, 0);
        if (c.glow()) c.ring(land, .4F + t * .16F, .16F, GOLD, .8F * (1 - t / 12));
        burst(c, land, UP, .3F, 1.6F, 12, 0, fade(t, 9, .3F, 8));
    }

    /** Halo Rounds: rings of light left round a foe, one for each shot. */
    private static void halo(Canvas c, Active a, float t) {
        if (!(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || !last(a, BODY) || SetPieceClient.superseded(a, Piece.SUN_HALO_BURST, c.level.getGameTime()) || c.solid()) return;
        float f = Math.min(1, fade(t, a.piece().ticks, 2, 20)), r = foe.getBbWidth() * .8F + .2F;
        for (int i = 0; i < a.seed(); i++) {
            float tilt = .35F * (i == 0 ? 1 : -1), spin = clock(c) * .05F * (i == 0 ? 1 : -1.3F);
            Vec3 axis = new Vec3(Math.sin(tilt) * Math.cos(spin), Math.cos(tilt), Math.sin(tilt) * Math.sin(spin));
            float pop = i == a.seed() - 1 ? 1 + .8F * (1 - easeOut(t / 6)) : 1;
            c.ring(middle(c, foe).add(0, (i - .5) * .4 * foe.getBbHeight() * .5, 0), axis, r * pop, .11F, 0, TWO_PI, c.soft() ? DEEP : GOLD, (c.soft() ? .6F * under(c) : .8F) * f);
            if (c.glow()) c.ring(middle(c, foe).add(0, (i - .5) * .4 * foe.getBbHeight() * .5, 0), axis, r * pop, .04F, 0, TWO_PI, WHITE, .8F * f);
        }
    }
    private static void haloBurst(Canvas c, Active a, float t) {
        Vec3 at = on(c, a);
        float k = easeOut(t / 9), f = 1 - smooth(5, a.piece().ticks, t), r = a.scale();
        answer(c, at, toCamera(c, at), t, r * .55F, a.entity());
        burst(c, at, null, .2F, r * (.5F + .6F * k), 16, t * .03F, f * Math.min(1, t));
        if (!c.solid()) for (int i = 0; i < 2; i++) c.ring(at, i == 0 ? UP : toCamera(c, at), r * k * (1 - .2F * i), .2F * (1 - .5F * k), 0, TWO_PI, c.soft() ? DEEP : GOLD, .8F * f * (c.soft() ? under(c) : 1));
    }

    /** Sun Lamp: a little sun that hangs, its light a wide soft cone to the ground. */
    private static void lamp(Canvas c, Active a, float t) {
        if (!last(a, PLACE)) return;
        float age = a.seed() + t, f = smooth(0, 12, age) * (1 - smooth(42, a.piece().ticks, t)), clock = clock(c), breath = .92F + .08F * sin(clock * .09F);
        Vec3 at = a.origin().add(0, .08 * Math.sin(clock * .06), 0);
        clear(c, at, 1.5F * breath, f);
        burst(c, at, null, .3F, 1.05F, 14, clock * .012F, .8F * f);
        for (int i = 0; i < 2; i++) if (c.glow()) c.ring(at, new Vec3(Math.sin(clock * .03 + i * 1.6) * .5, 1, Math.cos(clock * .03 + i * 1.6) * .5), .62F + .2F * i, .06F, 0, TWO_PI, i == 0 ? GOLD : CORE, .6F * f);
        double drop = 0;
        while (drop < 8 && c.level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - drop - .3, at.z)).getCollisionShape(c.level, net.minecraft.core.BlockPos.containing(at.x, at.y - drop - .3, at.z)).isEmpty()) drop += .5;
        Vec3 ground = new Vec3(at.x, Math.floor(at.y - drop - .3) + 1.05, at.z);
        if (c.glow()) c.disc(ground, UP, a.scale() * .55F, AMBER, .2F * f * (1 - .5F * c.daylight), 0);
    }

    /** Sunlight on the undead: gold heat over the skin, and no flame. */
    private static void seared(Canvas c, Active a, float t) {
        Vec3 at = on(c, a);
        float f = fade(t, a.piece().ticks, 1, 12);
        bloom(c, at, a.scale() * 1.3F, .55F * f);
        motes(c, at, UP, 6, t, 14, .07F, a.entity());
    }

    private static void pool(Canvas c, Active a, float t) {
        float life = Math.min(a.seed(), a.piece().ticks), f = smooth(0, 10, t) * (1 - smooth(life - 14, life, t)), r = a.scale(), clock = clock(c);
        if (f <= 0 || c.solid()) return;
        Vec3 at = a.origin().add(0, .05, 0);
        if (c.soft()) { c.disc(at, UP, r, AMBER, .34F * f * (.4F + .6F * under(c)), .1F * f); return; }
        c.disc(at, UP, r, CORE, .2F * f, .3F * f);
        c.ring(at, r, .16F, GOLD, .6F * f);
        // Light moving on a pool's floor: rings that drift in and are gone.
        for (int i = 0; i < 3; i++) { float k = Mth.positiveModulo(i / 3F - clock * .008F, 1); c.ring(at, r * k, .14F, CORE, .35F * f * sin(PI * k)); }
        for (int i = 0; i < 8; i++) { float k = Mth.positiveModulo(clock * .012F + hash(4, i), 1); c.glow(flat(at, r * (.2 + .7 * hash(5, i)), hash(6, i) * TWO_PI, 1.6 * k), .12F, GOLD, .7F * f * sin(PI * k)); }
    }

    /** Searing Point and Sunburst's marks: a ring that faces you and closes on them. */
    private static void sear(Canvas c, Active a, float t) {
        if (a.seed() < 0 || !(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || !last(a, BODY)) return;
        for (Active o : SetPieceClient.running(Piece.SUN_SEAR)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float k = unit(a.seed() / 100F + t / SEAR_CLOSES), f = 1 - smooth(4, a.piece().ticks, t), r = a.scale() * (1.5F - 1.2F * k);
        Vec3 at = middle(c, foe), axis = toCamera(c, at);
        // Held just in front of them, so the body never hides it.
        at = at.add(axis.scale(foe.getBbWidth() * .8));
        if (!c.solid()) c.ring(at, axis, r, .13F, 0, TWO_PI, c.soft() ? DEEP : GOLD, (c.soft() ? .8F * under(c) : .5F + .5F * k) * f);
        if (c.glow()) { c.ring(at, axis, r * .96F, .045F, 0, TWO_PI, WHITE, (.4F + .6F * k) * f); c.disc(at, axis, r, CORE, .4F * k * k * f, .04F * f); }
        burst(c, at, axis, r + .4F, r + .03F, 8, clock(c) * .03F, (.4F + .6F * k) * f, .4F, .7F, GOLD);
    }

    /** Share the Sun: an armful of light crossing to a friend. */
    private static void share(Canvas c, Active a, float t) {
        float flight = Math.max(1, a.seed()), k = easeIn(t / flight) * .4F + .6F * unit(t / flight);
        Vec3 to = on(c, a), way = to.subtract(a.origin());
        for (int i = 0; i < 5; i++) {
            float u = k * 1.25F - i * .06F;
            if (u <= 0 || u >= 1) continue;
            Vec3 at = a.origin().add(way.scale(u)).add(0, Math.sin(Math.PI * u) * (1 + way.length() * .08), 0);
            bloom(c, at, (i == 0 ? .6F : .4F) * (1 - .1F * i), 1 - .15F * i);
        }
        float landed = t - flight;
        if (landed <= 0) return;
        if (c.glow()) for (int i = 0; i < 2; i++) { float age = landed - i * 4; if (age > 0 && age < 16) c.ring(to.add(0, -.9 + age * .13, 0), .7F, .12F, GOLD, .8F * (1 - age / 16)); }
        clear(c, to, 1.3F, .7F * (1 - unit(landed / 14)));
    }

    /** Dawn: a low sun rises behind the spot and its light lies across the ground. */
    private static void dawn(Canvas c, Active a, float t) {
        float f = smooth(0, 24, t) * out(a, t, 24), r = a.scale(), clock = clock(c);
        if (f <= 0 || c.solid()) return;
        Vec3 at = a.at(c).add(0, .06, 0);
        if (c.soft()) { c.disc(at, UP, r, AMBER, .28F * f, .02F); c.ring(at, r, .3F, DEEP, .4F * f * (.3F + .7F * under(c))); return; }
        c.disc(at, UP, r, mix(GOLD, ROSE, .35F), .16F * f, .14F * f);
        c.ring(at, r, .22F, GOLD, .7F * f);
        // Rays standing up out of the rim, leaning out, taller toward the sun.
        Vec3 sun = sun(c).multiply(1, 0, 1);
        float east = (float) Math.atan2(sun.z, sun.x);
        int n = minimal() ? 14 : 32;
        for (int i = 0; i < n; i++) {
            float ang = i / (float) n * TWO_PI + clock * .003F, tall = (.8F + 1.8F * (float) Math.pow(.5 + .5 * Math.cos(ang - east), 2)) * (.75F + .25F * sin(clock * .08F + i * 2.3F)), half = TWO_PI / n * .34F;
            c.tri(flat(at, r, ang - half, 0), flat(at, r, ang + half, 0), flat(at, r * 1.12, ang, tall), i % 2 == 0 ? GOLD : mix(GOLD, ROSE, .5F), .38F * f, .38F * f, 0);
        }
        for (int i = 0; i < 10; i++) { float k = Mth.positiveModulo(clock * .008F + hash(14, i), 1); c.glow(flat(at, r * hash(15, i), hash(16, i) * TWO_PI, 2.4 * k), .13F, GOLD, .7F * f * sin(PI * k)); }
    }

    /** Prominence: a loop of light like the ones that stand off the sun, thrown up and over. */
    private static void prominence(Canvas c, Active a, float t) {
        float flight = a.seed(), head = unit(t / flight), tail = unit((t - 7) / flight), f = 1 - smooth(flight + 2, a.piece().ticks, t);
        if (!c.solid()) {
            int n = 26;
            Vec3[] pts = new Vec3[n + 1];
            float[] w = new float[n + 1], big = new float[n + 1], core = new float[n + 1], al = new float[n + 1], dim = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = Mth.lerp(i / (float) n, tail, head), k = i / (float) n;
                Vec3 p = SunbornGeometry.arch(a.origin(), a.target(), u);
                // It is not a wire: it frays and folds as it goes.
                pts[i] = p.add(new Vec3(sin(u * 21 + t * .4F), cos(u * 17 - t * .3F), sin(u * 13 + 2)).scale(.16));
                w[i] = (.2F + 1.1F * sin(PI * k) * (.6F + .4F * k)) * (1 + .15F * sin(u * 26 - t)); big[i] = 2.2F * w[i]; core[i] = .4F * w[i]; al[i] = f * (.25F + .75F * k);
                dim[i] = .3F * al[i];
            }
            if (c.soft()) { for (int i = 0; i <= n; i++) dim[i] = .8F * al[i] * under(c); c.ribbon(pts, w, DEEP, dim); }
            else { c.ribbon(pts, big, AMBER, dim); c.ribbon(pts, w, mix(GOLD, ROSE, .3F), al); c.ribbon(pts, core, WHITE, al); }
        }
        if (t < flight) { Vec3 at = SunbornGeometry.arch(a.origin(), a.target(), head); bloom(c, at, 1.2F, 1); focalRing(c, ground(c, a.target()), 2.4F * (1 - head) + .3F, head, smooth(0, 3, t)); }
        answer(c, a.target(), UP, t - flight, 1.8F, 12);
    }
    private static Vec3 ground(Canvas c, Vec3 at) {
        for (int i = 0; i < 6; i++) { var pos = net.minecraft.core.BlockPos.containing(at.x, at.y - i, at.z); if (!c.level.getBlockState(pos).getCollisionShape(c.level, pos).isEmpty()) return new Vec3(at.x, pos.getY() + 1, at.z); }
        return at.subtract(0, 1, 0);
    }

    // =====================================================================================================
    // Sunflight and Zenith
    // =====================================================================================================

    private static void takeoff(Canvas c, Active a, float t) {
        Vec3 way = norm(a.target().subtract(a.origin()));
        float s = a.scale(), k = t / a.piece().ticks, f = fade(t, a.piece().ticks, .5F, 18);
        if (way.y > .9) {
            burst(c, a.origin().add(0, .07, 0), UP, .3F * s, 2.1F * s, 14, 0, f);
            if (c.glow()) c.ring(a.origin().add(0, .07, 0), (.4F + 2.6F * easeOut(k)) * s, .24F * (1 - k), GOLD, .8F * f);
            clear(c, a.origin().add(0, .4, 0), 1.4F * s, f);
        } else for (int i = 0; i < 3; i++) {
            float u = unit((t - i * 2) / 12);
            if (u > 0 && u < 1 && !c.solid()) c.ring(a.origin().add(0, 1, 0).add(way.scale(-i * 1.1)), way, (.5F + 2 * easeOut(u)) * s * (1 - .2F * i), .3F * (1 - u), 0, TWO_PI, c.soft() ? DEEP : GOLD, (1 - u) * (c.soft() ? under(c) : .9F));
        }
    }

    private static void zenith(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, 1.2, 0);
        float f = fade(t, a.piece().ticks, 1, 22), near = smooth(1, 3.2F, (float) at.distanceTo(c.camera()));
        burst(c, at, null, .4F, 4.2F * easeOut(t / 7), 22, t * .02F, f * (.25F + .75F * near), .45F, .55F, GOLD);
        if (c.glow()) {
            c.glow(at.add(0, .8, 0), 4.6F, WHITE, .6F * fade(t, 12, .5F, 11) * near, a.at(c).y + .05);
            Vec3 feet = a.at(c).add(0, .06, 0);
            for (int i = 0; i < 2; i++) { float u = unit((t - i * 4) / 18); if (u > 0) c.ring(feet, 7 * easeOut(u), .4F * (1 - u), GOLD, .8F * (1 - u)); }
        }
        column(c, a.at(c), .8F, 26, .55F * f * near, easeOut(t / 5), true);
    }
    /** The light goes out of them: sparks falling, a grey ring. */
    private static void spent(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, 1.4, 0);
        motes(c, at, null, 18, t, 30, .05F, 9);
        if (c.soft()) c.ring(a.at(c).add(0, .06, 0), .6F + t * .07F, .2F, ASH, .5F * (1 - t / 30));
        else bloom(c, at, 1.6F * (1 - unit(t / 8)), .6F * (1 - unit(t / 8)) * smooth(1, 2.5F, (float) at.distanceTo(c.camera())));
    }

    // =====================================================================================================
    // Signatures
    // =====================================================================================================

    /** Second Dawn: every light near them bends and pours in, and the ground round them goes dark. */
    private static void drinking(Canvas c, Active a, float t) {
        var held = com.jayptucker.heroesevolved.client.ClientReserves.get(a.entity(), "sunborn");
        float take = smooth(3, 24, t) * (held == null ? 0 : held.eased(com.jayptucker.heroesevolved.sunborn.SunbornService.DRINKING, c.partial));
        if (take <= .01F) return;
        Vec3 feet = a.at(c), heart = feet.add(0, 1.2, 0);
        float full = unit(t / a.seed()), clock = clock(c), r = a.scale(), near = smooth(.8F, 2.6F, (float) heart.distanceTo(c.camera()));
        if (c.soft()) { c.disc(feet.add(0, .04, 0), UP, r, new float[] {.01F, .01F, .02F}, .72F * take * (.4F + .6F * full), 0); }
        clear(c, heart, .6F + 2 * full, take);
        int n = minimal() ? 5 : 11;
        for (int i = 0; i < n && !c.solid(); i++) {
            Vec3 from = flat(feet, r * (.6 + .4 * hash(5, i)), i / (double) n * TWO_PI + hash(6, i), .3 + 3.5 * hash(7, i)), bend = from.lerp(heart, .5).add(0, 2.4, 0);
            Vec3[] pts = new Vec3[15];
            float[] w = new float[15], core = new float[15], al = new float[15], dim = new float[15];
            for (int s = 0; s < 15; s++) {
                float k = s / 14F;
                pts[s] = from.scale((1 - k) * (1 - k)).add(bend.scale(2 * k * (1 - k))).add(heart.scale(k * k));
                w[s] = .2F + .8F * sin(PI * k); core[s] = .3F * w[s];
                al[s] = take * (.6F + .4F * sin(clock * .2F + i)) * (.25F + .5F * (.5F + .5F * sin(k * 14 - clock * .6F))) * (k > .85F ? near : 1); dim[s] = (c.soft() ? .8F * under(c) : .55F) * al[s];
            }
            c.ribbon(pts, w, c.soft() ? DEEP : GOLD, dim);
            if (c.glow()) c.ribbon(pts, core, WHITE, al);
        }
        if (c.glow()) for (int k = 0; k < 4; k++) { float f = Mth.positiveModulo(k / 4F + clock * .022F, 1); c.ring(feet.add(0, .07, 0), r * (1 - f) + .4F, .38F, GOLD, .55F * take * sin(PI * f)); }
    }

    private static void dawnBeam(Canvas c, Active a, float t) {
        if (!last(a, BODY) || !(a.bound(c) instanceof LivingEntity body)) return;
        float age = a.seed() + t, f = smooth(0, 2, age) * (1 - smooth(GIVES - 6, GIVES, age)) * (1 - smooth(3, a.piece().ticks, t));
        boolean self = ConjureArt.self(body);
        Vec3 look = body.getViewVector(c.partial), from = SunbornBody.hands(c, body).add(look.scale(self ? .8 : .4));
        shaft(c, from, a.target(), a.scale() * (self ? .38F : .55F), f, smooth(0, 3, age), 1.4F, GOLD);
        burst(c, from, look, .3F, self ? 1.2F : 2.6F, 16, age * .06F, .8F * f);
        for (int i = 0; i < 2; i++) answer(c, a.target(), look.scale(-1), Mth.positiveModulo(age + i * 4, 8), 2.4F * f, i);
    }

    private static void pillar(Canvas c, Active a, float t) {
        float f = 1 - smooth(18, a.piece().ticks, t), near = smooth(1, 4, (float) a.origin().add(0, 1.5, 0).distanceTo(c.camera()));
        column(c, a.origin(), a.scale() * .5F, 90, f * (.35F + .65F * near), smooth(0, 6, t), true);
        burst(c, a.origin().add(0, .07, 0), UP, 1.4F, 4 + 8 * easeOut(t / 10), 24, t * .01F, fade(t, 26, .5F, 20));
        if (c.glow()) { c.glow(a.origin().add(0, 2.6, 0), 9, WHITE, .6F * fade(t, 12, .5F, 10) * near, a.origin().y + .05); float u = unit(t / 16); c.ring(a.origin().add(0, .1, 0), 24 * easeOut(u), 1.2F * (1 - u), GOLD, .8F * (1 - u)); }
    }

    /** Sunburst: a sun opens behind them and its lenses fan out, each closing on someone. */
    private static void array(Canvas c, Active a, float t) {
        if (a.seed() < 0) return;
        for (Active o : SetPieceClient.running(Piece.SUN_ARRAY)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float fired = -1;
        for (Active ray : SetPieceClient.running(Piece.SUN_RAY)) if (ray.seed() >= 100 && ray.start() >= a.start()) fired = Math.max(fired, ray.age(c.partial));
        float f = fired >= 0 ? 1 - smooth(2, 7, fired) : 1 - smooth(a.seed() + 4, a.piece().ticks, t);
        if (fired < 0 && t > a.seed() + 8) return;
        Entity body = a.bound(c);
        Vec3 feet = a.at(c), look = body == null ? a.facing() : body.getViewVector(c.partial).multiply(1, 0, 1), facing = look.lengthSqr() < 1e-4 ? a.facing() : look.normalize();
        float open = easeOut(t / 12) * f, charge = smooth(8, a.seed(), t), clock = clock(c);
        Vec3 sun = feet.add(facing.scale(-1.1)).add(0, 1.6, 0);
        if (c.glow()) { c.disc(sun, facing, 1.35F * open, GOLD, .08F * open, .2F * open); c.ring(sun, facing, 1.35F * open, .13F, 0, TWO_PI, CORE, .8F * open); }
        burst(c, sun, facing, 1.4F * open, 3.1F * open, 24, clock * .01F, .8F * open, .4F, .55F, GOLD);
        clear(c, sun, 1.6F * open, .22F * open);
        for (int i = 0; i < 12; i++) {
            float fly = easeOut((t - 6 - i * .7F) / 10);
            if (fly > .01F) lens(c, sun.lerp(Sunburst.lens(feet, facing, i), fly), facing, .46F * Math.max(.3F, fly), .7F * f * Math.min(1, fly * 2), .4F * charge, .6F);
        }
    }

    // =====================================================================================================
    // Supers
    // =====================================================================================================

    /** Sunspear: a lens wider than a house, its ring closing on the mark, and a spear of noon that walks away down the aim. */
    private static void spear(Canvas c, Active a, float t) {
        Vec3 aim = a.facing(), high = new Vec3(0, 30, 0);
        float r = a.scale(), k = unit(t / SPEAR_CLOSES), after = t - SPEAR_CLOSES, f = 1 - smooth(SPEAR_SWEEPS, a.piece().ticks, t);
        Vec3 at = ground(c, a.origin().add(aim.scale(SunbornUltimates.Sunspear.swept(t))).add(0, 3, 0)), lens = at.add(high);
        lens(c, lens, UP.scale(-1), 8.5F * easeOut(t / 22), f, after < 0 ? smooth(.15F, 1, k) : 0, 30);
        burst(c, lens, UP, 8.6F * easeOut(t / 22), 13 * easeOut(t / 26), 28, clock(c) * .006F, .7F * f, .4F, .55F, GOLD);
        focalRing(c, a.origin(), (float) SunbornGeometry.ring(r * 1.6, k), k, 1 - smooth(0, 4, after));
        // The lane it will walk is lit before it walks it.
        if (!c.solid() && after < 20) {
            float lane = smooth(6, 26, t) * (1 - smooth(0, 20, after));
            Vec3 end = a.origin().add(aim.scale(SPEAR_LENGTH));
            for (int i = 0; i < 8; i++) { float u = (i + .5F) / 8; c.ring(ground(c, a.origin().lerp(end, u).add(0, 2, 0)).add(0, .06, 0), r * .7F, .12F, c.soft() ? DEEP : GOLD, .45F * lane * (c.soft() ? under(c) : 1) * (.4F + .6F * unit(sin(t * .3F - i * .8F)))); }
        }
        if (after < -1) return;
        column(c, at, r * .72F, 30, f, smooth(-1, 1.5F, after), false);
        burst(c, at.add(0, .08, 0), UP, r * .7F, r * 2.2F, 20, clock(c) * .05F, .9F * f);
        answer(c, a.origin().add(0, .15, 0), UP, after, 4.5F, 80);
        if (c.solid()) return;
        for (int i = 0; i < 3; i++) { float age = after - i * 4; if (age > 0 && age < 24) c.ring(a.origin().add(0, .1, 0), r * .6F + age * .65F, .6F * (1 - age / 24), c.soft() ? DEEP : GOLD, .8F * (1 - age / 24)); }
        // The ground behind it goes on glowing.
        for (int i = 1; i < 9; i++) {
            float ago = i * 3;
            double was = SunbornUltimates.Sunspear.swept(t - ago);
            if (after - ago < 0) break;
            c.disc(ground(c, a.origin().add(aim.scale(was)).add(0, 3, 0)).add(0, .05, 0), UP, r * .8F, c.soft() ? DEEP : mix(CORE, AMBER, i / 9F), (c.soft() ? .4F * under(c) : .4F) * f * (1 - i / 9F), 0);
        }
    }

    /** Aureole: a great halo standing over the party, its light falling in a veil to the ground. */
    private static void aureole(Canvas c, Active a, float t) {
        float f = easeOut(t / 12) * out(a, t, 16), r = a.scale(), clock = clock(c);
        if (f <= .01F || c.solid()) return;
        Vec3 at = a.at(c), top = at.add(0, 4.6, 0);
        float u = c.soft() ? under(c) : 1;
        // Shots drunk by it ring where they went in.
        Boost hits = Hits.sun(c);
        int n = steps(c, at, 72);
        for (int j = 0; j < n; j++) {
            double a0 = j / (double) n * TWO_PI, a1 = (j + 1.0) / n * TWO_PI;
            float ray = .35F + .65F * (.5F + .5F * sin(j * 1.7F + clock * .07F)) * (.5F + .5F * sin(j * .6F - clock * .05F));
            for (int i = 0; i < 4; i++) {
                float h0 = i / 4F, h1 = (i + 1) / 4F;
                Vec3 p0 = flat(at, r * (.72 + .28 * Math.sqrt(1 - h0 * h0 * .6)), a0, 4.6 * h0), p1 = flat(at, r * (.72 + .28 * Math.sqrt(1 - h0 * h0 * .6)), a1, 4.6 * h0),
                        p2 = flat(at, r * (.72 + .28 * Math.sqrt(1 - h1 * h1 * .6)), a1, 4.6 * h1), p3 = flat(at, r * (.72 + .28 * Math.sqrt(1 - h1 * h1 * .6)), a0, 4.6 * h1);
                float b0 = (.04F + .3F * h0 * h0) * ray * f * u + .5F * f * hits.at(p0, 0), b1 = (.04F + .3F * h1 * h1) * ray * f * u + .5F * f * hits.at(p3, 0);
                float[] col = c.soft() ? DEEP : GOLD;
                c.tri(p0, p1, p2, col, b0, b0, b1); c.tri(p0, p2, p3, col, b0, b1, b1);
            }
        }
        float rim = r * (.72F + .28F * (float) Math.sqrt(.4));
        c.ring(top, rim, .5F, c.soft() ? DEEP : GOLD, .75F * f * u);
        if (c.glow()) { c.ring(top, rim, .18F, WHITE, .9F * f); c.ring(at.add(0, .06, 0), r, .2F, GOLD, .5F * f); }
        burst(c, top, UP, rim + .3F, rim + 2.6F * f, 40, clock * .006F, .75F * f, .4F, .55F, GOLD);
    }

    /** Long Day: a second sun, straight overhead, and noon under it. */
    private static void day(Canvas c, Active a, float t) {
        float f = smooth(0, 26, t) * out(a, t, 40), r = a.scale(), clock = clock(c);
        if (f <= .01F || c.solid()) return;
        Vec3 at = a.origin(), sun = at.add(0, 34 - 12 * (1 - easeOut(t / 30)), 0);
        if (c.soft()) c.disc(at.add(0, .06, 0), UP, r, AMBER, .16F * f, .05F * f);
        else { c.glow(sun, 15, GOLD, .4F * f); c.glow(sun, 6.5F, CORE, .95F * f); c.glow(sun, 3.4F, WHITE, f); c.disc(at.add(0, .07, 0), UP, r, CORE, .13F * f, .08F * f); c.ring(at.add(0, .08, 0), r, .5F, GOLD, .6F * f); }
        burst(c, sun, null, 3.4F, 13 * f, 26, clock * .004F, .7F * f, .42F, .55F, GOLD);
        // Wide soft shafts lean down from it to the ring's edge.
        for (int i = 0; i < 9; i++) {
            float ang = i / 9F * TWO_PI + clock * .002F, k = .5F + .5F * sin(clock * .03F + i * 1.9F);
            c.ribbon(new Vec3[] {sun, flat(at, r * (.45 + .5 * hash(3, i)), ang, 0)}, new float[] {.8F, 5.5F}, c.soft() ? DEEP : CORE, new float[] {.16F * f * k * (c.soft() ? under(c) : 1), 0});
        }
        if (t < 40) { float u = unit(t / 34); if (c.glow()) c.ring(at.add(0, .12, 0), r * easeOut(u), 1.4F * (1 - u), WHITE, .8F * (1 - u)); }
    }

    /** Where shots have just been drunk by an Aureole, as light spreading round the strike. */
    private static final class Hits {
        static Boost sun(Canvas c) {
            java.util.List<Active> hits = SetPieceClient.running(Piece.SUN_HIT);
            if (hits.isEmpty()) return (p, h) -> 0;
            return (p, h) -> {
                float g = 0;
                for (int i = 0; i < Math.min(6, hits.size()); i++) { Active hit = hits.get(hits.size() - 1 - i); float d = (float) p.distanceTo(hit.origin()), age = hit.age(c.partial), run = d - age * .35F; g += (float) Math.exp(-run * run) * (1 - unit(age / 14)); }
                return g;
            };
        }
    }
}
