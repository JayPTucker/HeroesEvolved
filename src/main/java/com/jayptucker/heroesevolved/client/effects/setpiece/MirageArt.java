package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Box;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Stand;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.*;
import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * Mirage's moves (docs/mirage.md) on {@link MirageShapes}: what comes true, what is seen through, what slides open and
 * shut, and what a body does that has lost its footing ({@link #sways}). The lies themselves, the Mirage's own slices
 * and the ground that goes on are {@link MirageBody}'s, since they last as long as the server says.
 */
public final class MirageArt {
    private MirageArt() {}

    static void draw(Canvas c, Active a, float t) {
        LivingEntity on = a.bound(c) instanceof LivingEntity body ? body : null;
        Vec3 at = a.origin(), to = a.target(), way = to.subtract(at);
        int seed = (int) (a.start() * 31 + a.entity() * 7L + (int) (at.x * 13)) & 0xFFFF;
        float clock = clock(c), s = a.scale();
        switch (a.piece()) {
            case MIR_SHAKEN -> { struck(c, at, way, t, SAND, 1.5F); struck(c, at.add(0, .3, 0), way, t - 2, DAWN, 1.1F); heat(c, at.subtract(0, .4, 0), .6, 1, .8F * (1 - t / 18), clock, SAND, 5); }
            case MIR_LANDS -> land(c, centre(c, on, at), way, t, s, seed);
            case MIR_CRIT -> { Vec3 m = centre(c, on, at); land(c, m, way, t, 1.3F, seed); struck(c, m, way.scale(-1), t - 1, WARM, 1.5F); }
            case MIR_STUMBLE, MIR_FLAT, MIR_DOWN, MIR_FALLING -> loses(c, a, on, t, clock, seed);
            case MIR_DOUBTS -> doubts(c, on == null ? at : on.getPosition(c.partial).add(0, on.getBbHeight() + .35, 0), t, Math.max(10, a.seed()), clock);
            case MIR_GIVES_UP -> { if (on != null) givesUp(c, on, t, Math.max(20, a.seed()), clock); }
            case MIR_BURST -> burst(c, at, s, t, seed);
            case MIR_STAMP -> stamp(c, a, t, seed);
            case MIR_CLAP -> clapped(c, on == null ? at : hand(c, on, true).lerp(hand(c, on, false), .5), way, t);
            case MIR_DARE -> { if (on != null) { Vec3 p = on.getPosition(c.partial); pool(c, p, 1.5 * easeOut(t / 10), 1.5 * easeOut(t / 10), .85F * (1 - smooth(12, 24, t)), clock, 1, 0); gather(c, p.add(0, on.getBbHeight() * .6, 0), 1.5, t, 16, ROSE, 8, seed); } }
            case MIR_THROUGH -> through(c, on, at, to, t, clock);
            case MIR_SHORT -> { Vec3 m = at.lerp(to, .5); slidOpen(c, at, to, .6, fade(t, 18, 5, 8), clock, .2F); struck(c, m.add(0, 1.2, 0), way.scale(-1), t - 2, SAND, 1.2F); }
            case MIR_BETWEEN -> between(c, at, to, t, 24, ROSE);
            case MIR_MENDS -> mends(c, centre(c, on, at), on == null ? 1.8 : on.getBbHeight(), t, 30, seed);
            case MIR_HAY -> hay(c, at, s, t, clock);
            case MIR_HEAT -> { Vec3 p = on == null ? at : on.getPosition(c.partial); pool(c, p, .8 + 3.4 * easeOut(t / 16), .8 + 3.4 * easeOut(t / 16), .9F * (1 - smooth(14, 34, t)), clock * 1.5F, .7F, 0); heat(c, p, 1.4, 3.2, 1.1F * fade(t, 34, 4, 16), clock * 2, DAWN, 9); flash(c, p.add(0, 1, 0), 1.6, ROSE, .6F * (1 - smooth(0, 9, t))); }
            case MIR_BREAKS -> breaks(c, on == null ? at : on.getPosition(c.partial), on == null ? 1.8 : on.getBbHeight(), t, seed);
            case MIR_NOSE -> { between(c, at, to, t, 22, DAWN); struck(c, to, way, t - 9, WARM, .8F); }
            case MIR_BACK -> { if (on != null) gather(c, on.getPosition(c.partial).add(0, on.getBbHeight() * .5, 0), 1.6, t, 20, SAND, 10, seed); flash(c, centre(c, on, at), 1, WARM, .5F * fade(t, 28, 16, 10)); }
            case MIR_THROWN -> thrown(c, a, t, seed, clock);
            case MIR_SEEN -> { Vec3 d = norm(way); for (int i = 0; i < 6; i++) { float u = i / 5F, k = fade(t - i, 20, 3, 10); slit(c, at.add(d.scale(.3 + 1.9 * u)), .14 + .3 * u, .06, ROSE, .8F * k); } flash(c, at.add(d.scale(.25)), .4, ROSE, .7F * (1 - smooth(0, 10, t))); }
            case MIR_ALONG -> { goes(c, at, 1.8, t, true); goes(c, to, 1.8, t, false); }
            case MIR_PICTURE -> frame(c, at, to, t, 40, SAND, false, clock);
            case MIR_VACANT -> frame(c, at, to, t, 50, a.seed() == 1 ? ROSE : DAWN, a.seed() != 1, clock);
            case MIR_PAINTED -> painted(c, a, on, t, clock);
            case MIR_DAWN -> dawn(c, at, t, clock);
            case MIR_FEINT -> feint(c, a, on, t, clock);
            case MIR_HAMMER -> hammer(c, a, on, t, clock, seed);
            case MIR_OPENS -> { slidOpen(c, at, to, .85, smooth(0, 4, t) * (1 - smooth(9, 20, t)), clock, 0); goes(c, at, 1.8, t, true); }
            case MIR_SHUTS -> { Vec3 q = at.lerp(to, .5 * smooth(0, 6, t)), r = to.lerp(at, .5 * smooth(0, 6, t)); slidOpen(c, q, r, .85, 1 - smooth(4, 8, t), clock, 1); land(c, at.lerp(to, .75).add(0, 1, 0), way, t - 5, .9F, seed); }
            case MIR_ULT_NOTHING -> nothing(c, a, t, clock);
            case MIR_KNOCK -> { struck(c, at, way.scale(-1), t, ROSE, 1.7F); flash(c, at, .7, WARM, .8F * Math.max(0, 1 - t / 7)); chips(c, at, norm(way), t, 7, .8F, seed); }
            case MIR_ULT_FINE -> fine(c, a, t, clock);
            case MIR_SLIDES -> slides(c, a, on, t, seed);
            case MIR_AWAKEN -> awaken(c, on, at, to, t, clock);
            case MIR_TOUCH -> touch(c, at, norm(way), t, clock);
            default -> { }
        }
    }

    private static Vec3 centre(Canvas c, LivingEntity on, Vec3 at) { return on == null ? at : on.getPosition(c.partial).add(0, on.getBbHeight() * .5, 0); }

    // =====================================================================================================
    // Losing their footing
    // =====================================================================================================

    /** What a body is doing: read by {@code mixin/MirageSwayMixin}, which turns the whole of it about its feet. */
    private record Loss(Piece how, float age, float lasts, Vec3 to, long seen) {}
    private static final Map<Integer, Loss> LOSSES = new HashMap<>();

    /** Turns a body that has been fooled: reeling, flat on its face, up to its chest in a pit, or falling through the sky. After its own rotations, feet at the origin. */
    public static void sways(LivingEntity body, PoseStack pose, float partial) {
        Loss l = LOSSES.isEmpty() ? null : LOSSES.get(body.getId());
        if (l == null) return;
        long now = body.level().getGameTime();
        if (now - l.seen > 2 || body.deathTime > 0) { LOSSES.remove(body.getId()); return; }
        float t = l.age + partial * .5F, in = smooth(0, 5, t), out = 1 - smooth(l.lasts - 8, l.lasts, t);
        double tall = body.getBbHeight();
        switch (l.how) {
            case MIR_STUMBLE -> {
                // Everything it put into that blow, and nothing there to stop it.
                float k = fade(t, l.lasts, 3, l.lasts * .6F);
                pose.mulPose(Axis.XP.rotation(-.55F * smooth(0, 3, t) * (1 - smooth(5, 13, t)) - .1F * k));
                pose.mulPose(Axis.ZP.rotation(.22F * k * Mth.sin(t * .55F)));
            }
            case MIR_FLAT -> { pose.translate(0, .12 * in * out, 0); pose.mulPose(Axis.XP.rotation(-1.47F * in * out)); }
            case MIR_DOWN -> { pose.translate(0, -tall * .56 * easeIn(unit(t / 6)) * out, 0); pose.mulPose(Axis.ZP.rotation(.1F * Mth.sin(t * .5F) * out)); pose.mulPose(Axis.XP.rotation(.14F * Mth.sin(t * .37F) * out)); }
            case MIR_FALLING -> {
                // Head over heels, and no nearer to anywhere: the sky goes by, and they don't.
                float turn = (float) (t * .105 + .4 * Math.sin(t * .05 + body.getId()));
                pose.translate(0, tall * .5 + (.35 + .3 * Math.sin(t * .09 + body.getId())) * in, 0);
                pose.mulPose(Axis.XP.rotation(-turn * in * out)); pose.mulPose(Axis.ZP.rotation(.35F * Mth.sin(t * .07F + body.getId()) * in * out));
                pose.translate(0, -tall * .5, 0);
            }
            default -> { }
        }
    }

    private static void loses(Canvas c, Active a, LivingEntity on, float t, float clock, int seed) {
        float lasts = Math.max(12, a.seed());
        if (on == null || !on.isAlive() || t > lasts) return;
        if (c.solid()) {
            Loss was = LOSSES.get(on.getId());
            // The deepest trouble it is in is the one it shows.
            if (was == null || was.how == a.piece() || was.how.ordinal() < a.piece().ordinal() || c.level.getGameTime() - was.seen > 1) LOSSES.put(on.getId(), new Loss(a.piece(), t, lasts, a.target(), c.level.getGameTime()));
            if (LOSSES.size() > 200) LOSSES.clear();
        }
        Vec3 at = on.getPosition(c.partial);
        double tall = on.getBbHeight(), wide = on.getBbWidth();
        switch (a.piece()) {
            case MIR_STUMBLE -> { float k = fade(t, lasts, 3, 10); for (int i = 0; i < 3; i++) { double q = clock * .19 + i * 2.1; slit(c, at.add(Math.cos(q) * (wide * .55 + .12), tall + .14 + .07 * Math.sin(clock * .3 + i), Math.sin(q) * (wide * .55 + .12)), .13, .05, i == 0 ? ROSE : SAND, .75F * k); } struck(c, at.add(0, tall * .6, 0), a.facing(), t, SAND, 1.1F); }
            case MIR_FLAT -> { puff(c, at.add(a.facing().scale(tall * .4)), .9 * Math.max(1, wide), t - 3, 9, seed); chips(c, at.add(a.facing().scale(tall * .5)).add(0, .1, 0), UP, t - 3, 6, .8F, seed); }
            case MIR_DOWN -> { chips(c, at.add(0, .1, 0), UP, t, 12, 1.1F, seed); puff(c, at, .8, t, 7, seed); if (t > 6 && t % 24 < 14) chips(c, at.add(0, .05, 0), UP, t % 24, 3, .7F, seed + (int) (t / 24)); }
            case MIR_FALLING -> {
                float k = fade(t, lasts, 8, 6);
                // Level slits going up past them: the only thing that says which way they're going.
                for (int i = 0; i < 9; i++) { float e = (clock * .11F + hash(seed, i)) % 1; double q = i * 2.4 + seed, r = wide * .7 + .5 * hash(seed + 1, i); slit(c, at.add(Math.cos(q) * r, -.3 + (tall + 1.6) * e, Math.sin(q) * r), .16 + .1 * hash(seed + 2, i), .05, i % 3 == 0 ? WHITE : DAWN, .7F * k * Mth.sin(Mth.PI * e)); }
            }
            default -> { }
        }
    }
    /** Dust thrown out level from under something. */
    private static void puff(Canvas c, Vec3 at, double r, float t, int n, int seed) {
        if (!c.soft() || t < 0 || t > 22) return;
        for (int i = 0; i < n; i++) { double q = i * 6.283 / n + hash(seed, i), out = r * (.35 + .9 * easeOut(t / 14)); c.glow(at.add(Math.cos(q) * out, .16 + .015 * t, Math.sin(q) * out), (float) (.34 + .03 * t) * (float) Math.sqrt(Math.max(1, r)), mix(DIRT, SAND, .5F), .42F * (1 - t / 22)); }
    }

    /** Something over the head of one who isn't sure any more. */
    private static void doubts(Canvas c, Vec3 at, float t, float lasts, float clock) {
        float k = fade(t, lasts, 5, 9);
        for (int i = 0; i < 4; i++) slit(c, at.add(side(c, at).scale(.12 * waver(i, clock * 1.6F))).add(0, .02 + .11 * i, 0), i == 0 ? .05 : .2 - .035 * Math.abs(i - 2.4), .055, i % 2 == 0 ? SAND : ROSE, .85F * k);
    }
    /** All the fight goes out of it, from the top down, and lies round its feet. */
    private static void givesUp(Canvas c, LivingEntity on, float t, float lasts, float clock) {
        Vec3 at = on.getPosition(c.partial);
        float k = fade(t, lasts, 4, 14);
        for (int i = 0; i < 7; i++) { float e = unit((t - i * 1.5F) / 16); if (e <= 0 || e >= 1) continue; slit(c, at.add(0, on.getBbHeight() * (1.05 - e) + .05, 0), on.getBbWidth() * (.6 + .5 * e), .09, mix(ROSE, DAWN, e), .8F * Mth.sin(Mth.PI * e)); }
        pool(c, at, .7 + on.getBbWidth() * .5, .7 + on.getBbWidth() * .5, .75F * k * smooth(8, 22, t), clock, 0, 0);
    }

    // =====================================================================================================
    // Come true
    // =====================================================================================================

    /** The hiss was one of those, after all. */
    private static void burst(Canvas c, Vec3 at, float r, float t, int seed) {
        if (c.glow()) { c.glow(at.add(0, .7, 0), r * .42F + .2F * t, WARM, Math.max(0, .85F - t / 8)); c.glow(at.add(0, .7, 0), .9F + .3F * t, ROSE, .6F * Math.max(0, 1 - t / 12)); }
        if (c.soft()) for (int i = 0; i < 13; i++) {
            double q = hash(seed, i) * 6.283, out = .5 + .13 * t * (.5 + hash(seed + 1, i));
            c.glow(at.add(Math.cos(q) * out, .5 + .07 * t * hash(seed + 2, i) + .4 * hash(seed + 3, i), Math.sin(q) * out), .8F + .06F * t, i % 3 == 0 ? new float[]{.6F, .58F, .57F} : new float[]{.86F, .84F, .82F}, .55F * Math.max(0, 1 - t / 24));
        }
        rise(c, at, r * .72, 1, t, seed);
        chips(c, at.add(0, .2, 0), UP, t, 16, 1.3F, seed);
    }

    /** A boot, or everything they were falling past, meeting the ground. */
    private static void stamp(Canvas c, Active a, float t, int seed) {
        Vec3 at = a.origin(), f = a.facing(), s = right(f);
        double r = a.scale();
        boolean ground = a.seed() == 1;
        // What a boot that size leaves: its sole, pressed in, for as long as anybody would look.
        if (!ground && c.soft() && t < 44) {
            float k = .62F * (1 - smooth(26, 44, t));
            for (int i = 0; i < 9; i++) { double u = i / 8.0 * 2 - 1, half = r * .42 * (u < -.55 ? .8 : 1) * Math.sqrt(Math.max(.05, 1 - Math.pow(Math.abs(u), 5))); if (i == 2) continue; Vec3 m = at.add(f.scale(u * r * .82)).add(0, .035, 0); c.ribbon(new Vec3[]{m.subtract(s.scale(half)), m, m.add(s.scale(half))}, (float) (r * .17), MirageShapes.DARK, k, k); }
        }
        // The ring that goes out from it, low and level, and is only dust.
        if (c.soft() && t < 24) for (int i = 0, n = steps(c, at, (int) Math.min(40, 16 + 3 * r)); i < n; i++) {
            double q = i * 6.283 / n + hash(seed, i) * .3, out = r * (.8 + 1.5 * easeOut(t / 18)) * (.9 + .2 * hash(seed + 1, i));
            c.glow(at.add(Math.cos(q) * out, .25 + .03 * t, Math.sin(q) * out), (float) (.3 * r * (.6 + .04 * t)), mix(DIRT, SAND, .55F), .4F * (1 - t / 24));
        }
        for (int i = 0; i < 3; i++) if (!c.solid()) c.ring(at.add(0, .05, 0), (float) (r * (.7 + (.7 + .5 * i) * easeOut((t - i * 2) / 14))), (float) (.09 * r * (1 - unit((t - i * 2) / 16))), c.soft() ? ROSE_D : ROSE, (c.soft() ? .6F : .55F) * (1 - unit((t - i * 2) / 16)));
        flash(c, at.add(0, .5, 0), r * .9, WARM, .8F * Math.max(0, 1 - t / 6));
        rise(c, at, r * (ground ? .9 : 1.05), ground ? 2.2 : 1.5, t, seed);
        chips(c, at.add(0, .2, 0), UP, t, ground ? 30 : 20, (float) Math.min(2.4, .7 + r * .22), seed);
        if (!ground) for (int i = 0; i < 10; i++) {
            // The ground itself, jumping.
            double q = i * .628 + hash(seed, i), out = r * (.95 + .5 * hash(seed + 5, i));
            Vec3 p = at.add(Math.cos(q) * out, 0, Math.sin(q) * out);
            BlockPos under = BlockPos.containing(p.x, p.y - .5, p.z);
            BlockState state = c.level.getBlockState(under);
            double up = .75 * Math.sin(Math.PI * unit((t - 1 - 2 * hash(seed + 6, i)) / 9)) * (.5 + .7 * hash(seed + 7, i));
            if (c.solid() && up > .02 && state.isSolidRender(c.level, under)) c.block(state, new Vec3(p.x, under.getY() + .52 + up, p.z), .26F, .26F, .26F, (float) q, (float) up * 1.4F, (float) up);
        }
    }

    // =====================================================================================================
    // Small tricks
    // =====================================================================================================

    /** Level slits coming in from all round to one place. */
    private static void gather(Canvas c, Vec3 at, double r, float t, float over, float[] col, int n, int seed) {
        for (int i = 0; i < n; i++) {
            float e = unit((t - 4 * hash(seed, i)) / (over - 4));
            if (e <= 0 || e >= 1) continue;
            double q = hash(seed + 1, i) * 6.283, out = r * (1 - easeIn(e));
            slit(c, at.add(Math.cos(q) * out, (hash(seed + 2, i) - .5) * 1.7 * (1 - .4 * e), Math.sin(q) * out), .3 * (1 - .5 * e), .08, mix(DAWN, col, e), .85F * Mth.sin(Mth.PI * e));
        }
    }
    /** A line of slits from one to another, over the heads between them. */
    private static void between(Canvas c, Vec3 a, Vec3 b, float t, float lasts, float[] col) {
        double far = a.distanceTo(b);
        int n = Math.clamp((int) (far * 1.6), 6, 22);
        for (int i = 0; i < n; i++) { float u = (i + .5F) / n, k = fade(t - u * lasts * .4F, lasts * .6F, 3, 8); if (k > 0) slit(c, a.lerp(b, u).add(0, .12 * far * Mth.sin(Mth.PI * u) * .6, 0), .2 + .1 * Mth.sin(Mth.PI * u), .06, mix(SAND, col, u), .85F * k); }
    }
    /** The blow goes in one side of them and out of the other, and they close up again behind it. */
    private static void through(Canvas c, LivingEntity on, Vec3 at, Vec3 by, float t, float clock) {
        Vec3 p = on == null ? at : on.getPosition(c.partial), way = p.subtract(by).multiply(1, 0, 1);
        double tall = on == null ? 1.8 : on.getBbHeight();
        for (int i = 0; i < 6; i++) { float k = fade(t - i * .4F, 20, 2, 12); double off = .5 * Math.sin(Math.PI * unit(t / 14)) * (i % 2 == 0 ? -1 : 1); slit(c, p.add(side(c, p).scale(off)).add(0, tall * (.2 + .13 * i), 0), .34, .1, i % 2 == 0 ? SAND : ROSE, .75F * k); }
        struck(c, p.add(0, tall * .62, 0).add(norm(way).scale(.5)), way, t - 2, ROSE, 1.3F);
    }
    private static void mends(Canvas c, Vec3 mid, double tall, float t, float lasts, int seed) {
        for (int i = 0; i < 7; i++) { float e = unit((t - i * 2) / (lasts - 14)); if (e <= 0 || e >= 1) continue; slit(c, mid.add((hash(seed, i) - .5) * .3, tall * (e - .5), (hash(seed + 1, i) - .5) * .3), .36, .08, mix(ROSE, DAWN, e), .7F * Mth.sin(Mth.PI * e)); }
        flash(c, mid, .9, ROSE, .35F * fade(t, lasts, 4, 14));
    }
    /** All of the heat coming off somebody at once. */
    private static void breaks(Canvas c, Vec3 at, double tall, float t, int seed) {
        if (!c.solid()) for (int i = 0; i < 11; i++) {
            float u = i / 10F, go = easeOut(t / 16) * (.8F + 1.4F * hash(seed, i));
            Vec3 s = side(c, at).scale((i % 2 == 0 ? -1 : 1) * go), p = at.add(s).add(0, tall * u * (1 - smooth(8, 34, t) * .85) + .05, 0);
            slit(c, p, .5 * (1 - .3 * go / 2.2), .15 * (1 - .4 * unit(t / 34)), i % 3 == 0 ? ROSE : DAWN, .85F * (1 - smooth(14, 40, t)));
        }
        flash(c, at.add(0, tall * .5, 0), 1.8, DAWN, .7F * (1 - smooth(0, 10, t)));
        heat(c, at, 1.2, tall * 1.5, .7F * (1 - smooth(4, 34, t)), t * 2, SAND, 6);
    }
    /** A body going, or coming: level slices of light the height of it, sliding off to both sides and thinning out. */
    private static void goes(Canvas c, Vec3 at, double tall, float t, boolean off) {
        if (c.solid() || t > 20) return;
        float e = easeOut(t / 13), k = off ? 1 - smooth(5, 16, t) : fade(t, 18, 5, 10);
        Vec3 side = side(c, at);
        for (int i = 0; i < 9; i++) { double d = (i % 2 == 0 ? -1 : 1) * (off ? e : 1 - e) * (.7 + .8 * hash(31, i)); slit(c, at.add(side.scale(d)).add(0, tall * (i + .5) / 9, 0), .34 - .1 * Math.abs(i / 8F - .55), .12, i % 3 == 1 ? ROSE : SAND, .75F * k); }
        pool(c, at.add(0, .02, 0), .8 * (.5 + .5 * k), .8 * (.5 + .5 * k), .8F * k, t, .2F, 0);
    }
    /** A box, drawn round by level lines that climb it, or that slide away as it goes. */
    private static void frame(Canvas c, Vec3 low, Vec3 high, float t, float lasts, float[] col, boolean leaves, float clock) {
        if (c.solid()) return;
        double tall = high.y - low.y;
        int n = Math.clamp((int) (tall / .6), 4, 14);
        for (int i = 0; i < n; i++) {
            float u = (i + .5F) / n, k = fade(t - u * lasts * .35F, lasts * .6F, 4, 14);
            if (k <= 0) continue;
            double y = low.y + tall * u, d = (leaves ? easeOut((t - u * lasts * .35F) / 22) * 1.6 : 0) * (i % 2 == 0 ? -1 : 1) + .06 * waver(i, clock);
            Vec3 p = new Vec3(low.x + d, y, low.z), q = new Vec3(high.x + d, y, low.z), r = new Vec3(high.x + d, y, high.z), s = new Vec3(low.x + d, y, high.z);
            float al = (c.soft() ? .75F : .5F) * k;
            c.line(p, q, .09F, col, al, al); c.line(q, r, .09F, col, al, al); c.line(r, s, .09F, col, al, al); c.line(s, p, .09F, col, al, al);
        }
        Vec3 m = new Vec3((low.x + high.x) * .5, low.y + .03, (low.z + high.z) * .5);
        pool(c, m, (high.z - low.z) * .56, (high.x - low.x) * .56, .55F * fade(t, lasts, 8, 16), clock, col == ROSE ? 1 : 0, -90);
    }

    /** Somebody was sure there would be hay: two layers of the game's own bales, cut in slices, that give as they are landed in. */
    private static void hay(Canvas c, Vec3 at, float s, float t, float clock) {
        if (t > 68) return;
        float[] straw = rgb(0xC9A23A), dark = rgb(0xA6812B);
        double give = 1 - .3 * Math.exp(-.12 * t) * Math.cos(t * .5);
        Stand o = new Stand();
        o.high = 1; o.slice = .1; o.side = side(c, at); o.belief = .8F; o.made = t < 10 ? t + 4 : -1; o.gone = t > 40 ? t - 40 : -1;
        MirageShapes.Cut[] cuts = stand(o, clock);
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box(at.x, at.y + .25 * give, at.z, s, .25 * give, s, null, straw));
        boxes.add(new Box(at.x, at.y + .7 * give, at.z, s * .66, .2 * give, s * .66, rotY(.6), dark));
        edges(c, boxes, at.y, o.slice, cuts, EntropyShapes.light(c, at.add(0, .6, 0)));
        pool(c, at, s * 1.15, s * 1.15, .85F * (1 - smooth(46, 66, t)), clock, .8F, 0);
        if (!c.solid()) return;
        if (t < 24) for (int i = 0; i < 16; i++) { double q = hash(77, i) * 6.283; EntropyShapes.falls(c, at.add(0, .5, 0), new Vec3(Math.cos(q) * .07, .1 + .07 * hash(78, i), Math.sin(q) * .07), t, .05, .01, at.y, i % 2 == 0 ? straw : dark, EntropyShapes.light(c, at.add(0, .6, 0)), i); }
        BlockPos mid = BlockPos.containing(at.x, at.y + .01, at.z);
        Map<BlockPos, BlockState> bales = new HashMap<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) bales.put(mid.offset(x, 0, z), net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HayBlock.AXIS, (x + z) % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
        LieSkin.Shown shown = new LieSkin.Shown(c.level, bales);
        BodyCopies.figure((pose, buffers) -> {
            for (int layer = 0; layer < 2; layer++) {
                float wide = s * (layer == 0 ? 1 : .66F) / 1.5F;
                pose.pushPose();
                pose.translate(at.x - c.cx, at.y - c.cy + layer * .5 * give, at.z - c.cz);
                if (layer == 1) pose.mulPose(Axis.YP.rotation(.6F));
                pose.scale(wide, (float) ((layer == 0 ? .5 : .4) * give), wide);
                pose.translate(c.cx - mid.getX() - .5, c.cy - mid.getY(), c.cz - mid.getZ() - .5);
                LieSkin.blocks(c, shown, cuts, o.slice, 0, null, pose, buffers);
                pose.popPose();
            }
        });
    }

    /** Two more of what was thrown, that never were: each a block of the ground, sliced, with a pool where it will come down. */
    private static void thrown(Canvas c, Active a, float t, int seed, float clock) {
        float ticks = Math.max(4, a.seed()), k = t / ticks;
        Vec3 from = a.origin(), to = a.target();
        double high = Math.max(1.2, from.distanceTo(to) * .22);
        BlockPos under = BlockPos.containing(to.x, to.y - .5, to.z);
        float[] col = rgb(com.jayptucker.heroesevolved.client.aged.AgedTiles.colour(c.level.getBlockState(under), under));
        Vec3 p = from.lerp(to, Math.min(1, k)).add(0, 4 * high * Math.min(1, k) * (1 - Math.min(1, k)) + .6, 0);
        double half = Math.clamp(a.scale() * .32, .35, 1.4);
        Stand o = new Stand();
        o.high = half * 2.6; o.slice = .2; o.side = side(c, p); o.belief = .4F; o.gone = k >= 1 ? t - ticks : -1; o.made = t < 10 ? t + 3 : -1; o.part = 1.4;
        if (o.gone < 20) cut(c, List.of(new Box(p.x, p.y, p.z, half, half, half, mm(rotY(t * .14), rotX(t * .2)), col)), p.y - half * 1.3, o.slice, stand(o, clock), EntropyShapes.light(c, p), false, null);
        pool(c, to.add(0, .02, 0), a.scale(), a.scale(), .8F * smooth(0, 6, t) * (1 - smooth(ticks, ticks + 14, t)), clock, .4F, 0);
    }

    /** They're in the picture: small, flat, and quite at home. */
    private static void painted(Canvas c, Active a, LivingEntity on, float t, float clock) {
        float k = smooth(4, 14, t) * (1 - smooth(228, 244, t));
        Vec3 out = a.facing(), across = right(out), at = a.origin().add(out.scale(.012)).subtract(0, .36, 0);
        if (t < 18) { for (int i = 0; i < 8; i++) { double d = (i % 2 == 0 ? -1 : 1) * (1 - easeOut(t / 12)); Vec3 m = at.add(out.scale(.02)).add(across.scale(d)).add(0, .05 + .09 * i, 0); if (!c.solid()) c.line(m.subtract(across.scale(.16)), m.add(across.scale(.16)), .05F, SAND, .8F * (1 - t / 18), .8F * (1 - t / 18)); } }
        if (!c.soft() || on == null || k <= .01F) return;
        // Dabs of their own colours, a little too large, as somebody would have painted them.
        float light = .35F + .65F * EntropyShapes.light(c, a.origin().add(out.scale(.3)));
        for (int i = 0; i < SkinColours.COUNT; i++) {
            Vec3 s = SkinColours.at(Vec3.ZERO, 0, on.getBbHeight(), i);
            if (s.z < 0) continue;
            float[] col = MirageThings.times(SkinColours.of(on, i), light);
            Vec3 m = at.add(across.scale(-s.x * .42)).add(0, s.y * .42 + .004 * Math.sin(clock * .05 + i), 0);
            double w = .034;
            Vec3 e = across.scale(w), u = UP.scale(w * 1.15);
            c.tri(m.subtract(e).subtract(u), m.add(e).subtract(u), m.add(e).add(u), col, k, k, k); c.tri(m.subtract(e).subtract(u), m.add(e).add(u), m.subtract(e).add(u), col, k, k, k);
        }
    }

    /** A false dawn: the sky pale in the east, and half of a sun in level slats, for ten seconds. */
    private static void dawn(Canvas c, Vec3 at, float t, float clock) {
        if (c.solid()) return;
        float k = smooth(0, 30, t) * (1 - smooth(176, 204, t));
        Vec3 eye = c.camera(), east = eye.add(150, 0, 0);
        double low = eye.y - 4, r = 21, up = -9 + 15 * easeOut(t / 120);
        if (c.glow()) { c.glow(east.add(0, up, 0), 95, SAND, .34F * k); c.glow(east.add(0, up, 0), 48, WARM, .4F * k); }
        for (int i = 0; i < 15; i++) {
            double y = up - r + 2 * r * (i + .5) / 15, half = Math.sqrt(Math.max(0, r * r - (y - up) * (y - up)));
            if (y < -5 || half < .5) continue;
            Vec3 m = new Vec3(east.x, low + 4 + y, east.z + 1.6 * waver(i, clock));
            c.ribbon(new Vec3[]{m.subtract(0, 0, half), m, m.add(0, 0, half)}, new float[]{1.7F, 2.15F, 1.7F}, c.soft() ? mix(WARM, SAND, i / 15F) : mix(ROSE, SAND, i / 15F), new float[]{.8F * k, (c.soft() ? .95F : .6F) * k, .8F * k});
        }
        for (int i = 0; i < 6; i++) { Vec3 m = new Vec3(east.x - 6, low - 1 + 5.5 * i, east.z); c.ribbon(new Vec3[]{m.add(0, 0, -120), m.add(0, 0, -50), m.add(0, 0, 50), m.add(0, 0, 120)}, new float[]{1, 7, 7, 1}, mix(ROSE, DAWN, i / 5F), new float[]{0, (c.soft() ? .26F : .2F) * k * (1 - i / 7F), (c.soft() ? .26F : .2F) * k * (1 - i / 7F), 0}); }
        // It lights the ground it is told on, from one side.
        pool(c, at.add(0, .03, 0), 6 * k + .01, 6 * k + .01, .35F * k, clock, .3F, 0);
    }

    // =====================================================================================================
    // Misdirection
    // =====================================================================================================

    /** What was never thrown: a forearm and a fist, sliced, that stops a hand's breadth short and slides apart. */
    private static void feint(Canvas c, Active a, LivingEntity on, float t, float clock) {
        Vec3 from = a.origin(), to = a.target(), d = norm(to.subtract(from));
        double far = Math.max(.6, from.distanceTo(to) - .45);
        float go = easeOut(t / 4.5F), gone = t > 5 ? t - 5 : -1;
        if (a.seed() == 3) {
            // Low: only a pool of sky where their feet are, and a foot coming out of it.
            Vec3 p = new Vec3(to.x, from.y, to.z);
            double floor = EntropyShapes.floor(c, p, 4);
            pool(c, new Vec3(p.x, floor, p.z), 1.5 * go, 1.5 * go, .85F * (1 - smooth(6, 12, t)), clock, .5F, 0);
            struck(c, new Vec3(p.x, floor + .25, p.z), d, t - 2, SAND, 1.6F);
            return;
        }
        if (a.seed() == 1) {
            // Look over there.
            Vec3 over = to.add(d.scale(1.2)).add(right(norm(new Vec3(d.x, 0, d.z))).scale(1.1)).add(0, .5, 0);
            for (int i = 0; i < 7; i++) { float u = i / 6F, k = fade(t - i * .5F, 9, 2, 5); slit(c, from.lerp(over, u), .1 + .14 * u, .055, mix(SAND, ROSE, u), .85F * k); }
            return;
        }
        Vec3 fist = from.add(d.scale(far * go));
        double[] m = along(d);
        float[] skin = on instanceof Player ? SkinColours.of(on, 46) : rgb(0xB98B6B);
        List<Box> boxes = new ArrayList<>();
        MirageThings.add(boxes, fist.subtract(d.scale(.34)), .3, .105, .105, m, MirageThings.times(skin, .92F)); MirageThings.add(boxes, fist, .12, .125, .125, m, skin);
        Stand o = new Stand();
        o.high = .6; o.slice = .055; o.side = side(c, fist); o.belief = .2F; o.amp = .05; o.gone = gone; o.part = .5; o.made = t < 5 ? t * 3 + 4 : -1; o.spread = .3;
        cut(c, boxes, fist.y - .3, o.slice, stand(o, clock), EntropyShapes.light(c, fist), false, null);
        struck(c, fist.add(d.scale(.2)), d, t - 4, SAND, .9F);
    }

    /** Their hands are empty. That is all that's wrong with it. */
    private static void hammer(Canvas c, Active a, LivingEntity on, float t, float clock, int seed) {
        Vec3 hands = on == null ? a.origin().subtract(0, .6, 0) : hand(c, on, true).lerp(hand(c, on, false), .5), to = a.target(), way = to.subtract(hands).multiply(1, 0, 1);
        Vec3 f = norm(way);
        float swing = easeIn(unit((t - 1) / 5)), turn = Mth.lerp(swing, 2.5F, -.25F);
        double reach = Math.clamp(way.length(), .9, 2.4);
        double[] face = MirageThings.turned(MirageShapes.yaw(f)), m = mm(face, rotZ(turn));
        Vec3 at = hands.add(mv(m, .55 * reach, 0, 0));
        if (t >= 6) at = new Vec3(at.x, Math.max(at.y, to.y + .35), at.z);
        Stand o = new Stand();
        o.high = 3; o.slice = .14; o.side = side(c, at); o.belief = .55F; o.gone = t > 9 ? t - 9 : -1; o.part = 1.2; o.made = t < 4 ? t * 4 + 3 : -1;
        cut(c, MirageThings.hammer(at, m, 1.15), Math.min(at.y - 1.5, to.y), o.slice, stand(o, clock), EntropyShapes.light(c, at.add(0, .5, 0)), false, null);
        rise(c, to, 1.5, .9, t - 6, seed); puff(c, to, 1, t - 6, 9, seed); chips(c, to.add(0, .1, 0), UP, t - 6, 10, 1, seed);
        flash(c, to.add(0, .3, 0), 1, WARM, t < 6 ? 0 : .7F * Math.max(0, 1 - (t - 6) / 6));
    }

    // =====================================================================================================
    // The three Supers
    // =====================================================================================================

    /** The ground there, a quarter of a block at a time: worked out once for each. */
    private record Land(long key, List<double[]> tops, Map<Long, Double> high) {}
    private static Land land;
    private static Land over(Canvas c, Active a) {
        long key = a.start() * 31 + a.entity();
        if (land != null && land.key == key) return land;
        List<double[]> tops = new ArrayList<>();
        Map<Long, Double> high = new HashMap<>();
        int far = (int) Math.ceil(a.scale()) + 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) for (int y = 4; y >= -6; y--) {
            p.set(Mth.floor(a.origin().x) + x, Mth.floor(a.origin().y) + y, Mth.floor(a.origin().z) + z);
            var shape = c.level.getBlockState(p).getCollisionShape(c.level, p);
            if (shape.isEmpty()) continue;
            double top = p.getY() + shape.max(Direction.Axis.Y);
            high.put(BlockPos.asLong(p.getX(), 0, p.getZ()), top);
            tops.add(new double[]{p.getX(), top, p.getZ()});
            break;
        }
        return land = new Land(key, tops, high);
    }

    private static final float[] DEEP = {.2F, .42F, .8F}, AIR = {.62F, .79F, .96F}, EDGE = {.93F, .93F, .95F};
    private static final float[] COL = new float[3];
    /** The sky that is under them, the way a look from the eye through {@code x, y, z} would see it, with cloud going up past. */
    private static float[] below(Canvas c, double x, double y, double z, float t) {
        double dx = x - c.cx, dy = y - c.cy, dz = z - c.cz, l = Math.sqrt(dx * dx + dy * dy + dz * dz), down = Math.max(.02, -dy / l);
        float k = (float) Math.pow(down, .7), day = .16F + .84F * unit((c.daylight - .2F) / .8F);
        double cloud = 0;
        for (int i = 0; i < 2; i++) {
            // Two sheets of it, coming up from far down, one after the other.
            double rise = ((t * .012 + i * .5) % 1), deep = 46 * (1 - rise) + 5, s = deep / Math.max(.12, down) / l;
            double u = (c.cx + dx * s) * .085 + i * 17, v = (c.cz + dz * s) * .085 + i * 5;
            double n = noise(u, v) * .65 + noise(u * 2.3 + 9, v * 2.3) * .35;
            cloud = Math.max(cloud, smooth(.5F, .74F, (float) n) * Math.sin(Math.PI * rise) * Math.min(1, down * 3));
        }
        for (int i = 0; i < 3; i++) { float sky = k < .5F ? Mth.lerp(k * 2, EDGE[i], AIR[i]) : Mth.lerp(k * 2 - 1, AIR[i], DEEP[i]); COL[i] = Mth.lerp((float) cloud * .92F, sky, 1) * day; }
        return COL;
    }
    private static double noise(double x, double y) {
        int i = Mth.floor(x), j = Mth.floor(y);
        double u = x - i, v = y - j;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return Mth.lerp(v, Mth.lerp(u, hash(i, j), hash(i + 1, j)), Mth.lerp(u, hash(i, j + 1), hash(i + 1, j + 1)));
    }

    /** Nothing Under Them: the ground opens on the sky, over whatever shape the ground is, and at the end it is ground. */
    private static void nothing(Canvas c, Active a, float t, float clock) {
        Vec3 mid = a.origin();
        double r = a.scale() * smooth(NOTHING_AT - 6, NOTHING_AT + 8, t) * (1 - smooth(NOTHING_ENDS - 5, NOTHING_ENDS, t));
        if (t < NOTHING_AT) {
            // First only a pool, where the look goes.
            float k = smooth(0, 10, t);
            pool(c, mid.add(0, .04, 0), 1 + 3 * k, 1 + 3 * k, .8F * k * (1 - smooth(NOTHING_AT - 4, NOTHING_AT, t)), clock, .2F, 0);
            if (!c.solid()) c.ring(mid.add(0, .06, 0), a.scale(), .2F, c.soft() ? SAND_D : SAND, (c.soft() ? .5F : .35F) * k);
        }
        if (r < .3) return;
        Land land = over(c, a);
        if (c.solid()) {
            for (double[] top : land.tops) {
                double d = Math.hypot(top[0] + .5 - mid.x, top[2] + .5 - mid.z);
                if (d > r + .8) continue;
                double y = top[1] + .02;
                boolean near = d * d < 1e9 && Math.hypot(top[0] - c.cx, top[2] - c.cz) < 22;
                int n = near ? 2 : 1;
                double q = 1.0 / n;
                for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                    double x = top[0] + i * q, z = top[2] + j * q, o = Math.hypot(x + q / 2 - mid.x, z + q / 2 - mid.z), edge = r + .16 * Math.sin(Math.atan2(z - mid.z, x - mid.x) * 7 + clock * .12);
                    if (o > edge) continue;
                    sky(c, x, y, z, clock); sky(c, x, y, z + q, clock); sky(c, x + q, y, z + q, clock); sky(c, x, y, z, clock); sky(c, x + q, y, z + q, clock); sky(c, x + q, y, z, clock);
                }
                // The side of a step is sky, too.
                if (d < r - .4) for (Direction side : Direction.Plane.HORIZONTAL) {
                    Double by = land.high.get(BlockPos.asLong((int) top[0] + side.getStepX(), 0, (int) top[2] + side.getStepZ()));
                    if (by == null || by > top[1] - .05) continue;
                    double x0 = top[0] + (side.getStepX() > 0 ? 1.01 : side.getStepX() < 0 ? -.01 : 0), z0 = top[2] + (side.getStepZ() > 0 ? 1.01 : side.getStepZ() < 0 ? -.01 : 0), x1 = side.getStepX() != 0 ? x0 : x0 + 1, z1 = side.getStepZ() != 0 ? z0 : z0 + 1;
                    sky(c, x0, by, z0, clock); sky(c, x0, y, z0, clock); sky(c, x1, y, z1, clock); sky(c, x0, by, z0, clock); sky(c, x1, y, z1, clock); sky(c, x1, by, z1, clock);
                }
            }
            return;
        }
        // Its edge: sand, and rose as the ground comes back.
        float b = smooth(NOTHING_AT, NOTHING_ENDS - 10, t);
        for (int i = 0; i < 60; i++) {
            Vec3 p = edge(land, mid, r, i, clock), q = edge(land, mid, r, i + 1, clock);
            if (Math.abs(p.y - q.y) < 1.3) c.line(p, q, .2F, c.soft() ? saidDark(b) : said(b), c.soft() ? .75F : .5F, c.soft() ? .75F : .5F);
        }
        for (int i = 0; i < 12; i++) { float e = (clock * .035F + hash(5, i)) % 1; double q = i * 2.4, o = r * Math.sqrt(hash(6, i)); slit(c, mid.add(Math.cos(q) * o, .3 + 4.5 * e, Math.sin(q) * o), .5, .07, DAWN, .5F * Mth.sin(Mth.PI * e)); }
        // Whoever isn't falling is standing on nothing at all, and has a small patch of it to themselves.
        for (Player p : c.level.players()) if (ours(p) && Math.hypot(p.getX() - mid.x, p.getZ() - mid.z) < r) pool(c, p.getPosition(c.partial).add(0, .05, 0), .8, .8, .85F, clock, 0, 0);
    }
    private static void sky(Canvas c, double x, double y, double z, float t) { c.v(x, y, z, below(c, x, y, z, t), 1); }
    private static Vec3 edge(Land land, Vec3 mid, double r, int i, float t) {
        double a = i / 60.0 * Math.PI * 2, o = r + .16 * Math.sin(a * 7 + t * .12), x = mid.x + Math.cos(a) * o, z = mid.z + Math.sin(a) * o;
        Double y = land.high.get(BlockPos.asLong(Mth.floor(x), 0, Mth.floor(z)));
        return new Vec3(x, (y == null ? mid.y : y) + .07, z);
    }
    /** Somebody this client knows to be on its own side. */
    private static boolean ours(Player p) { return p == net.minecraft.client.Minecraft.getInstance().player || ClientTeam.ally(p.getUUID()); }

    /** You're Fine: everybody near believes it, and there's a warmth on them for as long as they do. */
    private static void fine(Canvas c, Active a, float t, float clock) {
        LivingEntity me = a.bound(c) instanceof LivingEntity body ? body : null;
        Vec3 from = me == null ? a.origin().add(0, 1.2, 0) : hand(c, me, true);
        float k = smooth(6, 18, t) * (1 - smooth(FINE_ENDS - 6, FINE_ENDS + 4, t));
        if (!c.solid() && t < 34) c.ring(a.origin().add(0, .06, 0), (float) (FINE_WIDE * easeOut(t / 20)), .3F * (1 - t / 34), c.soft() ? ROSE_D : ROSE, (c.soft() ? .5F : .45F) * (1 - t / 34));
        for (Player p : c.level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isInvisible() || p != me && !(ours(p) && (me == null || !(me instanceof Player o) || ours(o))) || p.position().distanceTo(a.origin()) > FINE_WIDE + 14) continue;
            Vec3 at = p.getPosition(c.partial);
            if (p != me && t < 26) between(c, from, at.add(0, 1.1, 0), t - 4, 20, ROSE);
            if (ConjureArt.self(p)) continue;
            heat(c, at, .62, 2.2, .6F * k, clock + p.getId() * 9, mix(DAWN, ROSE, .45F), 6);
            for (int i = 0; i < 2; i++) { float e = (clock / 30 + i * .5F) % 1; slit(c, at.add(0, .1 + 1.9 * e, 0), .4, .1, ROSE, .42F * k * Mth.sin(Mth.PI * e)); }
        }
    }

    /** What should have hurt slides off them and hangs there, in level plates. When it is over, half of it comes back. */
    private static void slides(Canvas c, Active a, LivingEntity on, float t, int seed) {
        if (c.solid()) return;
        boolean back = a.seed() == 1;
        Vec3 mid = centre(c, on, a.origin()), away = norm(mid.subtract(a.target()).multiply(1, 0, 1).add(1e-4, 0, 0)), s = right(away);
        float out = back ? 1 - easeIn(unit(t / 9)) : easeOut(t / 12), k = back ? 1 - smooth(9, 14, t) : 1 - smooth(14, 26, t);
        for (int i = 0; i < 4; i++) {
            Vec3 m = mid.add(s.scale((.25 + .95 * out) * (.85 + .2 * hash(seed, i)))).add(away.scale(.25 * out)).add(0, .3 - .19 * i - (back ? 0 : .5 * smooth(14, 26, t)), 0);
            double w = .4 - .07 * Math.abs(i - 1.5);
            float al = (c.soft() ? .85F : .5F) * k;
            c.ribbon(new Vec3[]{m.subtract(away.scale(w)), m, m.add(away.scale(w))}, new float[]{.02F, .17F, .02F}, c.soft() ? mix(ROSE, ROSE_D, .3F) : mix(ROSE, SAND, back ? 0 : smooth(12, 24, t)), new float[]{.1F * al, al, .1F * al});
        }
        if (back) land(c, mid, away, t - 8, 1.1F, seed); else struck(c, mid.add(0, .2, 0), away, t, ROSE, 1.1F);
    }

    // =====================================================================================================
    // The first one
    // =====================================================================================================

    /** They weren't hit. The sky comes up round their feet, and their own edges stop agreeing with each other. */
    private static void awaken(Canvas c, LivingEntity on, Vec3 at, Vec3 wall, float t, float clock) {
        Vec3 p = on == null ? at : on.getPosition(c.partial);
        float k = smooth(0, 16, t) * (1 - smooth(40, 60, t));
        pool(c, p.add(0, .02, 0), .5 + 1.6 * easeOut(t / 30), .5 + 1.6 * easeOut(t / 30), k, clock, .3F * k, 0);
        heat(c, p, .8, 2.3, .9F * k, clock, DAWN, 7);
        gather(c, p.add(0, 1, 0), 2.4, t, 30, SAND, 12, 91);
        if (t > 8) between(c, p.add(0, 1.1, 0), wall.add(0, 1.3, 0), t - 8, 30, ROSE);
    }
    /** A hand goes straight through a wall: level rings of it part round the wrist and close up again. */
    private static void touch(Canvas c, Vec3 at, Vec3 out, float t, float clock) {
        if (c.solid()) return;
        Vec3 across = right(norm(new Vec3(out.x, 0, out.z)));
        for (int i = 0; i < 9; i++) {
            double y = (i - 4) * .15, open = .42 * Math.exp(-y * y * 5) * smooth(0, 5, t) * (1 - smooth(20, 38, t));
            float k = fade(t - Math.abs(i - 4) * 1.4F, 30, 4, 14);
            for (int s = -1; s <= 1; s += 2) { Vec3 m = at.add(0, y, 0).add(across.scale(s * (.08 + open + .34) + .04 * waver(i, clock))); c.line(m.subtract(across.scale(.34)), m.add(across.scale(.34)), .07F, s * (i % 2 * 2 - 1) > 0 ? ROSE : SAND, (c.soft() ? .8F : .55F) * k, (c.soft() ? .8F : .55F) * k); }
        }
        flash(c, at, .55, DAWN, .6F * (1 - smooth(0, 12, t)));
    }
}
