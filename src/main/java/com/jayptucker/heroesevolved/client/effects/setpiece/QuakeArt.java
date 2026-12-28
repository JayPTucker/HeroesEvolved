package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import com.jayptucker.heroesevolved.quake.QuakeGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Daisy Johnson's vibrations as set pieces, in the look her blasts already have ({@code QuakeEffects}): clear,
 * shimmering pressure rings, with the ground answering in dark cracks and grit. Three primitives draw every piece:
 * <ul>
 *   <li>{@link #pressure}: a ring of warped air whose edge wobbles;</li>
 *   <li>{@link #crack}: a dark jagged fracture, drawn with normal blending so black shows;</li>
 *   <li>{@link #grit}: flecks of dust and stone thrown out and falling.</li>
 * </ul>
 * Palette: {@code CFE6FF} wave, {@code FFFFFF} core, {@code 7FA8D8} deep, {@code A8946E} dust, {@code 2A2622} crack,
 * and {@code 5A4A36} mud for Liquefaction's slurry.
 */
final class QuakeArt {
    private static final float[] WAVE = rgb(0xCFE6FF), CORE = rgb(0xFFFFFF), DEEP = rgb(0x7FA8D8), DUST = rgb(0xA8946E),
            CRACK = rgb(0x2A2622), STONE = rgb(0x6E675E), MUD = rgb(0x5A4A36);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private QuakeArt() {}

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        float life = a.piece().ticks, size = a.scale();
        float clock = (c.tick() % 2400 + c.tickPartial());
        int seed = a.seed();
        switch (a.piece()) {
            case QUAKE_DUST -> dust(c, at, end.subtract(at), t, size, seed);
            case QUAKE_SHATTER -> shatter(c, at, size, t, seed);
            case QUAKE_LANCE -> lance(c, at, end, size >= 1.5F, t, seed);
            case QUAKE_SHELL -> {
                Vec3 o = bound == null ? at : bound.getPosition(c.partial);
                float alpha = fade(t, life, 2, 2);
                for (int i = 0; i < 6; i++) {
                    float lat = (i + 0.5F) / 6 * HALF_PI;
                    pressure(c, o.add(0, 0.05 + size * sin(lat) * 0.85F, 0), UP, size * cos(lat) + 0.05F, 0.035F,
                            alpha * (0.32F - i * 0.03F), 0.03F + 0.015F * sin(clock * 1.7F + i), clock * 0.9F + i);
                }
                if (c.soft()) c.disc(o.add(0, 0.04, 0), UP, size, DEEP, 0.1F * alpha, 0);
            }
            case QUAKE_BRACE -> {
                if (bound == null) return;
                Vec3 o = bound.getPosition(c.partial);
                float alpha = fade(t, life, 2, 2), stored = clamp(size, 0, 1);
                for (int i = 0; i < 3; i++) {
                    float k = frac(clock * 0.08F + i / 3F);
                    // Rings drawn in to the crossed forearms, closing faster the more is stored.
                    pressure(c, o.add(0, 1.1, 0), UP, 1.4F - k * 1.0F, 0.04F, alpha * k * (0.35F + 0.4F * stored), 0.06F, clock + i);
                }
                if (c.glow()) c.glow(o.add(0, 1.15, 0), 0.25F + 0.4F * stored, CORE, alpha * (0.15F + 0.45F * stored));
            }
            case QUAKE_DASH -> {
                Vec3 dir = end.subtract(at).normalize();
                float alpha = fade(t, life, 0.5F, 7);
                for (int i = 0; i < 5; i++) {
                    float d = i * 1.6F, show = clamp(t * 2.2F - i, 0, 1);
                    pressure(c, at.add(dir.scale(d)).add(0, 1, 0), dir, 0.5F + i * 0.06F, 0.05F, alpha * show * (1 - i * 0.12F), 0.05F, d);
                }
                float p = clamp(t / 9, 0, 1);
                pressure(c, at.add(0, 0.06, 0), UP, 0.5F + p * 2.5F, 0.08F, alpha * (1 - p), 0.05F, t);
            }
            case QUAKE_SEAM -> seam(c, at, end.subtract(at).normalize(), size, t, life, seed);
            case QUAKE_TRACE -> {
                // One step of a written fault: a hot seam in the ground that brightens until it answers.
                float fuse = Math.max(4, size);
                if (t > fuse) return;
                float warn = t / fuse, alpha = fade(t, fuse, 2, 1) * (0.45F + 0.55F * warn);
                Vec3 a0 = at.add(0, 0.05, 0), b0 = end.add(0, 0.05, 0);
                crack(c, a0, b0, seed, 0.14F, alpha);
                if (c.glow()) {
                    float pulse = 0.6F + 0.4F * sin(t * (0.6F + warn * 1.6F));
                    c.line(a0.add(0, 0.02, 0), b0.add(0, 0.02, 0), 0.2F, DEEP, alpha * pulse * 0.8F, alpha * pulse * 0.8F);
                    c.line(a0.add(0, 0.03, 0), b0.add(0, 0.03, 0), 0.06F, CORE, alpha * pulse, alpha * pulse);
                }
            }
            case QUAKE_LIQUEFY -> {
                if (!SetPieceClient.superseded(a, Piece.QUAKE_LIQUEFY_SET, c.tick())) liquefy(c, at, end, size, t, life, seed);
            }
            case QUAKE_LIQUEFY_SET -> liquefySet(c, at, size, t, life, seed);
            case QUAKE_MIRE -> {
                if (bound != null && !SetPieceClient.superseded(a, Piece.QUAKE_MIRE, c.tick())) mire(c, bound, size, t, life);
            }
            case QUAKE_LOOSE -> {
                if (!SetPieceClient.superseded(a, Piece.QUAKE_LOOSE_SNAP, c.tick())) loose(c, bound, at, end, t, life, seed);
            }
            case QUAKE_LOOSE_SNAP -> looseSnap(c, bound, at, end, t, life, seed);
            case QUAKE_SKIP -> skip(c, bound, at, end, size, t, life, seed);
            case QUAKE_SKIP_HIT -> skipHit(c, at, end, size, t, life, seed);
            default -> { }
        }
    }

    /** A bullet meets the wave: a quick ring of warped air where it was, and it drifts on as a puff of grit. */
    private static void dust(Canvas c, Vec3 at, Vec3 from, float t, float size, int seed) {
        Vec3 dir = from.lengthSqr() < 1.0E-6 ? UP : from.normalize();
        float p = clamp(t / 5, 0, 1), open = 1 - (1 - p) * (1 - p);
        pressure(c, at, dir, (0.15F + 1.1F * open) * size, 0.07F, (1 - p), 0.1F, t);
        pressure(c, at, UP, (0.1F + 0.8F * open) * size, 0.05F, (1 - p) * 0.7F, 0.1F, t + 2);
        if (c.glow() && t < 4) c.glow(at, 0.7F * size, CORE, 0.8F * (1 - t / 4));
        grit(c, at, dir.scale(0.8), minimal() ? 8 : 20, 0.8F * size, t, 14, seed);
    }

    /** A resonance collapsing: rings squeeze in on the body, then break outward with cracks and grit. */
    private static void shatter(Canvas c, Vec3 mid, float height, float t, int seed) {
        float h = Math.max(1, height);
        if (t < 4) {
            float k = t / 4;
            for (int i = 0; i < 4; i++)
                pressure(c, mid.add(0, (i - 1.5) * h * 0.25, 0), UP, (0.9F - 0.5F * k) * h * 0.5F, 0.05F, 0.4F + 0.5F * k, 0.12F, t * 4 + i);
            return;
        }
        float s = t - 4, p = clamp(s / 10, 0, 1), open = 1 - (1 - p) * (1 - p) * (1 - p);
        for (int i = 0; i < 3; i++)
            pressure(c, mid.add(0, (i - 1) * h * 0.3, 0), UP, (0.4F + 1.8F * open) * h * 0.5F, 0.07F, (1 - p) * 0.8F, 0.08F, s + i);
        if (c.soft()) for (int i = 0; i < (minimal() ? 3 : 6); i++) {
            float yaw = hash(seed, i) * TWO_PI, pitch = (hash(seed, i + 9) - 0.5F) * 2;
            Vec3 d = new Vec3(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch));
            crack(c, mid.add(d.scale(0.2)), mid.add(d.scale(0.2 + 0.7 * h * open)), seed + i, 0.05F, (1 - p) * 0.9F);
        }
        if (c.glow() && s < 3) c.glow(mid, 0.9F * h, CORE, 0.6F * (1 - s / 3));
        grit(c, mid, UP.scale(0.2), minimal() ? 6 : 16, 0.8F * h, s, 12, seed);
    }

    /** Seismic Lance: a column of earth bursting up under one enemy, or (smashing down) rings slamming onto the spot. */
    private static void lance(Canvas c, Vec3 base, Vec3 top, boolean down, float t, int seed) {
        float alpha = fade(t, 24, 0.5F, 10);
        Vec3 floor = base.add(0, 0.05, 0);
        if (down) {
            float drop = clamp(t / 3, 0, 1);
            for (int i = 0; i < 4; i++)
                pressure(c, base.add(0, 3.5 - drop * 3.5 + i * 0.6, 0), UP, 0.5F + i * 0.1F, 0.05F, alpha * (1 - drop * 0.5F), 0.06F, t + i);
        } else {
            float rise = 1 - (float) Math.pow(1 - clamp(t / 4, 0, 1), 3), height = (float) top.subtract(base).y * rise;
            for (int i = 0; i < 6; i++) {
                float k = (i + 0.5F) / 6;
                pressure(c, base.add(0, height * k, 0), UP, 0.65F - 0.25F * k, 0.06F, alpha * (1 - k * 0.5F), 0.1F, t * 2 + i);
            }
            if (c.solid()) for (int i = 0; i < (minimal() ? 3 : 7); i++) {
                // Slabs of rock thrown up the column and tumbling off it.
                float yaw = hash(seed, i) * TWO_PI, r = 0.3F + hash(seed, i + 5) * 0.5F, up = 1.5F + hash(seed, i + 11) * 2;
                float y = up * clamp(t / 6, 0, 1) - 0.05F * Math.max(0, t - 6) * Math.max(0, t - 6);
                if (y < -0.2F) continue;
                c.box(base.add(cos(yaw) * r * (1 + t * 0.05F), y + 0.2, sin(yaw) * r * (1 + t * 0.05F)), 0.16F, 0.12F, 0.14F,
                        yaw + t * 0.3F, t * 0.25F, i, STONE, 1);
            }
        }
        float p = clamp(t / 10, 0, 1);
        pressure(c, floor, UP, 0.6F + 2.2F * (1 - (1 - p) * (1 - p)), 0.09F, alpha * (1 - p), 0.05F, t);
        if (c.soft()) for (int i = 0; i < 5; i++) {
            float yaw = i * TWO_PI / 5 + hash(seed, i) * 0.6F;
            Vec3 d = new Vec3(cos(yaw), 0, sin(yaw));
            crack(c, floor.add(d.scale(0.3)), floor.add(d.scale(0.3 + 1.6 * clamp(t / 5, 0, 1))), seed + i, 0.06F, alpha * 0.9F);
        }
        grit(c, base.add(0, 0.2, 0), UP.scale(0.5), minimal() ? 6 : 14, 0.9F, t, 18, seed);
    }

    /** Surgical Fracture: a palm-print of warped air on the wall, and cracks running out across the face of it. */
    private static void seam(Canvas c, Vec3 at, Vec3 normal, float size, float t, float life, int seed) {
        float alpha = fade(t, life, 1, 12), grow = 1 - (float) Math.pow(1 - clamp(t / 10, 0, 1), 2);
        Vec3 face = at.add(normal.scale(0.03));
        float p = clamp(t / 6, 0, 1);
        pressure(c, face, normal, 0.2F + 0.9F * p * size, 0.05F, alpha * (1 - p), 0.1F, t);
        Vec3 u = Math.abs(normal.y) > 0.9 ? new Vec3(1, 0, 0) : normal.cross(UP).normalize(), v = u.cross(normal).normalize();
        if (c.soft()) for (int i = 0; i < (minimal() ? 4 : 8); i++) {
            float ang = i * TWO_PI / 8 + hash(seed, i) * 0.5F, reach = (0.6F + hash(seed, i + 30) * 0.9F) * size * grow;
            Vec3 d = u.scale(cos(ang)).add(v.scale(sin(ang)));
            Vec3 mid = face.add(d.scale(reach * 0.55));
            crack(c, face, mid, seed + i, 0.05F, alpha);
            Vec3 branch = d.add(u.scale(-sin(ang) * 0.5)).add(v.scale(cos(ang) * 0.5)).normalize();
            crack(c, mid, mid.add(branch.scale(reach * 0.45)), seed + i + 50, 0.035F, alpha * 0.8F);
        }
        grit(c, face, normal.scale(0.4), minimal() ? 4 : 10, 0.4F * size, t, 16, seed);
    }

    // ------------------------------------------------------------------
    // The actives of December 2026 (quake/Liquefaction, ShakeLoose, SkippingStone)
    // ------------------------------------------------------------------

    /** Her palm as the viewer sees it: the visible hand in her own first-person view, the model's otherwise. */
    private static Vec3 palm(Canvas c, Entity who, Vec3 fallback) {
        if (!(who instanceof Player p)) return fallback;
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = p.getViewVector(c.partial), right = Vec3.directionFromRotation(0, p.getViewYRot(c.partial) + 90);
            Vec3 up = right.cross(look).normalize();
            return OwnHand.at(c, p, true, c.camera().add(look.scale(.73)).add(right.scale(p.getMainArm() == HumanoidArm.RIGHT ? .39 : -.39)).subtract(up.scale(.43)));
        }
        return QuakeGeometry.palm(p, c.partial, false, .6);
    }

    /**
     * Liquefaction's zone (origin its centre on the ground, target her feet, scale its radius). The stamp rings out at her
     * foot and a pulse runs through the ground to the spot; the plan of the ring is drawn there at once, in dashes that
     * close up and brighten until the ground turns. Then a pool of slurry: slow muddy waves, the vibration shimmering
     * over them, bubbles, and stones sinking.
     */
    private static void liquefy(Canvas c, Vec3 centre, Vec3 feet, float r, float t, float life, int seed) {
        int delay = QuakeGeometry.LIQUEFY_DELAY, stamp = QuakeGeometry.LIQUEFY_STAMP;
        Vec3 floor = centre.add(0, .04, 0), foot = feet.add(0, .06, 0);
        float out = clamp((life - t) / 8, 0, 1);
        // The stamp at her foot, and the pulse running out along the ground to the spot.
        float s = t - stamp, run = delay - stamp;
        if (s >= 0 && s < 12) pressure(c, foot, UP, .4F + 1.6F * s / 12, .07F, (1 - s / 12) * .8F, .08F, t);
        if (s >= 0 && s <= run) {
            float k = s / run;
            Vec3 head = foot.lerp(floor, k);
            pressure(c, head.add(0, .04, 0), UP, .45F, .06F, .9F, .15F, t * 2);
            crack(c, foot.lerp(floor, Math.max(0, k - .4F)), head, seed + (int) s, .05F, .6F);
        }
        if (t < delay) {
            // The plan: twelve dashes round the rim, drawn in one by one, closing up and brightening to the turn.
            float warn = t / delay, alpha = .35F + .55F * warn;
            if (c.glow()) for (int i = 0; i < 12; i++) {
                float show = clamp(t * 2.4F - i * .5F, 0, 1), a0 = i * TWO_PI / 12, span = TWO_PI / 12 * (.45F + .5F * warn);
                c.ring(floor, UP, r, .035F, a0, a0 + span * show, WAVE, alpha);
                c.ring(floor, UP, r, .012F, a0, a0 + span * show, CORE, alpha);
            }
            pressure(c, floor.add(0, .03, 0), UP, r + 1.2F * (1 - warn), .05F, warn * .7F, .06F, t);
            if (c.soft()) c.disc(floor, UP, r, DEEP, .06F + .1F * warn, .02F);
            return;
        }
        float age = t - delay, f = smooth(0, 4, age) * out;
        if (c.soft()) {
            c.disc(floor, UP, r, MUD, .6F * f, .4F * f);
            c.ring(floor.add(0, .01, 0), UP, r, .08F, 0, TWO_PI, CRACK, .75F * f);
            // Slow waves rolling out across the slurry, and bubbles rising and popping in it.
            for (int i = 0; i < 3; i++) {
                float q = frac(age / 24F + i / 3F);
                c.ring(floor.add(0, .015, 0), UP, .3F + (r - .4F) * q, .07F, 0, TWO_PI, DUST, .45F * f * sin(q * PI));
            }
            for (int i = 0; i < (minimal() ? 3 : 7); i++) {
                float q = frac(age / 14F + hash(seed, i + 40)), ang = hash(seed, i) * TWO_PI, d = sqrt(hash(seed, i + 20)) * r * .85F;
                Vec3 at = floor.add(cos(ang) * d, .02, sin(ang) * d);
                c.ring(at, UP, .05F + .18F * q, .025F, 0, TWO_PI, q > .8F ? DUST : STONE, .7F * f * (1 - q));
            }
        }
        // The vibration that keeps it liquid, shimmering over it.
        for (int i = 0; i < 2; i++)
            pressure(c, floor.add(0, .05, 0), UP, r * (.55F + .4F * i) + .08F * sin(age * .9F + i), .04F, .3F * f, .05F, age * 1.3F + i * 3);
        if (c.solid()) for (int i = 0; i < (minimal() ? 3 : 6); i++) {
            // Stones caught in it, bobbing as they sink.
            float ang = hash(seed, i + 60) * TWO_PI, d = sqrt(hash(seed, i + 70)) * r * .8F;
            float sink = clamp(age / QuakeGeometry.LIQUEFY_TICKS, 0, 1);
            float y = .06F - .28F * sink + .03F * sin(age * .5F + i);
            c.box(floor.add(cos(ang) * d, y, sin(ang) * d), .1F + .06F * hash(seed, i + 80), .07F, .09F,
                    ang + age * .02F, .2F * sin(age * .3F + i), .15F * i, STONE, 1);
        }
    }

    /**
     * Liquefaction setting (origin its centre, scale its radius; under 1 when it only firms up without a blow). The
     * slurry darkens to a crust; on a real set, rings fall in on the rim, a flash, a ring out and cracks across the crust.
     */
    private static void liquefySet(Canvas c, Vec3 centre, float size, float t, float life, int seed) {
        Vec3 floor = centre.add(0, .04, 0);
        boolean blow = size >= 1;
        float r = blow ? size : (float) QuakeGeometry.LIQUEFY_RADIUS, f = fade(t, life, .5F, 12), wet = 1 - smooth(0, 6, t);
        if (c.soft()) {
            c.disc(floor, UP, r, MUD, .6F * wet * f, .4F * wet * f);
            c.disc(floor.add(0, .005, 0), UP, r, STONE, .5F * (1 - wet) * f, .3F * (1 - wet) * f);
            c.ring(floor.add(0, .01, 0), UP, r, .08F, 0, TWO_PI, CRACK, .75F * f);
        }
        if (!blow) return;
        if (t < 3) {
            for (int i = 0; i < 3; i++)
                pressure(c, floor.add(0, .1 + i * .3 * (1 - t / 3), 0), UP, r + 1.4F * (1 - t / 3) + i * .2F, .08F, .9F, .06F, t + i);
            return;
        }
        float s = t - 3, p = clamp(s / 10, 0, 1), g = clamp(s / 4, 0, 1), grow = 1 - (1 - g) * (1 - g);
        if (c.glow() && s < 4) c.glow(floor.add(0, .3, 0), r * .9F, CORE, .7F * (1 - s / 4));
        pressure(c, floor.add(0, .08, 0), UP, r + 2.5F * (1 - (1 - p) * (1 - p)), .1F, (1 - p) * .9F, .05F, t);
        int spokes = minimal() ? 5 : 9;
        for (int i = 0; i < spokes; i++) {
            float yaw = i * TWO_PI / spokes + hash(seed, i) * .5F;
            Vec3 d = new Vec3(cos(yaw), 0, sin(yaw));
            crack(c, floor.add(d.scale(.2)), floor.add(d.scale(r * (.6F + .4F * hash(seed, i + 9)) * grow)), seed + i, .06F, f);
        }
        int slabs = minimal() ? 4 : 8;
        if (c.solid()) for (int i = 0; i < slabs; i++) {
            // Slabs of the crust heaved up round the rim as it locks, settling back.
            float yaw = (i + hash(seed, i + 30)) * TWO_PI / slabs, lift = sin(clamp(s / 14, 0, 1) * PI) * .35F;
            if (lift <= .01F) continue;
            c.box(floor.add(cos(yaw) * r * .92, lift * .5 - .05, sin(yaw) * r * .92), .28F, .07F, .2F, -yaw, lift * .9F, 0, STONE, 1);
        }
        grit(c, floor, UP.scale(.9), minimal() ? 8 : 22, r * .6F, s, 16, seed);
    }

    /** Slurry round one caught body's legs (bound, scale its width): a muddy collar lapping up its shins as it sinks. */
    private static void mire(Canvas c, Entity body, float width, float t, float life) {
        Vec3 feet = body.getPosition(c.partial).add(0, .05, 0);
        float f = fade(t, life, 2, 2), w = Math.max(.35F, width * .75F);
        if (c.soft()) {
            c.disc(feet, UP, w + .3F, MUD, .6F * f, .2F * f);
            for (int i = 0; i < 3; i++)
                c.ring(feet.add(0, .08 + i * .14 + .03 * sin(t * .8F + i), 0), UP, w * (1 - .12F * i) + .03F * sin(t + i * 2),
                        .05F, 0, TWO_PI, i == 0 ? MUD : DUST, .55F * f * (1 - i * .25F));
        }
        pressure(c, feet, UP, w + .35F + .08F * sin(t * 1.3F), .035F, .3F * f, .1F, t * 1.5F);
    }

    /**
     * Shake Loose, the plan (bound to the foe, origin her palm, seed her entity id): a trembling line of pressure from her
     * palm into the hand that holds the weapon, pulses running down it, and rings tightening on that hand until it tears.
     */
    private static void loose(Canvas c, Entity bound, Vec3 origin, Vec3 target, float t, float life, int seed) {
        Vec3 hand = bound instanceof LivingEntity body ? QuakeGeometry.weaponHand(body, c.partial) : target;
        Vec3 from = palm(c, c.level.getEntity(seed), origin);
        float k = clamp(t / QuakeGeometry.LOOSE_TUNE, 0, 1), f = fade(t, life, 1.5F, 2);
        Vec3 dir = hand.subtract(from);
        dir = dir.lengthSqr() < 1.0E-4 ? UP : dir.normalize();
        if (c.glow()) {
            c.bolt(from, hand, seed + (int) (t * 3), .05F + .06F * k, .03F, WAVE, f * (.35F + .45F * k));
            c.line(from, hand, .012F, CORE, f * .4F * k, f * .6F * k);
            for (int i = 0; i < 3; i++) {
                float q = frac(t * .22F + i / 3F);
                c.glow(from.lerp(hand, q), .12F + .08F * k, WAVE, f * .7F * sin(q * PI));
            }
            c.glow(hand, .2F + .25F * k, CORE, f * (.25F + .5F * k));
        }
        for (int i = 0; i < 3; i++) {
            float q = frac(t * .18F + i / 3F);
            pressure(c, hand, dir, .7F - .55F * q, .035F, f * q * (.4F + .5F * k), .1F + .1F * k, t * 3 + i);
        }
        pressure(c, from, dir, .14F + .03F * sin(t * 2.5F), .025F, f * .6F, .1F, t * 2);
    }

    /**
     * Shake Loose, the tear (bound to the foe, origin the hand, target along the throw): a flash in the hand, a ring on the
     * plane it was thrown across, chips flung after the weapon, then the empty hand left shaking.
     */
    private static void looseSnap(Canvas c, Entity bound, Vec3 hand, Vec3 target, float t, float life, int seed) {
        Vec3 away = target.subtract(hand);
        away = away.lengthSqr() < 1.0E-4 ? UP : away.normalize();
        if (c.glow() && t < 4) c.glow(hand, .6F, CORE, .9F * (1 - t / 4));
        float p = clamp(t / 7, 0, 1);
        pressure(c, hand, away, .15F + 1.1F * (1 - (1 - p) * (1 - p)), .05F, (1 - p) * .9F, .12F, t);
        pressure(c, hand, UP, .1F + .7F * p, .04F, (1 - p) * .6F, .12F, t + 3);
        if (c.solid() && t < 14) for (int i = 0; i < (minimal() ? 3 : 6); i++) {
            Vec3 d = away.scale(.6 + hash(seed, i) * .6).add((hash(seed, i + 7) - .5) * .8, .3 + hash(seed, i + 13) * .5, (hash(seed, i + 19) - .5) * .8);
            c.box(hand.add(d.scale(t * .18)).add(0, -.012 * t * t, 0), .04F, .03F, .035F, i + t * .5F, t * .4F, i, i % 2 == 0 ? STONE : DUST, 1);
        }
        grit(c, hand, away.scale(.6), minimal() ? 5 : 12, .35F, t, 12, seed);
        if (bound instanceof LivingEntity body && body.isAlive()) {
            // The numb arm: small rings jittering round the empty hand.
            Vec3 now = QuakeGeometry.weaponHand(body, c.partial);
            float f = fade(t, life, 3, 10);
            for (int i = 0; i < 2; i++) {
                Vec3 shake = new Vec3(sin(t * 5.3F + i) * .04, cos(t * 4.1F + i * 2) * .04, sin(t * 6.1F + i * 3) * .04);
                pressure(c, now.add(shake).add(0, (i - .5) * .15, 0), UP, .18F + .05F * i, .025F, f * .5F, .2F, t * 4 + i);
            }
        }
    }

    /**
     * Skipping Stone, one tick of flight (origin to target; scale 1 + its skips; seed the step; bound to her on the first
     * step, which leaves her visible palm with a release ring): the bright head crosses the step in its tick, and a tail
     * is left fading behind it, so the steps join into one streak that bends where it skipped.
     */
    private static void skip(Canvas c, Entity bound, Vec3 from, Vec3 to, float size, float t, float life, int step) {
        if (bound != null) from = palm(c, bound, from);
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0E-6) return;
        dir = dir.normalize();
        float k = clamp(t, 0, 1), heat = Math.min(1.4F, .6F + .2F * size), tail = 1 - clamp((t - 1) / (life - 1), 0, 1);
        Vec3 head = from.lerp(to, k);
        if (c.glow()) {
            c.line(from, head, .09F * heat, DEEP, .15F * tail, .5F * tail);
            c.line(from, head, .035F, CORE, .2F * tail, .8F * tail);
        }
        if (t <= 1.05F) {
            if (c.glow()) c.glow(head, .2F + .06F * size, CORE, .9F);
            pressure(c, head, dir, .14F + .03F * size, .03F, .9F, .1F, t * 4 + step);
        }
        if (bound != null && t < 5) pressure(c, from, dir, .12F + .4F * t / 5, .04F, 1 - t / 5, .1F, t);
    }

    /**
     * Skipping Stone striking (origin the point, target along the face's normal). Off a wall (scale 1 + skips): a flash on
     * the face, a ring on its plane, chips and a short star of cracks. On a body (scale 10 + skips): a bigger flash and a
     * ring more for every skip it took. Spent (scale under 1): a last puff.
     */
    private static void skipHit(Canvas c, Vec3 at, Vec3 toward, float size, float t, float life, int seed) {
        Vec3 n = toward.subtract(at);
        n = n.lengthSqr() < 1.0E-6 ? UP : n.normalize();
        if (size < 1) {
            float p = clamp(t / 6, 0, 1);
            pressure(c, at, n, .1F + .5F * p, .03F, (1 - p) * .6F, .1F, t);
            grit(c, at, n.scale(.3), minimal() ? 3 : 6, .2F, t, 10, seed);
            return;
        }
        boolean body = size >= 10;
        int skips = (int) (body ? size - 10 : size - 1);
        float big = body ? 1.3F + .25F * skips : .8F + .2F * skips;
        Vec3 face = at.add(n.scale(.03));
        if (c.glow() && t < 4) c.glow(face, .5F * big, CORE, .9F * (1 - t / 4));
        float p = clamp(t / 8, 0, 1);
        pressure(c, face, n, (.15F + .9F * (1 - (1 - p) * (1 - p))) * big, .05F, (1 - p) * .9F, .1F, t);
        if (body) {
            for (int i = 0; i < skips; i++) {
                float q = clamp((t - 1 - i * 1.5F) / 8, 0, 1);
                if (q > 0) pressure(c, face, n, (.2F + 1.3F * q) * big, .04F, (1 - q) * .7F, .1F, t + i);
            }
        } else if (c.soft()) {
            Vec3 u = Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : n.cross(UP).normalize(), v = u.cross(n).normalize();
            float alpha = fade(t, life, .5F, 8), grow = clamp(t / 3, 0, 1);
            for (int i = 0; i < (minimal() ? 3 : 5); i++) {
                float ang = i * TWO_PI / 5 + hash(seed, i) * .7F, reach = (.25F + hash(seed, i + 30) * .35F) * big * grow;
                crack(c, face, face.add(u.scale(cos(ang) * reach)).add(v.scale(sin(ang) * reach)), seed + i, .035F, alpha);
            }
        }
        grit(c, face, n.scale(body ? .5 : .6), minimal() ? 5 : 12, .3F * big, t, 14, seed);
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** A ring of warped air across {@code axis}: a wobbling bright edge, a white core, a soft blue halo. */
    static void pressure(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float alpha, float wobble, float phase) {
        if (alpha < 0.01F || radius < 0.03F) return;
        Vec3 n = axis.lengthSqr() < 1.0E-6 ? UP : axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n).normalize() : UP.cross(n).normalize(), v = n.cross(u).normalize();
        int points = Math.max(24, Math.min(80, (int) (radius * 20)));
        Vec3[] ring = new Vec3[points + 1];
        for (int i = 0; i <= points; i++) {
            float ang = i * TWO_PI / points, r = radius * (1 + wobble * sin(ang * 6 + phase));
            ring[i] = at.add(u.scale(cos(ang) * r)).add(v.scale(sin(ang) * r));
        }
        if (c.soft()) c.ribbon(ring, width * 3, DEEP, alpha * 0.18F, alpha * 0.18F);
        if (c.glow()) {
            c.ribbon(ring, width, WAVE, alpha * 0.75F, alpha * 0.75F);
            c.ribbon(ring, width * 0.35F, CORE, alpha * 0.6F, alpha * 0.6F);
        }
    }

    /** A dark jagged fracture from one point to another (normal blending, so it shows dark). */
    static void crack(Canvas c, Vec3 from, Vec3 to, int seed, float width, float alpha) {
        if (!c.soft() || alpha < 0.01F) return;
        c.bolt(from, to, seed, 0.12F, width, CRACK, alpha);
    }

    /** Flecks of dust and stone thrown along {@code push} with some spread, slowing and falling over {@code life} ticks. */
    static void grit(Canvas c, Vec3 at, Vec3 push, int count, float spread, float t, float life, int seed) {
        if (!c.soft() || t > life) return;
        float k = t / life, alpha = (1 - k) * 0.85F;
        for (int i = 0; i < count; i++) {
            Vec3 d = new Vec3(hash(seed, i) - 0.5, hash(seed, i + 100) - 0.3, hash(seed, i + 200) - 0.5).scale(spread * 2).add(push);
            Vec3 p = at.add(d.scale(1 - (1 - k) * (1 - k))).add(0, -0.4 * k * k, 0);
            Vec3 tail = p.subtract(d.normalize().scale(0.08));
            c.line(tail, p, 0.035F, i % 3 == 0 ? STONE : DUST, alpha, alpha * 0.6F);
        }
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /**
     * Epicenter ({@code quake/Epicenter}): the double-fisted strike flashes; eight faults race out to a jagged ring and
     * glow brighter as the plates load (the warning); at {@code HEAVE} every wedge of ground tips up and out in slabs while
     * a pressure ring rips outward; at {@code DROP} the slabs slam back and a dust ring rolls in to the centre. Origin the
     * centre on the ground, scale the radius; the timings are {@code Epicenter}'s.
     */
    static void epicenter(Canvas c, Active a, float t) {
        int heave = com.jayptucker.heroesevolved.quake.Epicenter.HEAVE, drop = com.jayptucker.heroesevolved.quake.Epicenter.DROP;
        int seams = com.jayptucker.heroesevolved.quake.Epicenter.SEAMS;
        float life = a.piece().ticks, r = Math.max(2, a.scale()), alpha = fade(t, life, .5F, 10);
        int seed = a.seed();
        Vec3 centre = a.origin(), floor = centre.add(0, .04, 0);
        // The strike itself.
        if (t < 8) {
            float p = t / 8;
            pressure(c, floor.add(0, .02, 0), UP, .3F + 2.4F * p, .1F, 1 - p, .1F, t);
            if (c.glow() && t < 3) c.glow(centre.add(0, .6, 0), 1.6F, CORE, .7F * (1 - t / 3));
            grit(c, centre.add(0, .2, 0), UP.scale(.5), minimal() ? 6 : 14, .8F, t, 10, seed);
        }
        // The faults: jagged seams racing out, then a ring joining their ends.
        float run = smooth(0, 10, t), warn = smooth(4, heave, t), settle = smooth(drop + 4, life, t);
        Vec3[] ends = new Vec3[seams];
        for (int i = 0; i < seams; i++) {
            float yaw = i * TWO_PI / seams + (hash(seed, i) - .5F) * .35F;
            Vec3 dir = new Vec3(cos(yaw), 0, sin(yaw));
            ends[i] = floor.add(dir.scale(r * (.93 + .1 * hash(seed, i + 40))));
            Vec3 prev = floor;
            for (int k = 1; k <= 5; k++) {
                float u = k / 5F;
                if (u > run + .001F) break;
                Vec3 side = new Vec3(-dir.z, 0, dir.x);
                Vec3 next = k == 5 ? ends[i] : floor.add(dir.scale(r * u)).add(side.scale((hash(seed, i * 7 + k) - .5) * .9));
                crack(c, prev, next, seed + i * 11 + k, .1F + .05F * warn, alpha * (1 - settle * .6F));
                if (c.glow() && t < drop + 2) {
                    float pulse = (.5F + .5F * sin(t * (.5F + 1.5F * warn) + i)) * (.35F + .65F * warn);
                    c.line(prev.add(0, .02, 0), next.add(0, .02, 0), .22F, DEEP, alpha * pulse * .6F, alpha * pulse * .6F);
                    c.line(prev.add(0, .03, 0), next.add(0, .03, 0), .07F, CORE, alpha * pulse, alpha * pulse);
                }
                prev = next;
            }
        }
        if (t > 8) for (int i = 0; i < seams; i++) {
            Vec3 a0 = ends[i], b0 = ends[(i + 1) % seams];
            Vec3 mid = a0.lerp(b0, .5).subtract(floor).scale(1.03).add(floor);
            float show = smooth(8, 14, t) * alpha * (1 - settle * .6F);
            crack(c, a0, mid, seed + 300 + i, .09F, show);
            crack(c, mid, b0, seed + 400 + i, .09F, show);
            if (c.glow() && t < heave) {
                float pulse = .3F + .7F * warn;
                c.line(a0.add(0, .02, 0), mid.add(0, .02, 0), .05F, WAVE, show * pulse, show * pulse);
                c.line(mid.add(0, .02, 0), b0.add(0, .02, 0), .05F, WAVE, show * pulse, show * pulse);
            }
        }
        // The plates loading: rumble rings creeping in from the rim.
        if (t < heave) for (int i = 0; i < 2; i++) {
            float u = frac(t / 12F + i * .5F);
            pressure(c, floor.add(0, .03, 0), UP, r * (1 - u) + .3F, .05F, alpha * warn * u * .6F, .04F, t + i);
        }
        // The heave: every wedge tips up and out in slabs, then they slam back at the drop.
        if (t >= heave - 1) {
            float up = smooth(heave - 1, heave + 4, t), down = smooth(drop - 1, drop + 3, t);
            float tilt = up * (1 - down), lift = tilt * .7F;
            if (c.solid()) for (int i = 0; i < seams; i++) {
                float yaw = (i + .5F) * TWO_PI / seams;
                Vec3 dir = new Vec3(cos(yaw), 0, sin(yaw));
                for (int k = 0; k < 4; k++) {
                    float rr = r * (.22F + .22F * k), size = .45F + .18F * k;
                    float wob = (hash(seed, i * 5 + k) - .5F) * .3F;
                    Vec3 at = floor.add(dir.scale(rr)).add(0, lift * (.6 + .25 * k) - .12 * down * (1 - smooth(drop + 3, drop + 10, t)) - .1, 0);
                    c.box(at, size, .22F, size * .8F, -yaw + wob, -(.6F + .5F * hash(seed, i + k * 9)) * tilt, wob * 2 * tilt, k % 2 == 0 ? STONE : CRACK, 1);
                }
            }
            if (t < heave + 12) {
                float p = smooth(heave, heave + 12, t);
                pressure(c, floor.add(0, .4, 0), UP, .5F + r * 1.15F * p, .12F, alpha * (1 - p), .08F, t);
                if (c.glow() && t < heave + 3) c.glow(centre.add(0, 1, 0), r * .5F, WAVE, .5F * (1 - (t - heave) / 3));
                for (int i = 0; i < seams; i++) {
                    float yaw = i * TWO_PI / seams;
                    grit(c, floor.add(cos(yaw) * r * .55, .2, sin(yaw) * r * .55), UP.scale(1.4), minimal() ? 3 : 7, r * .25F, t - heave, 16, seed + i);
                }
            }
        }
        // The drop: a dust ring rolling in to the centre.
        if (t >= drop) {
            float p = smooth(drop, drop + 12, t);
            pressure(c, floor.add(0, .1, 0), UP, r * (1 - p) + .3F, .1F, alpha * (1 - p * .7F), .1F, t);
            for (int i = 0; i < seams; i++) {
                float yaw = (i + .5F) * TWO_PI / seams;
                grit(c, floor.add(cos(yaw) * r * (1 - p) * .9, .15, sin(yaw) * r * (1 - p) * .9), UP.scale(.3), minimal() ? 2 : 5, .5F, t - drop, 12, seed + 50 + i);
            }
        }
    }

    // ------------------------------------------------------------------
    // Ultimates (quake/QuakeUltimates)
    // ------------------------------------------------------------------

    /** The cost on the body: red and white strain. */
    private static final float[] STRAIN = rgb(0xFF5A5A);

    /**
     * Heartquake ({@code QuakeUltimates.Heartquake}): a ring locking round the foe and a column of rings lifting it,
     * rings shivering up and down it as it shakes, strain cracking red and white up her forearms as she draws back, the
     * tube of rings that blasts it along the ground (each ring a moment after the last, so the wave is seen to travel),
     * the fault ploughed behind it, and the fault erupting along its length.
     */
    static void heart(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity caster = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing();
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        float h = Math.max(.8F, a.scale()), phase = c.time() * .9F;
        int seed = a.seed() * 5 + 7;
        int lock = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.LOCK,
                shake = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.SHAKE,
                draw = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.DRAW,
                blast = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.BLAST,
                blasted = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.BLASTED,
                erupt = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.ERUPT;
        double throwLen = com.jayptucker.heroesevolved.quake.QuakeUltimates.Heartquake.THROW;
        Vec3 landing = base.add(facing.scale(throwLen));
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : base;
        // The lock: a ring closing round the foe's middle.
        float locked = UltArt.window(t, 0, blast + 1, 4, 1);
        if (locked > 0) {
            float close = smooth(0, lock, t);
            pressure(c, foeAt.add(0, h * .55, 0), UP, 2.6F - 1.8F * close, .07F, locked, .03F, phase);
        }
        // The shaking: rings running up and down the body and a column of them lifting it off the ground.
        float shaking = UltArt.window(t, shake, blast + 1, 3, 1);
        if (shaking > 0) {
            for (int i = 0; i < 4; i++) {
                float y = (float) (.5 + .5 * Math.sin(phase * .7F + i * 1.6F));
                pressure(c, foeAt.add(0, h * y, 0), UP, .55F + .1F * i, .04F, shaking * .8F, .08F, phase + i);
            }
            for (int i = 0; i < 5; i++) {
                double y = foeAt.y - base.y;
                if (y < .2) break;
                pressure(c, base.add(0, y * i / 5 + .05, 0), UP, .7F - .05F * i, .05F, shaking * .6F, .05F, phase * 1.3F + i);
            }
        }
        // The strain: red and white cracks running up her forearms as she draws back.
        float strain = UltArt.window(t, draw, blast + 8, 4, 6);
        if (strain > 0 && caster != null && c.glow()) {
            for (int s = -1; s <= 1; s += 2) {
                Vec3 hand = UltArt.hand(caster, c.partial, s, .5), elbow = UltArt.hand(caster, c.partial, s, .15).add(0, -.1, 0);
                c.bolt(hand, elbow, seed + s * 7 + (int) (t / 3), .06F, .03F, STRAIN, strain);
                c.bolt(hand, elbow, seed + s * 11 + (int) (t / 3), .05F, .012F, CORE, strain);
            }
        }
        // The blast: a tube of rings opening along the ground from her palms to where the foe lands.
        if (t >= blast && t < blast + 22) {
            Vec3 palms = a.origin().add(0, 1.2, 0).add(facing.scale(.8));
            float age = t - blast, f = 1 - smooth(10, 22, age);
            int rings = minimal() ? 6 : 12;
            for (int i = 0; i < rings; i++) {
                float d = (float) (i * (throwLen + 2) / rings), delay = d / 3, k = age - delay;
                if (k < 0) continue;
                float life = 1 - smooth(4, 12, k);
                pressure(c, palms.add(facing.scale(d)), facing, .18F + .55F * (float) Math.sqrt(d) * smooth(0, 3, k), .06F, f * life, .04F, phase + i);
            }
            if (c.glow() && age < 4) c.glow(palms, 1.2F * (1 - age / 4), CORE, 1 - age / 4);
        }
        // The fault ploughed behind the foe, and the dust it throws.
        if (t > blast) {
            float run = smooth(blast, blasted, t), f = fade(t - blast, a.piece().ticks - blast, 0, 14);
            Vec3 from = base.add(0, .05, 0), to = from.lerp(landing.add(0, .05, 0), run);
            crack(c, from, to, seed, .14F, f);
            crack(c, from.add(side.scale(.25)), to.add(side.scale(.2)), seed + 1, .05F, f * .7F);
            if (t < blasted + 6) grit(c, to, facing.scale(-1.2).add(0, .8, 0), 14, .6F, (t - blast) % 8, 8, seed + (int) ((t - blast) / 8));
        }
        // The eruption: pressure bursting up all along the fault, slabs of dust thrown.
        if (t >= erupt) {
            float age = t - erupt, f = fade(age, a.piece().ticks - erupt, 0, 14);
            int n = minimal() ? 4 : 8;
            for (int i = 0; i < n; i++) {
                float u = (i + .5F) / n, k = age - u * 4;
                if (k < 0) continue;
                Vec3 at = base.lerp(landing, u).add(0, .1, 0);
                pressure(c, at, UP, .3F + 2.4F * smooth(0, 10, k), .08F, f * (1 - smooth(6, 14, k)), .05F, phase + i);
                grit(c, at, new Vec3(0, 1.6, 0), 10, .9F, k, 14, seed + i * 9);
                dust(c, at, at.subtract(facing), k, 1.6F, seed + i);
            }
        }
    }

    /**
     * Pressure Barrier, one second (re-sent each second; the second in the seed, -1 its pop): a sphere of shimmering
     * rings round the body at the scale's radius, each turning on its own axis; the pop throws them outward.
     */
    static void barrier(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        Vec3 centre = (body != null ? body.getPosition(c.partial) : a.origin()).add(0, 1, 0);
        int second = a.seed();
        float r = a.scale(), phase = c.time() * .4F;
        if (second < 0) {
            float k = smooth(0, 10, t), f = 1 - smooth(4, a.piece().ticks, t);
            for (int i = 0; i < 4; i++) pressure(c, centre, new Vec3(cos(i * 1.3F), .6, sin(i * 1.3F)), r * (1 + 1.6F * k), .1F, f, .05F, phase);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.quake.QuakeUltimates.PressureBarrier.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float grow = second == 0 ? smooth(0, 8, t) : 1;
        int rings = minimal() ? 3 : 6;
        for (int i = 0; i < rings; i++) {
            float ang = phase * (.5F + .1F * i) + i * 1.05F;
            Vec3 axis = new Vec3(cos(ang), .4 + .3 * sin(ang * .7F + i), sin(ang));
            pressure(c, centre, axis, r * grow, .05F, f * .8F, .025F, phase * 2 + i);
        }
        if (c.soft()) c.shell(centre, r * grow, r * grow, r * grow, PI, WAVE, f * .05F, .2F, PLAIN, 0);
    }

    /** A ripple across a blow: a pressure ring on the plane across it, opening (scale its size). */
    static void ripple(Canvas c, Active a, float t) {
        Vec3 axis = a.origin().subtract(a.target());
        float k = smooth(0, 8, t), f = 1 - smooth(3, a.piece().ticks, t);
        pressure(c, a.origin(), axis, (.2F + 1.2F * k) * Math.max(.4F, a.scale()), .05F, f, .04F, t);
    }

    /** Groundswell on a friend (bound; re-sent every two seconds): a ring running out over the ground from their feet, rings round their fists. */
    static void swell(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        Vec3 feet = body.getPosition(c.partial).add(0, .06, 0);
        float k = smooth(0, 20, t), f = fade(t, a.piece().ticks, 2, 10), phase = c.time() * .6F;
        pressure(c, feet, UP, .4F + 2.4F * k, .06F, f * (1 - k), .04F, phase);
        pressure(c, feet, UP, .7F, .04F, f * .5F, .03F, phase);
        for (int s = -1; s <= 1; s += 2)
            pressure(c, UltArt.hand(body, c.partial, s, .5), UP, .18F, .02F, f * .6F, .04F, phase + s);
    }

    /**
     * Jawbreaker, the quaker's half ({@code combo/Jawbreaker}): a thin line of strained air along the ground from the
     * quaker through the foe (the warning); the fist lands and a fault tears along it, a ring of pressure racing down it,
     * grit flung up out of it as it gapes; then, as the teeth shut, rings of pressure out along the ground from the foe.
     * Origin the foe's feet, target where the quaker stood, seed the foe's id, scale the foe's height.
     */
    static void jawSplit(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.origin(), quaker = a.target();
        Entity body = c.level.getEntity(a.seed());
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int split = com.jayptucker.heroesevolved.combo.Jawbreaker.SPLIT, open = com.jayptucker.heroesevolved.combo.Jawbreaker.OPEN,
                land = com.jayptucker.heroesevolved.combo.Jawbreaker.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        Vec3 fault = com.jayptucker.heroesevolved.combo.Jawbreaker.split(feet, quaker);
        double ring = com.jayptucker.heroesevolved.combo.Jawbreaker.ring(width);
        Vec3 from = quaker.add(fault.scale(.7)).add(0, .04, 0), to = feet.add(fault.scale(ring + 2.2)).add(0, .04, 0);
        int seed = a.seed() * 19 + 11;
        // The warning: strained air along where it will tear.
        if (t >= split - 8 && t < split + 2 && c.glow()) {
            float k = smooth(split - 8, split - 2, t), gone = 1 - smooth(split, split + 2, t);
            c.line(from, from.lerp(to, k), .04F, WAVE, .7F * gone * f, .2F * gone * f);
            pressure(c, from.add(0, .05, 0), UP, .25F + .4F * (1 - k), .04F, .8F * gone * f, .05F, t);
        }
        if (t < split) return;
        float age = t - split, run = smooth(0, 3, age), gape = smooth(split, open, t) * (1 - smooth(land + 6, life, t));
        Vec3 head = from.lerp(to, run);
        // The fault: a dark tear, widest through the ring where the ground heaved apart.
        crack(c, from, head, seed, .1F + .14F * gape, f);
        crack(c, from.add(fault.scale(.4)), head, seed + 5, .06F + .1F * gape, f * .8F);
        // The gap: flat on the ground, a dark split where the two halves heaved apart, narrowing to the ends.
        if (c.soft() && gape > .02F) {
            Vec3 across = new Vec3(-fault.z, 0, fault.x);
            double half = (.1 + .8 * com.jayptucker.heroesevolved.combo.Jawbreaker.PART * gape);
            Vec3 a0 = feet.subtract(fault.scale(ring + 1.4)).add(0, .02, 0), a1 = feet.add(fault.scale(ring + 1.4)).add(0, .02, 0);
            Vec3 m0 = feet.subtract(fault.scale(ring * .7)).add(0, .02, 0), m1 = feet.add(fault.scale(ring * .7)).add(0, .02, 0);
            Vec3 l0 = m0.add(across.scale(half)), r0 = m0.subtract(across.scale(half)), l1 = m1.add(across.scale(half)), r1 = m1.subtract(across.scale(half));
            float al = .92F * f;
            c.tri(a0, l0, r0, CRACK, al, al, al);
            c.tri(l0, l1, r1, CRACK, al, al, al);
            c.tri(l0, r1, r0, CRACK, al, al, al);
            c.tri(l1, a1, r1, CRACK, al, al, al);
        }
        // The pressure ring racing down it.
        if (age < 5) pressure(c, head.add(0, .1, 0), UP, .5F + .3F * run, .06F, (1 - age / 5) * f, .12F, t);
        if (age < 4) pressure(c, from.add(0, .1, 0), UP, .4F + 1.6F * age / 4, .07F, (1 - age / 4) * f, .1F, t);
        grit(c, feet, UP.scale(1.2), minimal() ? 6 : 14, .8F, age, 14, seed + 1);
        grit(c, from.lerp(to, .3), UP.scale(.9), minimal() ? 4 : 8, .5F, age, 12, seed + 2);
        // The jaw shuts: rings out along the ground from the foe.
        if (t >= land) {
            float g = t - land;
            for (int k = 0; k < 2; k++) {
                float gk = g - k * 3;
                if (gk < 0 || gk > 10) continue;
                pressure(c, feet.add(0, .08, 0), UP, (float) ring + .2F + 3.2F * gk / 10, .07F, (1 - gk / 10) * f, .08F, t + k);
            }
            grit(c, feet.add(0, h + .2, 0), UP.scale(.8), minimal() ? 5 : 12, .9F, g, 14, seed + 3);
        }
    }

    /**
     * Drop Hammer, the quaker's half ({@code combo/DropHammer}): the stamp's ring at the quaker's feet, faults running out
     * to the foot of each post, rings of pressure climbing both posts and meeting at the beam as the ram shakes loose;
     * then, as it lands, rings out along the ground from the foe and grit thrown up. Origin the foe's feet, target where
     * the engineer stood, seed the foe's id, scale the foe's height.
     */
    static void hammerShock(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity quaker = a.bound(c);
        Entity body = c.level.getEntity(a.seed());
        Vec3 feet = a.origin(), engineer = a.target();
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int drop = com.jayptucker.heroesevolved.combo.DropHammer.DROP, land = com.jayptucker.heroesevolved.combo.DropHammer.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        Vec3 from = quaker != null ? quaker.getPosition(c.partial) : feet.add(2, 0, 0);
        double top = com.jayptucker.heroesevolved.combo.DropHammer.top(h);
        int seed = a.seed() * 23 + 1;
        if (t < drop) return;
        float age = t - drop;
        // The stamp.
        if (age < 6) pressure(c, from.add(0, .08, 0), UP, .4F + 2F * age / 6, .07F, (1 - age / 6) * f, .1F, t);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 post = com.jayptucker.heroesevolved.combo.DropHammer.post(feet, engineer, width, side);
            // A fault out to the post's foot.
            float run = smooth(0, 2, age);
            crack(c, from.add(0, .03, 0), from.lerp(post, run).add(0, .03, 0), seed + side, .08F, f * (1 - smooth(land + 4, life, t)));
            // Pressure climbing it.
            float climb = (age - 1.5F) / 2.5F;
            if (climb >= 0 && climb <= 1.2F) {
                float k = Math.min(1, climb);
                pressure(c, post.add(0, top * k, 0), UP, .32F + .1F * (1 - k), .05F, (1.2F - climb) / 1.2F * f, .12F, t + side);
            }
            grit(c, post, UP.scale(.5), minimal() ? 3 : 6, .25F, age, 10, seed + side * 5);
        }
        // Meeting at the beam: a ring round it as the ram shakes loose.
        if (age >= 3.5F && age < 8 && c.glow()) {
            float k = (age - 3.5F) / 4.5F;
            pressure(c, feet.add(0, top, 0), UP, .5F + 1.5F * k, .06F, (1 - k) * f, .1F, t);
        }
        // The landing: rings out along the ground, grit up round the foe.
        if (t >= land) {
            float g = t - land;
            for (int k = 0; k < 3; k++) {
                float gk = g - k * 2.5F;
                if (gk < 0 || gk > 11) continue;
                pressure(c, feet.add(0, .08, 0), UP, 1F + 4F * gk / 11, .08F, (1 - gk / 11) * f, .08F, t + k);
            }
            grit(c, feet, UP.scale(1.1), minimal() ? 6 : 16, 1.1F, g, 16, seed + 9);
        }
    }

    /**
     * Earthfall, the quaker's half ({@code combo/Earthfall}): the warning, a ring of strained air on the ground where it will
     * land, filling as the dive comes down; at the blow the stamp's ring, slabs of the ground tipped up in a ring round the
     * crater and falling back, cracks out to them, pressure rings rolling out and grit thrown up. Origin the foe's feet,
     * seed the foe's id.
     */
    static void earthfallRing(Canvas c, Active a, float t) {
        Vec3 feet = a.origin();
        int dive = com.jayptucker.heroesevolved.combo.Earthfall.DIVE, land = com.jayptucker.heroesevolved.combo.Earthfall.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        float reach = (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS;
        int seed = a.seed() * 29 + 3;
        // The warning: where it will land, filling round as the dive comes down.
        if (t >= dive - 4 && t < land && c.glow()) {
            float fill = smooth(dive - 4, land, t);
            pressure(c, feet.add(0, .06, 0), UP, reach, .03F, .35F * f, 0, t);
            if (fill > .01F) c.ring(feet.add(0, .07, 0), UP, reach, .06F, 0, TWO_PI * fill, WAVE, .85F * f);
        }
        if (t < land) return;
        float age = t - land;
        // Slabs of the ground tipped up in a ring round the crater, then dropping back.
        EarthArt.Rock rock = EarthArt.ground(c, feet);
        // Thick slabs heaved up steep, inner edge high, like the lip of a crater; a few chunks thrown up between them.
        int slabs = minimal() ? 8 : 12;
        float up = smooth(0, 2.5F, age) * (1 - smooth(12, 20, age));
        for (int i = 0; i < slabs && up > .01F; i++) {
            float ang = i * TWO_PI / slabs + hash(seed, i) * .2F, r = 1.9F + .45F * hash(seed, i + 20);
            float tip = (.85F + .35F * hash(seed, i + 40)) * up;
            Vec3 at = feet.add(cos(ang) * r, -.25 + .55 * up, sin(ang) * r);
            EarthArt.block(c, at, .62F, .3F, .95F, ang + HALF_PI, -tip, (hash(seed, i + 60) - .5F) * .35F * up, rock);
        }
        for (int i = 0; i < (minimal() ? 4 : 9) && age < 14; i++) {
            float ang = hash(seed, i + 100) * TWO_PI, out = 1.2F + 2.2F * hash(seed, i + 110), k = age / 14;
            float rise = 3.4F * k - 4.2F * k * k;
            if (rise < -.1F) continue;
            Vec3 at = feet.add(cos(ang) * out * (.4F + .6F * k), .2 + rise, sin(ang) * out * (.4F + .6F * k));
            EarthArt.chunk(c, at, .24F + .14F * hash(seed, i + 120), age * .5F + i, age * .3F, 0, rock, 1, seed + i);
        }
        // Cracks out to them.
        float grow = smooth(0, 2, age), gone = 1 - smooth(life - land - 10, life - land, age);
        for (int i = 0; i < (minimal() ? 6 : 10); i++) {
            float ang = i * TWO_PI / 10 + hash(seed, i + 80) * .4F, len = (2.4F + 1.4F * hash(seed, i + 90)) * grow;
            crack(c, feet.add(0, .03, 0), feet.add(cos(ang) * len, .03, sin(ang) * len), seed + i, .07F, gone * f);
        }
        // The stamp's rings rolling out, and grit.
        for (int k = 0; k < 3; k++) {
            float g = age - k * 2.5F;
            if (g < 0 || g > 12) continue;
            pressure(c, feet.add(0, .1, 0), UP, 1F + (reach + 1.5F) * g / 12, .09F, (1 - g / 12) * f, .1F, t + k);
        }
        grit(c, feet, UP.scale(1.4), minimal() ? 8 : 20, 1.6F, age, 18, seed + 7);
    }
}
