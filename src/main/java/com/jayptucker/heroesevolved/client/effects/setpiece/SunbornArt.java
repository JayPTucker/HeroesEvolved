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
            case SUN_WAKE -> wake(c, a, t);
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

    /** The lens a shot leaves through: it swells as the light goes by, then thins to a ring and is gone. */
    private static void muzzle(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 dir = norm(a.target().subtract(a.origin())), at = a.bound(c) instanceof LivingEntity body ? nearest(c, body, a.origin()) : a.origin();
        boolean self = a.bound(c) instanceof LivingEntity body && ConjureArt.self(body);
        float s = a.scale() * (self ? .6F : 1), after = fade(t, 8, .3F, 7), out = easeOut(t / 7);
        Vec3 glass = at.add(dir.scale(.16));
        lens(c, glass, dir, (.2F + .16F * out) * s, fade(t, 6, .3F, 4), 0, 0);
        Radiance.hoop(c, glass.add(dir.scale(.1 + .35 * out)), dir, (.16F + .42F * out) * s, .1F * s, 0, TWO_PI, SUN, after, .7F, .7F, a.start() % 7);
        // In their own eyes the hand is half a block away: there the lens and the light on the ground say it.
        if (!self) Radiance.corona(c, at, null, .05F * s, 1.1F * s, SUN, after, 1, 1, a.start() % 9 * .1F);
        Radiance.glow(c, at, (self ? .7F : 1.5F) * s, SUN, after, .8F, .6F, 0);
        Radiance.lamp(c, at.add(dir.scale(.4)), 5 + 3 * a.scale(), SUN, 2.4F * after, true, 0, 0);
        if (a.scale() > 1.1F) for (int i = 0; i < 3; i++) arch(c, glass, .16F * s, norm(dir.scale(.5).add(AuroraShapes.on(Vec3.ZERO, across(dir), i * HALF_PI + .6, 1))), i * 1.3F, .5F, .7F * s * sin(PI * unit(t / 10)), .08F * s, 1 - unit(t / 10), SUN, i);
    }
    /** The hand it left from: whichever is nearer where the server said, as drawn. */
    private static Vec3 nearest(Canvas c, LivingEntity body, Vec3 said) {
        Vec3 r = hand(c, body, true), l = hand(c, body, false), mid = r.lerp(l, .5);
        double toRight = r.distanceToSqr(said), toLeft = l.distanceToSqr(said), toMiddle = mid.distanceToSqr(said);
        return toMiddle < Math.min(toRight, toLeft) * .6 ? mid : toRight <= toLeft ? r : l;
    }

    private static void slug(Canvas c, Active a, float t) {
        float flight = Math.max(1, a.seed()), k = t / flight, s = a.scale();
        Vec3 from = OwnHand.start(c, a.origin()), way = a.target().subtract(from);
        if (k < 1) SunbornShapes.slug(c, from.add(way.scale(k)), way, s, 1, (float) way.length() * k);
        // Where it went goes on shining a moment, a soft streak that widens as it cools.
        float cool = unit((t - Math.min(flight, 2)) / 8), streak = .5F * (1 - cool);
        if (streak > .01F) Radiance.column(c, from, from.add(way.scale(Math.min(1, k))), .07F * s, (.16F + .12F * cool) * s, 0, streak, mix(SUN, EMBER, cool), .8F, 0);
    }

    private static void ray(Canvas c, Active a, float t) {
        boolean fired = a.seed() >= 100;
        float f = fade(t, a.piece().ticks, .3F, fired ? 6 : 4);
        shaft(c, a.origin(), a.target(), a.scale() * .5F * (fired ? .55F : 1), f, fired ? smooth(0, 1.5F, t) : 1, .9F, a.seed() % 2 == 1 ? mix(GOLD, ROSE, .4F) : GOLD);
        if (!fired) { burning(c, a.target(), a.origin().subtract(a.target()), .6F, f); return; }
        if (t > 1) answer(c, a.target(), a.origin().subtract(a.target()), t - 1, 1.2F, a.seed() & 63);
        Radiance.lamp(c, a.origin(), 5, SUN, 1.5F * f, false, 0, 0);
    }

    /** The held beam thrown across in one cut. The air it cut stays bright behind it: thin arcs of plasma, cooling from the first. */
    private static void sweep(Canvas c, Active a, float t) {
        Vec3 aim = norm(a.target().subtract(a.origin()).multiply(1, 0, 1)), at = a.bound(c) instanceof LivingEntity body ? body.getPosition(c.partial).add(0, body.getBbHeight() * .7, 0) : a.origin();
        float base = (float) Math.atan2(aim.z, aim.x), k = smooth(0, CUT_TICKS, t), dir = a.seed() >= 0 ? 1 : -1, reach = a.scale();
        float now = base + dir * Mth.lerp(k, -1.05F, 1.05F), beam = 1 - smooth(CUT_TICKS, CUT_TICKS + 3, t);
        shaft(c, flat(at, .7, now, 0), flat(at, reach, now, 0), .24F, beam, 1);
        if (!c.soft()) return;
        Radiance.lamp(c, flat(at, reach * .6, now, 0), 8, SUN, 2.4F * beam, true, .3F, 0);
        int n = 22, rows = minimal() ? 4 : 8;
        for (int row = 0; row < rows; row++) {
            float r = 1.6F + (reach - 1.6F) * (float) Math.pow(row / (rows - 1F), .8), lag = 1.6F * hash(71, row);
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1], hot = new float[n + 1];
            boolean edge = row == rows - 1;
            for (int i = 0; i <= n; i++) {
                float f = i / (float) n * k, age = t - CUT_TICKS * f - lag, ang = base + dir * Mth.lerp(f, -1.05F, 1.05F);
                // The cut air lifts and drifts out a little as it cools.
                line[i] = flat(at, r + .05 * age, ang, .035 * Math.max(0, age) * (hash(72, row) - .3));
                w[i] = (edge ? .34F : .2F + .16F * hash(73, row)) * (.6F + .05F * Math.max(0, age));
                al[i] = (edge ? 1 : .75F) * (1 - unit(age / (edge ? 15 : 11))) * smooth(0, .12F, f) * (age < 0 ? 0 : 1);
            }
            if (edge) Radiance.column(c, line, w, al, SUN, 1, .2F);
            Radiance.plasma(c, line, w, al, mix(PALE, EMBER, unit(t / 16)), .5F, 1 - .6F * unit(t / 16), row * .27F);
        }
        Radiance.halo(c, at, UP, reach, 1.1F, now - (dir > 0 ? 2.1F * k : 0), now + (dir > 0 ? 0 : 2.1F * k), SUN, .8F * (1 - smooth(4, 13, t)), .9F, .8F, .4F);
    }

    // =====================================================================================================
    // Flash
    // =====================================================================================================

    /** A flash: light in shafts through the air, and for a moment everything in front of them is lit and throws its shadow. */
    private static void flash(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 aim = norm(a.target().subtract(a.origin())), at = a.origin();
        float f = fade(t, 13, .4F, 11), reach = 2 + (a.scale() - 2) * easeOut(t / 4);
        boolean round = a.seed() == 1;
        if (round && waking(a)) return;
        float along = round ? 1 : along(c, at, aim, a.scale()), near = smooth(.7F, 2.4F, (float) at.distanceTo(c.camera()));
        Radiance.lamp(c, at.add(aim.scale(round ? 0 : .8)), a.scale() * 1.7F + 3, PALE, 5.5F * f * f + .8F * f, true, .3F, .2F);
        if (!round && along < .98F) {
            Radiance.rays(c, at, aim, .1F, reach * 1.08F, .68F, SUN, f * (1 - along), 5, .85F, .13F + t * .004F);
            Radiance.rays(c, at, aim, .1F, reach * .8F, .4F, PALE, f * (1 - along), 9, 1.3F, .57F - t * .003F);
        }
        // Looked along (or thrown all round) it is a sun opening, whose corona runs out past you.
        Vec3 eye = round ? at : at.add(aim.scale(1.1));
        Radiance.corona(c, eye, null, .1F, (round ? 1 : .55F) * reach, SUN, f * (.25F + .75F * along) * (.4F + .6F * near), 1, easeOut(t / 5), a.start() % 11 * .09F);
        Radiance.glow(c, at.add(aim.scale(.1)), 3.4F, PALE, f, 1, .7F, 0);
        sunlet(c, at.add(aim.scale(.12)), .3F * (1 - unit(t / 9)) * near, 1, 1, 4, 21);
        // A halo of split colour runs out ahead of it, the way light breaks at the edge of a lens.
        float u = easeOut(t / 9);
        if (round) Radiance.halo(c, at.subtract(0, 1.2, 0), UP, a.scale() * u, 1.6F, SUN, .9F * (1 - unit(t / 12)), 1, .7F, 0);
        else Radiance.halo(c, at.add(aim.scale(reach * .72 * u)), aim, reach * .5F * u, .8F, SUN, .5F * (1 - unit(t / 9)), .8F, .8F, 0);
        Vec3 floor = ground(c, at.add(aim.multiply(1, 0, 1).scale(round ? 0 : reach * .55)));
        Radiance.caustic(c, floor, (round ? 1 : .62F) * reach + .5F, 3, .1F, SUN, 1.1F * f, .5F, .4F);
    }

    /** Light left in someone's eyes: the glare that will not go. */
    private static void blind(Canvas c, Active a, float t) {
        if (!c.soft() || !(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || t > a.seed() || !last(a, BODY)) return;
        Vec3 look = foe.getViewVector(c.partial), eyes = foe.getEyePosition(c.partial).add(look.scale(foe.getBbWidth() * .45));
        float s = Math.max(.6F, a.scale()), f = Math.min(1, fade(t, a.seed(), 1, 12)), clock = clock(c);
        if (t < 10) Radiance.corona(c, eyes, null, .06F, 1.3F * s, SUN, 1 - t / 10, 1, 1, a.entity() % 7 * .13F);
        Radiance.glow(c, eyes, .7F * s, SUN, f * (.7F + .3F * sin(clock * .9F + a.entity())), .7F, .5F, 0);
    }

    /** A flare: thrown, then it hangs as a little sun and sinks slowly, lighting the ground under it. */
    private static void flare(Canvas c, Active a, float t) {
        boolean signal = a.scale() > 3, thrown = a.scale() <= 1;
        float life = a.seed(), flight = thrown ? 6 : signal ? 24 : 10;
        if (t > life || !c.soft()) return;
        Vec3 from = OwnHand.start(c, a.origin()), to = a.target();
        if (t < flight) {
            float k = t / flight;
            Vec3 at = from.lerp(to, k).add(0, (signal ? 0 : 1.6) * Math.sin(Math.PI * k), 0);
            SunbornShapes.slug(c, at, to.subtract(from), signal ? 2.2F : .9F, 1, 3);
            return;
        }
        if (thrown) return;
        float age = t - flight, lit = smooth(0, 3, age) * (1 - smooth(life - 30, life, t)), s = signal ? 4.5F : 1, flash = Math.max(0, 1 - age / 9);
        Vec3 at = to.add(0, signal ? -age * .035 : -.05 * Math.sin(t * .04), 0);
        sunlet(c, at, .24F * s * (1 + .5F * flash), lit, 1, signal ? 7 : 5, 31);
        Radiance.corona(c, at, null, .2F * s, 3.4F * s, SUN, flash, 1, easeOut(age / 6), .7F);
        Radiance.lamp(c, at, signal ? 40 : 11, SUN, (1.1F + 3 * flash) * lit, true, .25F, .3F);
        Vec3 floor = ground(c, at);
        if (!signal && at.y - floor.y < 6) Radiance.caustic(c, floor, 3.4F, 1.6F, .1F, SUN, .7F * lit, .2F, .8F);
        // From a signal the light stands in the sky above and below, as it does over the sun in ice, so it is found from far away.
        if (signal) { Radiance.column(c, at, at.add(0, 16, 0), 1.6F, .5F, .8F * lit, 0, SUN, .4F, 0); Radiance.column(c, at, at.subtract(0, 22, 0), 1.6F, .5F, .8F * lit, 0, SUN, .4F, .5F); }
    }

    // =====================================================================================================
    // Sunspot
    // =====================================================================================================

    /** A lens in the sky draws the sunlight together: its caustics close on the spot, and on the tick they meet the column stands there. */
    private static void spot(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float focus = a.seed() & 0xFFFF, r = a.scale(), k = unit(t / focus), after = t - focus;
        boolean night = (a.seed() >> 16 & 1) != 0, steer = false;
        for (Active held : SetPieceClient.running(Piece.SUN_SPOT_HELD)) if (held.origin().distanceToSqr(a.origin()) < 1 && held.start() >= a.start()) steer = true;
        // The lens hangs where the light comes from: high up by day, low and small by night, when it is their own.
        float high = night ? 7 : 13, shut = 1 - smooth(COLUMN_TICKS, COLUMN_TICKS + 9, after), ring = (float) SunbornGeometry.ring(r, k);
        Vec3 at = a.origin(), glass = at.add(0, high, 0);
        if (focus > 2) {
            float open = r * 1.05F * easeOut(t / 10), there = steer ? 1 - smooth(0, 4, after) : shut;
            lens(c, glass, UP.scale(-1), open, there, 0, 0);
            if (night) sunlet(c, glass.add(0, 1.6, 0), .5F * easeOut(t / 8), there, 1, 5, 8);
            // The light between lens and ground narrows exactly as the net under it does.
            float cone = (.3F + .7F * k) * (1 - smooth(-1, 1, after)) * smooth(1, 6, t);
            Radiance.shaft(c, glass, at, open * 1.1F, ring * 1.05F, SUN, .75F * cone, 4, .02F, .2F + t * .002F);
            Radiance.shaft(c, glass, at, open * .7F, ring * .5F, PALE, .7F * cone * k, 2, .02F, .6F - t * .002F);
            focalRing(c, at, ring, k, 1 - smooth(0, 3, after));
        }
        if (after < -1) return;
        if (!steer) column(c, at, r * .62F, high, shut * (1 - smooth(COLUMN_TICKS - 4, COLUMN_TICKS + 9, after)), smooth(-1, 1, after), false);
        answer(c, at.add(0, .05, 0), UP, after, Math.min(3, r * .8F), 80 & 63);
        // It leaves what it is named for: a sunspot, combed and dark at the heart, its cells going cold.
        if (after > 0) Radiance.scar(c, at, r * 1.35F * easeOut(after / 5), 1 - unit((after - 5) / 30), .9F, 1 - smooth(a.piece().ticks - focus - 14, a.piece().ticks - focus, after), .23F);
        if (after > 0 && after < 18) Radiance.caustic(c, at, r * (.7F + 2.2F * easeOut(after / 16)), 1.6F, .05F, SUN, 1.2F * (1 - after / 18), 1.6F, .1F);
    }

    /** The column while it is steered: it stands at the newest place the server named, gliding there from the one before. */
    private static void steered(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Active now = null, before = null;
        for (Active at : SetPieceClient.running(Piece.SUN_SPOT_AT)) if ((at.seed() & ~(1 << 30)) == a.entity() && at.start() >= a.start()) { before = now; now = at; }
        boolean closing = now != null && (now.seed() >> 30 & 1) != 0;
        if (now == null && t > 4) return;
        float r = now == null || closing ? a.scale() : now.scale(), f = closing ? 1 - unit(now.age(c.partial) / 8) : 1;
        Vec3 at = now == null ? a.origin() : before == null ? now.origin() : before.origin().lerp(now.origin(), unit(now.age(c.partial) / 2));
        float high = 13;
        column(c, at, r * .62F, high, f, 1, false);
        lens(c, at.add(0, high, 0), UP.scale(-1), r * 1.05F, f, 0, 0);
        burning(c, at.add(0, .05, 0), UP, r * .9F, f);
        Radiance.caustic(c, at, r * 2, 2, .55F, SUN, 1.2F * f, .4F, .6F);
    }
    /** What it has passed over goes on boiling, then goes cold. */
    private static void scorch(Canvas c, Active a, float t) {
        float k = t / a.piece().ticks;
        if (a.scale() > .1F) Radiance.scar(c, a.origin(), a.scale() * 1.05F, 1 - k, .7F, 1 - smooth(.7F, 1, k), a.start() % 13 * .11F);
    }

    // =====================================================================================================
    // Prism
    // =====================================================================================================

    private static void glass(Canvas c, Active a, float t) {
        int life = a.seed() & 0xFFFF;
        boolean running = (a.seed() >> 16 & 1) != 0, stood = (a.seed() >> 17 & 1) != 0;
        if (t > life || !c.soft()) return;
        Vec3 way = a.target().subtract(a.origin()), at = running ? a.origin().add(way.scale(.42 * t)) : a.origin();
        float size = a.scale() * easeOut(t / PRISM_FORMS), f = 1 - smooth(life - 6, life, t);
        if (stood) {
            // Laid flat underfoot, a plate of glass, and the ground swimming with light under it.
            lens(c, at.add(0, .45, 0), UP, 1.2F * easeOut(t / 4), f, 0, 0);
            Radiance.caustic(c, at.subtract(0, .5, 0), 2.6F, 2.5F, .2F, SUN, .9F * f, .5F, .5F);
            Radiance.lamp(c, at.add(0, .3, 0), 5, SUN, .8F * f, false, .8F, .3F);
            return;
        }
        // Light runs together into a bead, and the bead opens into cut glass.
        if (t < 8) { sunlet(c, at, .22F * a.scale() * (1 - unit(t / 7)), 1, 1, 3, 4); Radiance.halo(c, at, running ? way : null, .75F * a.scale() * easeOut(t / 5), .4F, SUN, 1 - unit(t / 8), 1, .6F, 0); }
        prism(c, at, size, f);
        Radiance.lamp(c, at, 6 * a.scale(), PALE, .75F * f, false, 1, .7F);
        if (running) Radiance.column(c, at, at.subtract(way.scale(Math.min(3, t * .42))), .5F * a.scale(), .1F, .7F * f, 0, SUN, 1, 0);
    }
    /** A beam goes into the glass and comes out as many: the prism blazes and throws its colours all round. */
    private static void split(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float f = fade(t, 10, .3F, 9);
        Radiance.glow(c, a.origin(), 2.6F, PALE, f, 1, .7F, 0);
        Radiance.lamp(c, a.origin(), 9, PALE, 2.4F * f, true, .9F, .1F);
        Radiance.corona(c, a.origin(), null, .12F, 2 * easeOut(t / 5) + .2F, SUN, f, 1, 1, a.start() % 9 * .1F);
        Radiance.halo(c, a.origin(), null, 1.7F * easeOut(t / 7), .9F, SUN, f, 1, .6F, 0);
        // The colours leave by three faces, never evenly: that is where the glass happened to be turned.
        Vec3 to = toCamera(c, a.origin());
        for (int i = 0; i < 3; i++) {
            Vec3 out = AuroraShapes.on(Vec3.ZERO, across(to), i * 2.1F + a.start() % 7 + .5F * hash(91, i), 1);
            Radiance.spectrum(c, a.origin(), out, norm(out.cross(to)), (2.2F + 1.6F * hash(92, i)) * easeOut(t / 4), .3F + .3F * hash(93, i), f, i * .3F);
        }
    }

    // =====================================================================================================
    // The fighting style and the tree
    // =====================================================================================================

    /** The heel's cut: a crescent of sun, white where it is thickest and nothing at its horns, left hanging where the heel went. */
    private static void crescent(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 aim = a.facing(), side = aim.cross(UP), at = a.at(c).add(0, .9, 0);
        float k = easeOut(t / com.jayptucker.heroesevolved.sunborn.SunbornMotion.CRESCENT_SWEPT), f = 1 - smooth(4, a.piece().ticks, t), clock = clock(c);
        int n = 26;
        Vec3[][] line = new Vec3[3][n + 1];
        float[][] w = new float[3][n + 1], al = new float[3][n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n * k, thick = sin(PI * u / Math.max(.05F, k));
            double ang = Mth.lerp(u, -1.35, 1.35);
            Vec3 way = aim.scale(Math.cos(ang)).add(side.scale(Math.sin(ang))), p = at.add(way.scale(2 + t * .05)).add(0, -.75 + 1.7 * u, 0);
            for (int s = 0; s < 3; s++) {
                line[s][i] = s == 0 ? p : p.add(way.scale((s == 1 ? .24 : -.28) * thick + .05 * sin(u * 9 + clock * .4F + s))).add(0, .07 * s * thick, 0);
                w[s][i] = (s == 0 ? .5F : .2F) * thick; al[s][i] = f * Math.min(1, thick * 2) * (s == 0 ? 1 : .85F);
            }
        }
        Radiance.column(c, line[0], w[0], al[0], SUN, 1, .2F);
        Radiance.plasma(c, line[1], w[1], al[1], SUN, .6F, .9F, .1F); Radiance.plasma(c, line[2], w[2], al[2], EMBER, .6F, .7F, .6F);
        Radiance.lamp(c, line[0][n], 6, SUN, 1.8F * f, true, 0, 0);
        if (t < 6) sunlet(c, line[0][n], .15F, 1 - t / 6, 1, 0, 2);
    }

    /** The afterimage is the player: their own skin, armour and held things, hung in the air where they were, with the sun behind it. */
    private static void image(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        if (a.bound(c) instanceof AbstractClientPlayer body && HUNG.getOrDefault(a.entity(), -1L) != a.start()) {
            if (HUNG.size() > 64) HUNG.clear();
            HUNG.put(a.entity(), a.start());
            SpeedAfterimages.blur(body, at, body.yBodyRot, SpeedAfterimages.GOLD, a.seed(), 1);
        }
        float f = fade(t, a.seed(), 1, 8);
        Vec3 heart = at.add(0, 1, 0);
        Radiance.corona(c, heart.subtract(toCamera(c, heart).scale(.3)), null, .3F, 1.7F, SUN, .55F * f, 1, 1, .3F);
        if (t > a.seed() - 6) { spray(c, heart, null, 9, t - a.seed() + 6, 14, .12F, .07F, 7); Radiance.lamp(c, heart, 5, SUN, 1.2F * f, false, 0, 0); }
    }

    /** Light from here to there: they go as light goes, and it breaks into its colours behind them. */
    private static void step(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float k = easeOut(t / 2), f = 1 - smooth(1, 9, t), tail = easeOut((t - 2) / 7);
        Vec3 way = a.target().subtract(a.origin());
        float[][] tints = {{1, .4F, .3F}, SUN, {1, .92F, .5F}, PALE, {.72F, .84F, 1}};
        if (f > 0) for (int i = 0; i < 5; i++) {
            int n = 10;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            double y = -.62 + .31 * i;
            for (int j = 0; j <= n; j++) {
                float u = Mth.lerp(j / (float) n, .8F * tail, k);
                // The bands leave as one white ray and part as they go.
                line[j] = a.origin().add(way.scale(u)).add(0, y * (.35 + .65 * sin(PI * Math.min(1, u))) , 0);
                w[j] = .3F * sin(PI * Math.min(1, .06F + u * .94F)) + .05F; al[j] = f * (.35F + .65F * j / n);
            }
            Radiance.column(c, line, w, al, tints[i], 1, i * .2F);
        }
        Vec3 land = a.target().subtract(0, .95, 0);
        Radiance.caustic(c, land, 2.6F, 1.2F, 1 - easeOut(t / 8), SUN, 1.2F * (1 - unit(t / 12)), .4F, .2F);
        Radiance.hoop(c, land.add(0, .08, 0), UP, .4F + 1.3F * easeOut(t / 9), .16F, 0, TWO_PI, SUN, 1 - unit(t / 11), .7F, .7F, 0);
        Radiance.lamp(c, a.target(), 7, PALE, 2.2F * f, true, 0, 0); Radiance.lamp(c, a.origin(), 5, SUN, 1.4F * f, true, 0, 0);
        for (int i = 0; i < 4; i++) arch(c, land.subtract(0, .3, 0), .4F, norm(new Vec3(cos(i * 1.6F + .4F), .9, sin(i * 1.6F + .4F))), i, .5F, .8F * sin(PI * unit(t / 11)), .09F, 1 - unit(t / 11), SUN, i);
    }

    /** Halo Rounds: rings of sun left round a foe, one for each shot. */
    private static void halo(Canvas c, Active a, float t) {
        if (!c.soft() || !(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || !last(a, BODY) || SetPieceClient.superseded(a, Piece.SUN_HALO_BURST, c.level.getGameTime())) return;
        float f = Math.min(1, fade(t, a.piece().ticks, 2, 20)), r = foe.getBbWidth() * .8F + .2F;
        for (int i = 0; i < a.seed(); i++) {
            float tilt = .35F * (i == 0 ? 1 : -1), spin = clock(c) * .05F * (i == 0 ? 1 : -1.3F), pop = i == a.seed() - 1 ? 1 + .8F * (1 - easeOut(t / 6)) : 1;
            Vec3 axis = new Vec3(Math.sin(tilt) * Math.cos(spin), Math.cos(tilt), Math.sin(tilt) * Math.sin(spin)), at = middle(c, foe).add(0, (i - .5) * .4 * foe.getBbHeight() * .5, 0);
            Radiance.hoop(c, at, axis, r * pop, .15F, 0, TWO_PI, SUN, f, .7F, .8F, i * .4F);
            // A bead of the sun runs round each ring.
            sunlet(c, AuroraShapes.on(at, across(axis), clock(c) * .22F * (i == 0 ? 1 : -1) + i, r * pop), .065F, f, 1, 0, i);
        }
        Radiance.lamp(c, middle(c, foe), 3.5F, SUN, .5F * a.seed() * f, false, 0, 0);
    }
    /** The rings go in and a sun goes out. */
    private static void haloBurst(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 at = on(c, a);
        float r = a.scale(), k = easeOut(t / 9), f = 1 - smooth(5, a.piece().ticks, t);
        sunlet(c, at, .42F * r * sin(PI * Math.min(1, .25F + t / 14)), f, 1 - .4F * unit(t / 14), 7, 14);
        Radiance.corona(c, at, null, .2F * r, r * 1.7F, SUN, f, 1, k, .2F);
        answer(c, at, toCamera(c, at), t, r * .55F, a.entity() & 63);
        Radiance.hoop(c, at, UP, r * (.2F + .9F * k), .2F, 0, TWO_PI, SUN, f, .9F, .8F, 0);
        Radiance.halo(c, at, null, r * 1.05F * k, .8F, SUN, .9F * f, 1, .7F, 0);
        Radiance.lamp(c, at, r * 3 + 3, SUN, 3 * f, true, .3F, 0);
    }

    /** Sun Lamp: a little sun hung in two turning rings, its light moving over the ground as it does through water. */
    private static void lamp(Canvas c, Active a, float t) {
        if (!c.soft() || !last(a, PLACE)) return;
        float age = a.seed() + t, f = smooth(0, 12, age) * (1 - smooth(42, a.piece().ticks, t)), clock = clock(c);
        Vec3 at = a.origin().add(0, .08 * Math.sin(clock * .06), 0);
        sunlet(c, at, .23F * f, f, 1, 5, 17);
        for (int i = 0; i < 2; i++) {
            Vec3 axis = new Vec3(Math.sin(clock * .03 + i * 1.6) * .8, 1 - .5 * i, Math.cos(clock * .03 + i * 1.6) * .8);
            Radiance.hoop(c, at, axis, .52F + .16F * i, .055F, 0, TWO_PI, PALE, f, .15F, .7F, i);
        }
        Radiance.lamp(c, at, a.scale() * 1.05F, SUN, 2 * f * (.95F + .05F * sin(clock * .3F)), true, .45F, .15F);
    }

    /** Sunlight on the undead: their skin comes up in cells like the sun's own, and no flame. */
    private static void seared(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 at = on(c, a);
        float f = fade(t, a.piece().ticks, 1, 12), s = a.scale();
        Radiance.glow(c, at, 2 * s, SUN, .7F * f, .15F, .8F, a.entity() % 9);
        Radiance.corona(c, at.subtract(toCamera(c, at).scale(.3)), null, .35F * s, 1.7F * s, EMBER, .8F * f, 1, 1, .4F);
        loops(c, at, .42F * s, 5, 1, f, 18, a.entity() & 63);
        Radiance.lamp(c, at, 4, SUN, .8F * f, false, 0, 0);
    }

    /** A pool of sunlight: the ground swims with it as the floor of a bright sea does. */
    private static void pool(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float life = Math.min(a.seed(), a.piece().ticks), f = smooth(0, 10, t) * (1 - smooth(life - 14, life, t)), r = a.scale(), clock = clock(c);
        if (f <= 0) return;
        Radiance.caustic(c, a.origin(), r / .9F, 1.6F, .16F + .05F * sin(clock * .08F), SUN, 1.25F * f, 1, .7F);
        Radiance.lamp(c, a.origin().add(0, 1.3, 0), r * 2.2F + 1, SUN, .7F * f, false, .6F, .2F);
    }

    /** Searing Point and Sunburst's marks: an eclipse that faces you and closes on them, a bead of sun running round its edge. */
    private static void sear(Canvas c, Active a, float t) {
        if (!c.soft() || a.seed() < 0 || !(a.bound(c) instanceof LivingEntity foe) || !foe.isAlive() || !last(a, BODY)) return;
        for (Active o : SetPieceClient.running(Piece.SUN_SEAR)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float k = unit(a.seed() / 100F + t / SEAR_CLOSES), f = 1 - smooth(4, a.piece().ticks, t), r = a.scale() * (1.5F - 1.2F * k);
        Vec3 at = middle(c, foe), axis = toCamera(c, at);
        // The ring stands just in front of them and its light streams off it behind, so the body is what the sun is hidden by.
        Vec3 front = at.add(axis.scale(foe.getBbWidth() * .8));
        Radiance.corona(c, at.subtract(axis.scale(.2)), null, r, r + .55F + .5F * k, SUN, (.5F + .5F * k) * f, 1, 1, .1F);
        Radiance.halo(c, front, null, r, .2F, mix(SUN, PALE, k), (.6F + .4F * k) * f, .3F, .5F, .2F);
        Vec3[] b = across(axis);
        Radiance.glow(c, AuroraShapes.on(front, b, HALF_PI + k * TWO_PI * 2, r), .3F + .4F * k, PALE, f, 1, .2F, 0);
        if (k > .6F) Radiance.glow(c, front, r * 3, SUN, (k - .6F) * 1.6F * f, .3F, .4F, 0);
        Radiance.lamp(c, at, 3 + 2 * k, SUN, (.3F + k) * f, false, 0, 0);
    }

    /** Share the Sun: a prominence reaches from one to the other, and little suns cross it. */
    private static void share(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float flight = Math.max(1, a.seed()), k = easeIn(t / flight) * .4F + .6F * unit(t / flight), landed = t - flight;
        Vec3 to = on(c, a), way = to.subtract(a.origin());
        double high = 1 + way.length() * .08;
        float gone = unit(landed / 9);
        if (gone < 1) {
            int n = 20;
            for (int s = 0; s < 2; s++) {
                Vec3[] line = new Vec3[n + 1];
                float[] w = new float[n + 1], al = new float[n + 1];
                for (int i = 0; i <= n; i++) {
                    float u = Mth.lerp(i / (float) n, gone, k);
                    line[i] = a.origin().add(way.scale(u)).add(0, Math.sin(Math.PI * u) * high, 0).add(new Vec3(sin(u * 9 + t * .3F + s * 3), cos(u * 8 - t * .2F + s * 3), sin(u * 7 + s * 3 + 1)).scale(.13 * sin(PI * u)));
                    w[i] = .16F + .14F * sin(PI * u); al[i] = .9F * (1 - gone) * smooth(0, .14F, i / (float) n);
                }
                Radiance.plasma(c, line, w, al, s == 0 ? SUN : DAWN, .7F, .7F, s * .5F);
            }
        }
        for (int i = 0; i < 3; i++) {
            float u = k * 1.25F - i * .12F;
            if (u > 0 && u < 1) { Vec3 at = a.origin().add(way.scale(u)).add(0, Math.sin(Math.PI * u) * high, 0); sunlet(c, at, .17F - .04F * i, 1, 1, i == 0 ? 3 : 0, i); if (i == 0) Radiance.lamp(c, at, 5, SUN, 1.1F, true, 0, 0); }
        }
        if (landed <= 0) return;
        for (int i = 0; i < 3; i++) { float age = landed - i * 3; if (age > 0 && age < 16) Radiance.hoop(c, to.add(0, -.9 + age * .13, 0), UP, .72F, .13F, 0, TWO_PI, SUN, 1 - age / 16, .4F, .8F, i * .3F); }
        Radiance.corona(c, to.subtract(toCamera(c, to).scale(.3)), null, .4F, 2, SUN, 1 - unit(landed / 16), 1, easeOut(landed / 6), .6F);
        Radiance.lamp(c, to.add(0, .3, 0), 6, SUN, 1.6F * (1 - unit(landed / 16)), false, 0, 0);
    }

    /** Dawn: half a sun stands up out of the ground on the eastern edge, and by its low light everyone's shadow lies long. */
    private static void dawn(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float f = smooth(0, 24, t) * out(a, t, 24), r = a.scale(), clock = clock(c), risen = easeOut(t / 34) * out(a, t, 30);
        if (f <= 0) return;
        Vec3 at = a.at(c), east = new Vec3(1, 0, 0), rim = at.add(east.scale(r * .98)), orb = rim.add(0, -1.45 + 1.6 * risen, 0);
        Radiance.star(c, orb, 1.35F, Math.min(1, f * 2), .82F, .8F, .6F);
        Radiance.corona(c, orb, null, 1.31F, 4.2F, DAWN, .7F * f, 1, risen, .25F);
        Radiance.glow(c, orb.add(0, .3, 0), 6.5F, DAWN, .35F * f, 0, .4F, 0);
        loops(c, orb, 1.35F, 6, .9F, f, 70, 41);
        // Its rays stand up through the air over the place, and lie along the ground toward the west.
        Radiance.rays(c, orb, UP, 1.3F, r * 1.15F, 1.5F, DAWN, .55F * f, 7, 1.15F, .2F + clock * .0002F);
        Radiance.lamp(c, orb.add(east.scale(-.4)).add(0, 1.7, 0), r * 2.7F, DAWN, 3.2F * f, true, .25F, .1F);
        Radiance.caustic(c, at, r / .9F, 2, 0, DAWN, .55F * f, 1.2F, .9F);
        Radiance.halo(c, at.add(0, .1, 0), UP, r, .55F, DAWN, .7F * f, .35F, .8F, .1F);
    }

    /** Prominence: a loop like the ones that stand off the sun, thrown up and over, raining as it falls. */
    private static void prominence(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float flight = a.seed(), head = unit(t / flight), tail = unit((t - 8) / flight), f = 1 - smooth(flight + 3, a.piece().ticks, t), clock = clock(c);
        Vec3 way = norm(a.target().subtract(a.origin())), side = norm(way.cross(UP));
        int n = 30;
        for (int s = 0; s < (minimal() ? 2 : 4); s++) {
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, u = Mth.lerp(k, tail, head), body = sin(PI * Math.min(1, .15F + .85F * k));
                // Strands on one field: they part at the top of the loop and meet again at its feet.
                float turn = s * HALF_PI + u * 4 + clock * .06F, off = .95F * sin(PI * u) * (s == 0 ? .2F : 1);
                line[i] = SunbornGeometry.arch(a.origin(), a.target(), u).add(side.scale(off * cos(turn))).add(0, off * sin(turn), 0);
                w[i] = (s == 0 ? .46F : .26F) * (.35F + body); al[i] = f * (.3F + .7F * k) * smooth(0, .16F, k) * Math.min(1, body * 2);
            }
            Radiance.plasma(c, line, w, al, s == 0 ? SUN : s == 1 ? DAWN : PALE, .7F, s == 0 ? .9F : .7F, s * .23F);
        }
        // Coronal rain: beads that slip off the arch and fall.
        for (int i = 0; i < 6; i++) {
            float u = .2F + .7F * hash(61, i), born = u * flight + 1, age = t - born;
            if (age <= 0 || age > 13) continue;
            Vec3 at = SunbornGeometry.arch(a.origin(), a.target(), u).add(side.scale(.4 * (hash(62, i) - .5))).add(0, -.035 * age * age, 0);
            Radiance.column(c, at.add(0, .3 + .06 * age, 0), at, .02F, .1F, 0, 1 - age / 13, SUN, .4F, i); Radiance.glow(c, at, .32F, SUN, 1 - age / 13, .8F, .1F, 0);
        }
        if (t < flight) {
            Vec3 at = SunbornGeometry.arch(a.origin(), a.target(), head);
            sunlet(c, at, .34F, 1, 1, 5, 9);
            Radiance.lamp(c, at, 12, SUN, 1.8F, true, 0, 0);
            focalRing(c, ground(c, a.target()), 2.4F * (1 - head) + .3F, head, smooth(0, 3, t));
        }
        answer(c, a.target(), UP, t - flight, 1.8F, 12);
    }
    static Vec3 ground(Canvas c, Vec3 at) {
        for (int i = 0; i < 6; i++) { var pos = net.minecraft.core.BlockPos.containing(at.x, at.y - i, at.z); if (!c.level.getBlockState(pos).getCollisionShape(c.level, pos).isEmpty()) return new Vec3(at.x, pos.getY() + 1, at.z); }
        return at.subtract(0, 1, 0);
    }

    // =====================================================================================================
    // Sunflight and Zenith
    // =====================================================================================================

    private static void takeoff(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 way = norm(a.target().subtract(a.origin()));
        float s = a.scale(), k = t / a.piece().ticks, f = fade(t, a.piece().ticks, .5F, 18);
        if (way.y > .9) {
            Vec3 at = a.origin().add(0, .07, 0);
            Radiance.caustic(c, at, 4.2F * s, 1.4F, 1 - easeOut(t / 9), SUN, 1.5F * f, .3F, .1F);
            Radiance.caustic(c, at, (.6F + 3.4F * easeOut(k)) * s, 1.4F, .05F, SUN, f, 1.6F, .6F);
            Radiance.glow(c, at.add(0, .3, 0), 2.6F * s, SUN, f, .7F, .6F, 0);
            Radiance.lamp(c, at.add(0, .9, 0), 8 * s, SUN, 2.6F * f, true, .4F, 0);
            for (int i = 0; i < 6; i++) { float ang = i * TWO_PI / 6 + .3F, u = unit((t - hash(3, i) * 3) / (11 + 5 * hash(2, i))); arch(c, flat(at, .5 * s, ang, -.35), .5F * s, norm(new Vec3(cos(ang) * .7, 1, sin(ang) * .7)), ang, .45F, 1.3F * s * (.6F + .6F * hash(1, i)) * sin(PI * u), .13F * s, 1 - u, SUN, i); }
        } else for (int i = 0; i < 3; i++) {
            float u = unit((t - i * 2) / 13);
            if (u <= 0 || u >= 1) continue;
            Vec3 at = a.origin().add(0, 1, 0).add(way.scale(-i * 1.1));
            Radiance.hoop(c, at, way, (.5F + 2 * easeOut(u)) * s * (1 - .2F * i), .26F * s, 0, TWO_PI, SUN, 1 - u, .8F, .8F, i * .3F);
            if (i == 0) { Radiance.halo(c, at, way, (.6F + 2.6F * easeOut(u)) * s, .9F, SUN, 1 - u, 1, .6F, 0); Radiance.corona(c, at, null, .3F, 3 * s, SUN, 1 - u, 1, easeOut(u * 3), .4F); }
        }
    }

    /**
     * Zenith: for a moment they stand where the moon stands. A sun lights behind them, whichever side you see them from, so
     * they are the dark in the middle of its corona; then it is in them, and its light goes up.
     */
    private static void zenith(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 feet = a.at(c), at = feet.add(0, 1.15, 0), to = toCamera(c, at), behind = at.subtract(to.scale(1.1));
        float f = fade(t, a.piece().ticks, 1, 22), near = smooth(1, 3.2F, (float) at.distanceTo(c.camera())), open = easeOut(t / 7), sun = open * (1 - smooth(14, 30, t));
        Radiance.star(c, behind, 1.35F * sun, near, .92F, .5F, .9F);
        Radiance.corona(c, behind, null, 1.3F * Math.max(.3F, sun), 6.4F * Math.max(.25F, open), SUN, .85F * f * near, 1, open, .35F);
        Radiance.glow(c, behind, 8, SUN, .55F * f * near, .05F, .5F, 0);
        if (t < 26) loops(c, behind, 1.35F * sun, 9, .6F, near * (1 - smooth(16, 26, t)), 22, 77);
        // The diamond ring: the last bead of sun getting past their shoulder.
        float gem = Math.max(0, 1 - Math.abs(t - 5) / 5);
        if (gem > 0) Radiance.glow(c, AuroraShapes.on(at.add(to.scale(.4)), across(to), .9, 1.3), 2.6F, PALE, gem * near, 1, .5F, 0);
        Radiance.halo(c, behind, null, 3.4F * easeOut(t / 10), 1.1F, SUN, .55F * (1 - unit(t / 18)) * near, .8F, .5F, 0);
        Radiance.lamp(c, at.add(to.scale(-.9)).add(0, .7, 0), 22, SUN, 3.2F * f * f + .3F * f, true, .25F, .2F);
        Radiance.caustic(c, feet, 10 * easeOut(t / 14) + .5F, 3, .3F * (1 - unit(t / 14)), SUN, 1.3F * (1 - unit(t / 26)), .6F, .4F);
        column(c, feet, .5F, 26, .55F * f * near * smooth(3, 8, t), easeOut((t - 3) / 6), true);
    }
    /** The light goes out of them: the moon crosses, the ring of fire breaks, and the last of the plasma falls. */
    private static void spent(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 at = a.at(c).add(0, 1.2, 0), behind = at.subtract(toCamera(c, at).scale(.7));
        float k = unit(t / 30), near = smooth(1, 2.5F, (float) at.distanceTo(c.camera()));
        Radiance.eclipse(c, behind, null, .95F * (1 - .35F * k), near * (1 - smooth(16, 30, t)), .1F + k * .2F, 1.2F * (1 - unit(t / 9)), mix(SUN, EMBER, k), .2F);
        Radiance.corona(c, behind, null, .95F * (1 - .35F * k), 2.4F, mix(SUN, EMBER, k), near * (1 - unit(t / 16)), 1, 1, .5F);
        Radiance.lamp(c, at, 7, EMBER, 1.5F * (1 - k), true, 0, 0);
        spray(c, at, null, 12, t, 30, .08F, .08F, 9);
    }

    // =====================================================================================================
    // Signatures
    // =====================================================================================================

    /** Second Dawn: they eclipse the sun in their own hands. The ground goes dark, and every light near them bends and pours in. */
    private static void drinking(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        var held = com.jayptucker.heroesevolved.client.ClientReserves.get(a.entity(), "sunborn");
        float take = smooth(3, 24, t) * (held == null ? 0 : held.eased(com.jayptucker.heroesevolved.sunborn.SunbornService.DRINKING, c.partial));
        if (take <= .01F) return;
        Vec3 feet = a.at(c), heart = a.bound(c) instanceof LivingEntity body ? SunbornBody.hands(c, body).add(body.getViewVector(c.partial).scale(.55)) : feet.add(0, 1.2, 0);
        float full = unit(t / a.seed()), clock = clock(c), r = a.scale(), near = smooth(.8F, 2.6F, (float) heart.distanceTo(c.camera())), size = .26F + .62F * full;
        Radiance.drain(c, feet, r, .8F + .6F * full, .9F * (.4F + .6F * full), take, SUN, .4F);
        // The day itself goes dim behind them.
        Radiance.glow(c, heart.subtract(toCamera(c, heart).scale(1.4)), 7 + 9 * full, DUSK, .62F * full * take, 0, 0, 0);
        Radiance.eclipse(c, heart, null, size, take * (.35F + .65F * near), .12F + .02F * sin(clock * .1F), .35F + .9F * smooth(.8F, 1, full), SUN, .3F);
        Radiance.corona(c, heart, null, size * .98F, size * 3.6F, SUN, take * near, 1, 1, .15F + clock * .0004F);
        Radiance.halo(c, heart, null, 1.5F + 1.9F * full, .8F, SUN, .6F * take * near, 1, .7F, .3F);
        Radiance.lamp(c, heart, r, SUN, (.5F + 1.6F * full) * take, true, .3F, .1F);
        streams(c, feet, heart, r, take, near);
    }
    /** Light drawn in from all round: each stream comes off the ground far out, rises, and winds once round before it goes in. */
    private static void streams(Canvas c, Vec3 feet, Vec3 heart, float r, float take, float near) {
        float clock = clock(c);
        int n = minimal() ? 3 : 6, m = 18;
        for (int i = 0; i < n; i++) {
            float turn = i / (float) n * TWO_PI + hash(6, i), far = r * (.55F + .4F * hash(5, i));
            Vec3[] line = new Vec3[m];
            float[] w = new float[m], al = new float[m];
            for (int s = 0; s < m; s++) {
                float k = s / (m - 1F), out = far * (1 - k) * (1 - k * .6F);
                line[s] = flat(new Vec3(heart.x, Mth.lerp(k * k * (3 - 2 * k), feet.y + .15 + 1.6 * hash(7, i), heart.y), heart.z), out, turn + 2.6F * k * k + clock * .012F, 1.1 * sin(PI * k) * (.4 + hash(8, i)));
                w[s] = (.22F + .5F * sin(PI * k)) * (1 - .6F * k);
                al[s] = .7F * take * smooth(0, .45F, k) * (.6F + .4F * sin(k * 9 - clock * .45F + i)) * (1 - smooth(.86F, 1, k)) * (k > .8F ? .3F + .7F * near : 1);
            }
            Radiance.column(c, line, w, al, i % 3 == 0 ? DAWN : SUN, 1, i * .17F);
        }
    }

    /** The beam itself is as it was; round where it leaves, totality ends: the diamond ring, and the corona thrown forward. */
    private static void dawnBeam(Canvas c, Active a, float t) {
        if (!last(a, BODY) || !(a.bound(c) instanceof LivingEntity body)) return;
        float age = a.seed() + t, f = smooth(0, 2, age) * (1 - smooth(GIVES - 6, GIVES, age)) * (1 - smooth(3, a.piece().ticks, t));
        boolean self = ConjureArt.self(body);
        Vec3 look = body.getViewVector(c.partial), from = SunbornBody.hands(c, body).add(look.scale(self ? .8 : .4));
        float size = a.scale() * (self ? .38F : .55F), s = self ? .45F : 1;
        shaft(c, from, a.target(), size, f, smooth(0, 3, age), 1.4F, GOLD);
        if (!c.soft()) return;
        sunlet(c, from, .5F * s, f, 1, 6, 27);
        Radiance.corona(c, from, null, .4F * s, 4.2F * s, SUN, f, 1, 1, .5F + age * .002F);
        if (age < 8) { Radiance.eclipse(c, from, null, .7F * s, 1 - age / 8, .12F, 2.4F, SUN, .3F); Radiance.halo(c, from, look, (1 + 4 * easeOut(age / 8)) * s, 1.4F * s, SUN, 1 - age / 8, 1, .5F, 0); }
        double long_ = from.distanceTo(a.target());
        Radiance.lamp(c, from, 14, SUN, 3 * f, true, .2F, 0);
        for (int i = 1; i <= 2; i++) Radiance.lamp(c, from.lerp(a.target(), Math.min(1, i * 11 / Math.max(1, long_))), 12, SUN, 2.4F * f, true, .2F, i * .3F);
        burning(c, a.target(), look.scale(-1), 2.2F, f * smooth(1, 4, age));
    }

    private static void pillar(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float f = 1 - smooth(18, a.piece().ticks, t), near = smooth(1, 4, (float) a.origin().add(0, 1.5, 0).distanceTo(c.camera()));
        Vec3 at = a.origin();
        column(c, at, a.scale() * .5F, 90, f * (.35F + .65F * near), smooth(0, 6, t), true);
        Radiance.corona(c, at.add(0, 2.6, 0), null, .8F, 13, SUN, fade(t, 26, .5F, 20) * near, 1, easeOut(t / 12), .3F);
        Radiance.glow(c, at.add(0, 2.6, 0), 15, SUN, fade(t, 14, .5F, 12) * near, .4F, .5F, 0);
        Radiance.lamp(c, at.add(0, 3, 0), 34, SUN, 5 * fade(t, 30, .5F, 26), true, .3F, 0);
        Radiance.caustic(c, at, 24 * easeOut(t / 16) + 1, 4, .2F * (1 - unit(t / 16)), SUN, 1.3F * (1 - unit(t / 26)), 1, .5F);
        Radiance.scar(c, at, 6 * easeOut(t / 8), 1 - unit((t - 6) / 34), .8F, f, .4F);
        for (int i = 0; i < 9; i++) { float ang = i * TWO_PI / 9, u = unit((t - hash(3, i) * 4) / (20 + 9 * hash(2, i))); arch(c, flat(at, 1.8, ang, -.6), 1.1F, norm(new Vec3(cos(ang) * .8, 1, sin(ang) * .8)), ang, .5F, 4.5F * (.5F + .7F * hash(1, i)) * sin(PI * u), .34F, 1 - u, i % 3 == 0 ? DAWN : SUN, i); }
    }

    /** Sunburst: a sun comes up behind them and glass opens round it, each lens finding someone. */
    private static void array(Canvas c, Active a, float t) {
        if (a.seed() < 0 || !c.soft()) return;
        for (Active o : SetPieceClient.running(Piece.SUN_ARRAY)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float fired = -1;
        for (Active ray : SetPieceClient.running(Piece.SUN_RAY)) if (ray.seed() >= 100 && ray.start() >= a.start()) fired = Math.max(fired, ray.age(c.partial));
        float f = fired >= 0 ? 1 - smooth(2, 7, fired) : 1 - smooth(a.seed() + 4, a.piece().ticks, t);
        if (fired < 0 && t > a.seed() + 8) return;
        Entity body = a.bound(c);
        Vec3 feet = a.at(c), look = body == null ? a.facing() : body.getViewVector(c.partial).multiply(1, 0, 1), facing = look.lengthSqr() < 1e-4 ? a.facing() : look.normalize();
        float open = easeOut(t / 12) * f, charge = smooth(8, a.seed(), t);
        Vec3 sun = feet.add(facing.scale(-1.35)).add(0, 3.05 - 1.6 * (1 - easeOut(t / 14)), 0);
        float near = smooth(1.6F, 3.4F, (float) sun.distanceTo(c.camera()));
        Radiance.star(c, sun, .95F * open, near, .85F + .15F * charge, .7F, .5F);
        Radiance.corona(c, sun, null, .93F * open, 3.6F * open, SUN, .9F * f * near, 1, open, .2F);
        Radiance.glow(c, sun, 6 * open, SUN, (.25F + .3F * charge) * f * near, .05F, .4F, 0);
        loops(c, sun, .95F * open, 7, .8F, f * near, 50, 19);
        Radiance.lamp(c, sun.add(0, 1.2, 0), 18, SUN, (1.2F + 2 * charge) * open, true, .2F, 0);
        for (int i = 0; i < 12; i++) {
            float fly = easeOut((t - 6 - i * .7F) / 10);
            if (fly <= .01F) continue;
            Vec3 at = sun.lerp(Sunburst.lens(feet, facing, i), fly);
            float r = .5F * Math.max(.3F, fly);
            Radiance.lens(c, at, facing, r, r * .22F, f * Math.min(1, fly * 2), .8F, SUN);
            Radiance.halo(c, at, facing, r, .16F, SUN, .8F * f * Math.min(1, fly * 2), .7F, .8F, i * .13F);
            // Each fills with light, drawn to a bead in front of it.
            if (charge > .02F) { gather(c, at, at.add(facing.scale(.75)), r * .9F, .8F * charge * f); Radiance.star(c, at.add(facing.scale(.75)), .1F * charge, f, 1, 0, i * .1F); Radiance.glow(c, at.add(facing.scale(.75)), .8F * charge, SUN, f, .7F, .3F, i); }
        }
    }

    // =====================================================================================================
    // Supers
    // =====================================================================================================

    /** Sunspear: a lens wider than a house, its light closing on the mark, and a spear of noon that walks away down the aim. */
    private static void spear(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        Vec3 aim = a.facing(), high = new Vec3(0, 30, 0);
        float r = a.scale(), k = unit(t / SPEAR_CLOSES), after = t - SPEAR_CLOSES, f = 1 - smooth(SPEAR_SWEEPS, a.piece().ticks, t), open = easeOut(t / 22), ring = (float) SunbornGeometry.ring(r * 1.6, k);
        Vec3 at = ground(c, a.origin().add(aim.scale(SunbornUltimates.Sunspear.swept(t))).add(0, 3, 0)), lens = at.add(high);
        lens(c, lens, UP.scale(-1), 8.5F * open, f, 0, 0);
        Radiance.halo(c, lens, UP, 9.6F * open, 3.2F, SUN, .9F * f, 1, .5F, .2F);
        Radiance.corona(c, lens, UP, 8.4F * open, 19 * open, SUN, .8F * f, 1, open, .3F);
        for (int i = 0; i < 6; i++) { float ang = clock(c) * .01F + i * TWO_PI / 6; sunlet(c, flat(lens, 9.4F * open, ang, 0), .34F * open, f, 1, 0, i); }
        float cone = (.35F + .65F * k) * (1 - smooth(-1, 2, after)) * smooth(2, 12, t);
        Radiance.shaft(c, lens, at, 8.5F * open, ring, SUN, .8F * cone, 6, .02F, .2F + t * .0015F);
        Radiance.shaft(c, lens, at, 5.5F * open, ring * .5F, PALE, .8F * cone * k, 3, .02F, .7F - t * .0015F);
        focalRing(c, a.origin(), ring, k, 1 - smooth(0, 4, after));
        // The lane it will walk is lit before it walks it: light runs down it over the ground, end to end.
        if (after < 24) {
            float lane = smooth(6, 26, t) * (1 - smooth(4, 24, after));
            for (int i = 0; i < 6; i++) {
                float u = (i + .5F) / 6, pulse = .45F + .55F * unit(sin(t * .3F - i * .9F));
                Radiance.caustic(c, ground(c, a.origin().add(aim.scale(SPEAR_LENGTH * u)).add(0, 2, 0)), r * 1.25F, 2, .12F, SUN, 1.25F * lane * pulse, 0, 0);
            }
        }
        if (after < -1) return;
        column(c, at, r * .72F, 30, f, smooth(-1, 1.5F, after), false);
        burning(c, at.add(0, .1, 0), UP, r * 1.1F, f * smooth(0, 3, after));
        Radiance.lamp(c, at.add(0, 5, 0), 38, SUN, 3.4F * f * smooth(-1, 1, after), true, .2F, .1F);
        answer(c, a.origin().add(0, .1, 0), UP, after, 4.5F, 16);
        if (after > 0 && after < 26) Radiance.caustic(c, a.origin(), r * .8F + after * .8F, 3, .04F, SUN, 1.3F * (1 - after / 26), 1.7F, .3F);
        // Sunspots all down the way it went, going cold one after another.
        for (int i = 0; i < 9; i++) {
            float ago = 3 + i * 6;
            if (after - ago < 0) break;
            Vec3 was = ground(c, a.origin().add(aim.scale(SunbornUltimates.Sunspear.swept((float) (Math.floor(t / 6) * 6 - i * 6)))).add(0, 3, 0));
            Radiance.scar(c, was, r * 1.25F, Math.max(0, 1 - ago / 48), .8F, f * (1 - i / 9F), Math.floorMod((int) (t / 6) - i, 17) * .13F);
        }
    }

    /**
     * Aureole: the halo that stands round the sun in cold air, stood round the party instead: a dome of faint light, the
     * bright ring of it over their heads with its colours, and mock suns that ride it round.
     */
    private static void aureole(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float f = easeOut(t / 12) * out(a, t, 16), r = a.scale(), clock = clock(c);
        if (f <= .01F) return;
        Vec3 at = a.at(c), top = at.add(0, 4.6, 0);
        float rim = r * (.72F + .28F * (float) Math.sqrt(.4));
        // The veil that falls from it, all round: shafts of light, brightest at the ring.
        int n = minimal() ? 10 : 20;
        for (int i = 0; i < n; i++) {
            float ang = (i + .5F) / n * TWO_PI, ray = .4F + .6F * (.5F + .5F * sin(i * 1.7F + clock * .05F)) ;
            Vec3 hi = flat(top, rim, ang, 0), lo = flat(at, r, ang, .1);
            Vec3 along = new Vec3(-Math.sin(ang), 0, Math.cos(ang));
            Radiance.panel(c, hi, lo, along, rim * PI / n * 1.25F, r * PI / n * 1.25F, SUN, .62F * f * ray, 2.2F, .7F, i * .37F + clock * .0006F);
        }
        Radiance.halo(c, top, UP, rim, 1.9F, SUN, f, 1, .5F, clock * .0004F);
        Radiance.hoop(c, top, UP, rim, .2F, 0, TWO_PI, PALE, f, .5F, .9F, 0);
        Radiance.halo(c, at.add(0, .12, 0), UP, r, .8F, SUN, .8F * f, 1, .7F, .4F);
        Radiance.caustic(c, at, r / .9F, 2, 0, SUN, .6F * f, .4F, .2F);
        for (int i = 0; i < 4; i++) {
            Vec3 dog = flat(top, rim, clock * .02F + i * HALF_PI, 0);
            sunlet(c, dog, .3F, f, 1, 4, i);
            // A mock sun's tail points away from the true one, along the ring.
            Vec3[] tail = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) { tail[j] = flat(top, rim, clock * .02F + i * HALF_PI - j * .075F, 0); w[j] = .4F * (1 - j / 9F) + .05F; al[j] = f * (1 - j / 8F); }
            Radiance.column(c, tail, w, al, SUN, .7F, i);
        }
        Radiance.lamp(c, top.add(0, -.6, 0), r * 2.3F, SUN, 1.3F * f, true, .35F, .1F);
        // Shots drunk by it ring where they went in.
        for (Active hit : SetPieceClient.running(Piece.SUN_HIT)) {
            float age = hit.age(c.partial);
            if (age > 14 || hit.origin().distanceTo(at) > r + 2) continue;
            Vec3 out = hit.origin().subtract(at.add(0, 1.5, 0));
            for (int i = 0; i < 2; i++) Radiance.halo(c, hit.origin(), out, .25F + (.16F + .05F * i) * age, .35F, SUN, 1 - age / 14, 1, .3F, 0);
        }
    }

    /** Long Day: a second sun, straight overhead, boiling and streaming, and noon under it. */
    private static void day(Canvas c, Active a, float t) {
        if (!c.soft()) return;
        float f = smooth(0, 26, t) * out(a, t, 40), r = a.scale(), clock = clock(c), risen = easeOut(t / 40);
        if (f <= .01F) return;
        Vec3 at = a.origin(), sun = at.add(0, 34 - 14 * (1 - risen), 0);
        float size = 4.6F * (.15F + .85F * risen) * out(a, t, 30);
        Radiance.star(c, sun, size, Math.min(1, f * 2), .95F, .9F, .35F);
        Radiance.corona(c, sun, null, size * .97F, size * 4.2F, SUN, f, 1, risen, .55F);
        Radiance.glow(c, sun, size * 7, SUN, .55F * f, .04F, .3F, 0);
        loops(c, sun, size, 11, .8F, f, 90, 63);
        Radiance.halo(c, sun, null, size * 3.1F, size * .9F, SUN, .55F * f, 1, .5F, .1F);
        // Shafts lean down from it to the ground, wandering slowly as cloud light does.
        int n = minimal() ? 4 : 9;
        for (int i = 0; i < n; i++) {
            float ang = i / (float) n * TWO_PI + clock * .0016F;
            Radiance.shaft(c, sun.add(0, -size * .6, 0), flat(at, r * (.3 + .6 * hash(3, i)), ang, 0), size * .35F, 6.5F, SUN, .5F * f * (.45F + .55F * sin(clock * .02F + i * 1.9F)), 3, .45F, i * .31F + clock * .0004F);
        }
        Radiance.lamp(c, sun, 34 + r * .8F, SUN, 6.5F * f, true, 0, 0);
        Radiance.caustic(c, at, r, 9, .02F, SUN, .4F * f, .6F, .5F);
        if (t < 40) { float u = unit(t / 34); Radiance.caustic(c, at, r * easeOut(u) + 1, 9, .05F, SUN, 1.2F * (1 - u), 1.8F, 0); }
    }

    // =====================================================================================================
    // The awakening
    // =====================================================================================================

    /** Whether someone's awakening is playing where {@code a} is: then the plain flash of its release is not drawn as well. */
    private static boolean waking(Active a) {
        for (Active o : SetPieceClient.running(Piece.SUN_WAKE)) if (o.seed() >= 0 && o.origin().distanceToSqr(a.origin()) < 16) return true;
        return false;
    }

    /**
     * The first time: day goes out of the place and into them. A moon crosses the sun that has come up at their back until
     * only a thread and one bead of it are left; then the bead breaks, and the whole sun is theirs. It sinks into their chest.
     */
    private static void wake(Canvas c, Active a, float t) {
        if (!c.soft() || a.seed() < 0 || !(a.bound(c) instanceof LivingEntity body) || !body.isAlive()) return;
        for (Active o : SetPieceClient.running(Piece.SUN_WAKE)) if (o.seed() < 0 && o.entity() == a.entity() && o.start() >= a.start()) return;
        float total = com.jayptucker.heroesevolved.sunborn.SunbornMotion.AWAKENED + 1, after = t - total, k = unit(t / total);
        Vec3 feet = a.at(c), heart = feet.add(0, 1.2, 0), to = toCamera(c, heart), behind = heart.subtract(to.scale(1.2));
        Vec3 side = norm(to.cross(UP));
        float near = smooth(1.2F, 3, (float) heart.distanceTo(c.camera())), clock = clock(c), size = 1.25F;
        if (after < 3) {
            float gone = 1 - smooth(-1, 3, after), dark = smooth(0, 20, t) * gone, shut = easeOut(t / 24), met = smooth(16, 25, t);
            Radiance.glow(c, heart.subtract(to.scale(2.2)), 11 + 8 * k, DUSK, .8F * dark, 0, 0, 0);
            Radiance.drain(c, feet, 12, .5F + 1.1F * k, .9F * k, dark, SUN, .7F);
            streams(c, feet, heart, 12, dark * (1 - .5F * met), near);
            // The sun at their back, a pale one, and the moon that slides across it.
            float up = easeOut(t / 10);
            if (met < 1) { Radiance.star(c, behind, size * .97F * up, near * (1 - smooth(.9F, 1, met)), .8F, .6F, .5F); Radiance.corona(c, behind, null, size * .94F * up, 3.2F * up, SUN, .8F * near * gone, 1, up, .2F); }
            Vec3 moon = behind.add(to.scale(.12)).add(side.scale(2.75 * size * (1 - shut))).add(0, .5 * (1 - shut), 0);
            Radiance.eclipse(c, moon, null, size, near * gone * smooth(0, 5, t), .11F, 2.6F * met * (.6F + .4F * k), mix(DUSK, SUN, met), .3F);
            if (met > 0) Radiance.corona(c, behind, null, size * .98F, 5.4F, PALE, met * near * gone, 1, met, .6F + clock * .0003F);
            Radiance.lamp(c, behind.add(0, .5, 0), 12, SUN, (1.3F * (1 - met) + .35F) * gone, true, .2F, 0);
        }
        if (after < 0) return;
        // Third contact.
        float flash = Math.max(0, 1 - after / 7), open = easeOut(after / 6), sink = smooth(16, 44, after), f = 1 - smooth(34, 48, after);
        Vec3 bead = AuroraShapes.on(behind.add(to.scale(.2)), across(to), .11F * TWO_PI, size), sun = behind.lerp(heart, sink);
        float r = 1.5F * open * (1 - .93F * sink);
        Radiance.glow(c, bead, 6.5F, PALE, flash * near, 1, .5F, 0);
        Radiance.star(c, sun, r, near, 1, .5F, .5F);
        Radiance.corona(c, sun, null, r * .97F, (2 + 7.5F * open) * (1 - .75F * sink), SUN, near * f, 1, open, .2F);
        loops(c, sun, r, 10, .7F, near * f * (1 - sink), 26, 91);
        for (int i = 0; i < 3; i++) { float u = unit((after - i * 5) / 24); if (u > 0 && u < 1) Radiance.halo(c, sun, null, 2 + 7 * easeOut(u), 1.6F - .3F * i, SUN, (.9F - .2F * i) * (1 - u) * near, 1, .5F, i * .3F); }
        Radiance.lamp(c, sun.add(0, .8, 0), 26, SUN, 4.2F * (1 - unit(after / 40)) + .5F * f, true, .25F, .1F);
        for (int i = 0; i < 2; i++) { float u = unit((after - i * 6) / 26); if (u > 0) Radiance.caustic(c, feet, 1 + 12 * easeOut(u), 4, .25F * (1 - u), SUN, 1.6F * (1 - u), 1.5F, i * .4F); }
        column(c, feet, .7F, 46, near * (1 - smooth(10, 30, after)), easeOut(after / 7), true);
        // As it sinks in, the light it threw comes home with it.
        if (sink > 0) streams(c, feet, heart, 7, sin(PI * sink) * .9F, near);
    }
}
