package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.RadiationVisuals;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.combo.Containment;
import com.jayptucker.heroesevolved.combo.GroundZero;
import com.jayptucker.heroesevolved.combo.Firewhirl;
import com.jayptucker.heroesevolved.combo.BottledSun;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.fade;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * Induced Radioactivity, all of it drawn here (the older short effects in {@code RadiationEffects} and
 * {@code NuclearEffects} forward to these pieces). One idea runs through it: a reactor's light. Heat is
 * orange going white-hot (the cone, the beam, the blasts), sickness and contaminated ground are a sickly
 * yellow-green, the EMP and a reactor's own glow are a cold Cherenkov blue. The hands are {@code RadiationGeometry}'s. Every blast is the same shape at a different size: a white
 * flash, a hot shock ring racing over the ground, a green ring following it, smoke and grit thrown up.
 */
final class RadiationArt {
    private static final float[] EMBER = rgb(0xFF4A0C), HEAT = rgb(0xFF9330), WHITE_HOT = rgb(0xFFF2D2),
            TOXIC = rgb(0xC4F23C), TOXIC_DEEP = rgb(0x5FAE1E), EMP = rgb(0x9ADCFF), EMP_PALE = rgb(0xE6F6FF),
            SMOKE = {0.33F, 0.3F, 0.27F}, DUST = {0.62F, 0.56F, 0.48F};
    private static final float[][] DEBRIS = {{0.42F, 0.3F, 0.2F}, {0.5F, 0.5F, 0.5F}, {0.36F, 0.36F, 0.34F}, {0.2F, 0.18F, 0.16F}};

    private RadiationArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case RAD_HEAT -> heat(c, a, t);
            case RAD_LEAP -> blast(c, a.origin(), a.scale(), t, a.piece().ticks, a.seed(), false);
            case RAD_SLAM -> blast(c, a.origin(), a.scale(), t, a.piece().ticks, a.seed(), true);
            case RAD_ZONE -> zone(c, a, t);
            case RAD_EMP -> emp(c, a, t);
            case RAD_BEAM -> beam(c, a, t);
            case RAD_CHARGE -> charge(c, a, t);
            case RAD_LANCE -> lance(c, a, t);
            case RAD_STAR_CHARGE -> critical(c, a, t);
            case RAD_STAR -> core(c, a, t);
            case RAD_STAR_BLAST -> criticalBlast(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Fission Star: a core grown in cupped hands, thrown, and going off
    // ------------------------------------------------------------------

    /** Between the cupped hands: in front of the chest in third person, low in the view in first. */
    private static Vec3 cupped(Canvas c, Entity e) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (e == mc.player && mc.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON) {
            Vec3 look = e.getViewVector(c.partial);
            return c.camera().add(look.scale(.7)).add(0, -.32, 0);
        }
        if (e instanceof net.minecraft.world.entity.LivingEntity l) return com.jayptucker.heroesevolved.radiation.RadiationGeometry.cupped(l, c.partial);
        float yaw = e.getYRot() * Mth.DEG_TO_RAD;
        return e.getPosition(c.partial).add(-Mth.sin(yaw) * .5, 1.1, Mth.cos(yaw) * .5);
    }

    /** The hot heart of the core: a white bead in a heat glow, rings of light orbiting it on tilted planes. */
    private static void bead(Canvas c, Vec3 at, float size, float spin, float alpha) {
        if (!c.glow()) return;
        c.glow(at, size * 3.2F, HEAT, alpha * .35F);
        c.glow(at, size * 1.6F, WHITE_HOT, alpha * .8F);
        c.glow(at, size * .6F, WHITE_HOT, alpha);
        for (int i = 0; i < 3; i++) {
            Vec3 axis = new Vec3(sin(spin * (1 + i * .4F) + i * 2), 1.2 - i * .5, cos(spin * (.8F + i * .3F) + i)).normalize();
            c.ring(at, axis, size * (1.3F + i * .35F), .025F + size * .02F, 0, TWO_PI, i == 1 ? TOXIC : HEAT, alpha * .8F);
        }
    }

    /** Fission Star charging: the core grows in the cupped hands while hot rings fall in on it. Bound to the caster. */
    private static void critical(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        float charge = Math.max(1, a.scale()), k = Mth.clamp(t / charge, 0, 1), f = Mth.clamp((a.piece().ticks - t) / 2, 0, 1);
        Vec3 at = cupped(c, e);
        bead(c, at, .06F + .16F * k, t * .2F, f * (.5F + .5F * k));
        if (c.glow()) for (int i = 0; i < 3; i++) {
            float phase = (t * (.05F + .1F * k) + i / 3F) % 1;
            Vec3 axis = new Vec3(sin(i * 2.1F), 1, cos(i * 1.3F)).normalize();
            c.ring(at, axis, 1.6F * (1 - phase) + .15F, .03F, 0, TWO_PI, i % 2 == 0 ? HEAT : WHITE_HOT, f * phase * (.4F + .5F * k));
        }
        if (c.glow() && k > .6F) {
            // Arcs of heat jumping off it as it nears critical.
            for (int i = 0; i < 3; i++) {
                float ang = hash(a.seed(), (int) t + i * 7) * TWO_PI;
                Vec3 d = new Vec3(cos(ang), hash(a.seed(), (int) t + i) - .5, sin(ang)).scale(.35 + .3 * k);
                c.bolt(at, at.add(d), a.seed() + (int) t + i, .2F, .015F, EMBER, f * (k - .6F) * 2);
            }
        }
    }

    /** The thrown core drifting out, with a heat trail behind it and a ring on the ground under it showing its blast. */
    private static void core(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float k = Mth.clamp(t / 2, 0, 1), now = now(c, t);
        Vec3 at = from.lerp(to, k);
        Vec3 back = from.subtract(to).normalize();
        bead(c, at, .22F, now * .25F, 1);
        if (c.glow()) {
            c.line(at, at.add(back.scale(2.2)), .2F, HEAT, .5F, 0);
            c.line(at, at.add(back.scale(1.2)), .07F, WHITE_HOT, .8F, 0);
        }
        // Where it would go off: a ring on the ground beneath.
        var hit = c.level.clip(new net.minecraft.world.level.ClipContext(at, at.add(0, -12, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            Vec3 ground = hit.getLocation().add(0, .06, 0);
            float near = 1 - Mth.clamp((float) (at.y - ground.y) / 12, 0, 1), r = a.scale();
            if (c.glow()) {
                c.ring(ground, UP, r, .07F, now * .05F, now * .05F + 4.6F, TOXIC, .45F * near + .15F);
                c.ring(ground, UP, r * .2F, .05F, 0, TWO_PI, HEAT, .5F * near);
            }
            if (c.soft()) c.disc(ground, UP, r, TOXIC_DEEP, .1F * near, 0);
        }
    }

    /** Fission Star going off: a white sphere bursting where it was, and the slam's blast on the ground under it. */
    private static void criticalBlast(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), ground = a.target();
        float r = Math.max(2, a.scale()), life = a.piece().ticks;
        if (c.glow()) {
            float k = out(t / 6), f = 1 - smooth(2, 12, t);
            c.glow(at, r * (.4F + .9F * k), WHITE_HOT, f);
            c.shell(at, r * k, r * k, r * k, Mth.PI, HEAT, .4F * f, .02F, Canvas.PLAIN, 0);
            c.shell(at, r * k * .7F, r * k * .7F, r * k * .7F, Mth.PI, WHITE_HOT, .3F * f, .02F, Canvas.PLAIN, 0);
        }
        blast(c, ground, r, t, life, a.seed(), true);
    }

    private static float now(Canvas c, float t) { return c.level == null ? t : (c.tick() % 24000L) + c.tickPartial(); }

    /** Two directions across the plane whose normal is {@code n}. */
    private static Vec3[] across(Vec3 n) {
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n) : UP.cross(n);
        u = u.normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }

    /** Fast out, slow to settle. */
    private static float out(float x) { x = Mth.clamp(x, 0, 1); return 1 - (1 - x) * (1 - x) * (1 - x); }

    // ------------------------------------------------------------------
    // Radiant Heat: a cone of heat from the palms
    // ------------------------------------------------------------------

    private static void heat(Canvas c, Active a, float t) {
        Vec3 hand = a.origin(), span = a.target().subtract(hand);
        float length = (float) span.length();
        if (length < 0.1F) return;
        Vec3 dir = span.scale(1 / length);
        Vec3[] b = across(dir);
        float s = a.scale(), life = a.piece().ticks, f = Mth.clamp((life - t) / 6, 0, 1);
        int seed = a.seed();
        if (c.glow()) {
            // The palms flare white.
            c.glow(hand, (0.7F + 0.5F * s) * (1 - smooth(0, 5, t)) + 0.2F, WHITE_HOT, 0.9F * f);
            // Staggered rings of heat race out and widen into the cone.
            for (int i = 0; i < 6; i++) {
                float ti = t - i * 1.1F;
                if (ti <= 0) continue;
                float d = length * out(ti / 7), r = 0.15F + d * 0.4F, fade = (1 - smooth(4, 10, ti)) * f;
                c.ring(hand.add(dir.scale(d)), dir, r, 0.07F + d * 0.02F, 0, TWO_PI, i == 0 ? WHITE_HOT : HEAT, 0.75F * fade);
                c.ring(hand.add(dir.scale(d)), dir, r * 1.08F, 0.18F + d * 0.03F, 0, TWO_PI, EMBER, 0.25F * fade);
            }
            // Rays of white heat along the cone, flickering.
            for (int i = 0; i < 9; i++) {
                float ang = hash(seed, i) * TWO_PI, spread = 0.35F + 0.55F * hash(seed, i + 20);
                float reach = length * out(t / 5) * (0.75F + 0.25F * hash(seed, i + 40));
                Vec3 tip = hand.add(dir.scale(reach)).add(b[0].scale(cos(ang) * reach * spread * 0.4F)).add(b[1].scale(sin(ang) * reach * spread * 0.4F));
                c.line(hand.add(dir.scale(0.2)), tip, 0.05F * s, i % 3 == 0 ? WHITE_HOT : HEAT, 0.7F * f, 0);
            }
            // Embers carried on, cooling.
            for (int i = 0; i < 12; i++) {
                float go = out((t + hash(seed, i + 60) * 3) / 10) * length * (0.6F + 0.5F * hash(seed, i + 70));
                float ang = hash(seed, i + 80) * TWO_PI, r = go * 0.38F * hash(seed, i + 90);
                Vec3 p = hand.add(dir.scale(go)).add(b[0].scale(cos(ang) * r)).add(b[1].scale(sin(ang) * r)).add(0, t * 0.03, 0);
                c.glow(p, 0.12F, hash(seed, i) < 0.3F ? WHITE_HOT : EMBER, 0.8F * f);
            }
        }
        if (c.soft()) {
            // Heat haze: thin smoke peeling off the end of the cone.
            for (int i = 0; i < 4; i++) {
                float k = smooth(2, 14, t), d = length * (0.55F + 0.12F * i);
                float ang = hash(seed, i + 100) * TWO_PI, r = d * 0.3F;
                Vec3 p = hand.add(dir.scale(d)).add(b[0].scale(cos(ang) * r)).add(b[1].scale(sin(ang) * r)).add(0, k * 0.8, 0);
                c.cloud(p, 0.5F + k * 0.6F, 0.35F + k * 0.4F, 0.5F + k * 0.6F, i, ang, 0.22F * k * f, Shades.smoke(c, SMOKE, 0.3F * (1 - k)));
            }
        }
    }

    // ------------------------------------------------------------------
    // Fission Leap's launch, and its slam: one blast at two sizes
    // ------------------------------------------------------------------

    /**
     * A blast on the ground at {@code o}, {@code radius} blocks across: a white flash, a hot shock ring racing out
     * over the ground with a green ring of sickness behind it, a ball of fire boiling up into smoke, dust rolling out
     * and stones thrown. The launch adds a column of thrust up the path; the slam adds a green pool that lingers.
     */
    private static void blast(Canvas c, Vec3 o, float radius, float t, float life, int seed, boolean slam) {
        float f = Mth.clamp((life - t) / 8, 0, 1);
        Vec3 ground = o.add(0, 0.06, 0);
        float reach = radius * 1.25F;
        if (c.glow()) {
            if (t < 5) {
                c.glow(o.add(0, 0.8, 0), (slam ? 4.5F : 3) * (1 - t / 5) + 1, WHITE_HOT, 0.95F * (1 - t / 5));
                c.glow(o.add(0, 0.4, 0), (slam ? 9 : 6) * (0.4F + t / 8), HEAT, 0.45F * (1 - t / 5));
            }
            float r = reach * out(t / 6);
            float hot = 1 - smooth(3, 14, t);
            c.ring(ground, UP, r, 0.25F + radius * 0.05F, 0, TWO_PI, WHITE_HOT, 0.8F * hot);
            c.ring(ground, UP, r * 1.04F, 0.6F + radius * 0.08F, 0, TWO_PI, HEAT, 0.45F * hot);
            float g = reach * 0.85F * out((t - 2) / 9);
            if (t > 2) c.ring(ground.add(0, 0.03, 0), UP, g, 0.3F, 0, TWO_PI, TOXIC, 0.6F * (1 - smooth(10, life, t)));
            if (!slam) {
                // The thrust that throws the caster: a column of light up the launch path.
                Vec3 up = new Vec3(0, 1, 0);
                float k = 1 - smooth(0, 10, t);
                c.line(o, o.add(up.scale(2 + 7 * out(t / 4))), 0.5F, HEAT, 0.5F * k, 0);
                c.line(o, o.add(up.scale(2 + 7 * out(t / 4))), 0.15F, WHITE_HOT, 0.9F * k, 0);
            } else {
                // A short pillar of light where it struck.
                float k = 1 - smooth(0, 8, t);
                c.line(o, o.add(0, 3 + radius * 1.5 * out(t / 3), 0), 0.9F, HEAT, 0.4F * k, 0);
                c.line(o, o.add(0, 3 + radius * 1.5 * out(t / 3), 0), 0.25F, WHITE_HOT, 0.9F * k, 0);
                // The ground left glowing green.
                c.glow(o.add(0, 0.2, 0), radius * 0.9F, TOXIC, 0.18F * smooth(4, 10, t) * f);
            }
            // Cracks of heat running out over the ground.
            for (int i = 0; i < 7; i++) {
                float ang = (i + hash(seed, i)) * TWO_PI / 7, len = radius * (0.5F + 0.5F * hash(seed, i + 7)) * out(t / 4);
                Vec3 end = ground.add(cos(ang) * len, 0, sin(ang) * len);
                c.bolt(ground, end, seed + i, 0.25F, 0.035F, EMBER, 0.7F * (1 - smooth(6, 20, t)));
            }
        }
        if (c.soft()) {
            // The fireball: billows boiling up out of the blast, burning out into smoke.
            int balls = slam ? 7 : 4;
            for (int i = 0; i < balls; i++) {
                float ang = hash(seed, i + 30) * TWO_PI, spread = radius * 0.35F * hash(seed, i + 31);
                float rise = (slam ? 2.2F : 1.2F) * out(t / 14) * (0.6F + 0.8F * hash(seed, i + 32)) + t * 0.02F;
                float size = (slam ? 0.7F : 0.45F) * (0.7F + 0.6F * hash(seed, i + 33)) * (0.6F + 0.8F * out(t / 6));
                float heat = 0.8F * (float) Math.exp(-t / 4);
                Vec3 at = o.add(cos(ang) * spread, size * 0.6F + rise, sin(ang) * spread);
                CloudMesh.Shade shade = heat > 0.35F ? Shades.fire(heat) : Shades.smoke(c, SMOKE, heat);
                c.cloud(at, size, size * 0.85F, size, i, t * 0.03F + i, 0.7F * f, shade);
            }
            // Dust rolling out with the shock and settling.
            int around = slam ? 18 : 12;
            float roll = reach * (0.8F + 0.35F * out(t / 10));
            for (int i = 0; i < around; i++) {
                float ang = (i + hash(seed, i + 50) * 0.6F) * TWO_PI / around;
                float size = (0.45F + 0.4F * hash(seed, i + 51)) * (0.7F + 0.6F * smooth(0, 12, t)) * Math.max(1, radius / 4.5F);
                Vec3 at = o.add(cos(ang) * roll, size * 0.4F + t * 0.015F, sin(ang) * roll);
                c.cloud(at, size * 1.3F, size * 0.6F, size * 1.3F, 40 + i, ang + t * 0.02F,
                        0.3F * smooth(1, 4, t) * (1 - smooth(12, life, t)), Shades.smoke(c, DUST, 0));
            }
            if (slam) c.disc(o.add(0, 0.05, 0), UP, radius, TOXIC_DEEP, 0.3F * smooth(3, 8, t) * f, 0);
        }
        if (c.solid()) {
            // Stones and grit thrown out of it.
            for (int i = 0; i < (slam ? 12 : 7); i++) {
                float ang = hash(seed, i + 70) * TWO_PI, pace = 0.25F + 0.3F * hash(seed, i + 71);
                float d = pace * t * radius / 4, y = 0.2F + t * (0.25F + 0.2F * hash(seed, i + 72)) - t * t * 0.022F;
                if (y < 0.05F) y = 0.05F;
                Vec3 at = o.add(cos(ang) * d, y, sin(ang) * d);
                c.box(at, 0.12F, 0.1F, 0.12F, i, t * 0.4F + i, i, DEBRIS[i % DEBRIS.length], f > 0.05F ? 1 : 0);
            }
        }
    }

    // ------------------------------------------------------------------
    // Contaminated ground
    // ------------------------------------------------------------------

    /** A sickly glow on the ground with a slowly turning edge, motes rising and bubbles of light popping. */
    private static void zone(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = Mth.clamp(Math.min(t / 2, (life - t) / 2), 0, 1);
        if (f <= 0) return;
        Vec3 o = a.origin().add(0, 0.05, 0);
        float r = a.scale(), now = now(c, t);
        int seed = (int) Math.floor(o.x * 31 + o.z * 17);
        if (c.soft()) c.disc(o, UP, r, TOXIC_DEEP, 0.22F * f, 0.05F * f);
        if (c.glow()) {
            for (int k = 0; k < 3; k++) {
                float from = now * 0.03F + k * TWO_PI / 3;
                c.ring(o, UP, r, 0.09F, from, from + 1.6F, TOXIC, 0.65F * f);
            }
            for (int i = 0; i < 10; i++) {
                float cycle = (now * 0.03F + hash(seed, i)) % 1;
                float ang = hash(seed, i + 10) * TWO_PI, d = r * (float) Math.sqrt(hash(seed, i + 20));
                Vec3 p = o.add(cos(ang) * d, cycle * 2.2F, sin(ang) * d);
                c.glow(p, 0.13F, i % 3 == 0 ? WHITE_HOT : TOXIC, 0.75F * f * sin(cycle * Mth.PI));
            }
            for (int i = 0; i < 4; i++) {
                float cycle = (now * 0.05F + hash(seed, i + 40)) % 1;
                float ang = hash(seed, i + 50) * TWO_PI, d = r * 0.8F * hash(seed, i + 60);
                c.ring(o.add(cos(ang) * d, 0.02, sin(ang) * d), UP, 0.15F + cycle * 0.6F, 0.04F, 0, TWO_PI, TOXIC, 0.6F * f * (1 - cycle));
            }
        }
    }

    // ------------------------------------------------------------------
    // EMP
    // ------------------------------------------------------------------

    /** A cold blue shell bursting out, a ring racing over the ground to the pulse's edge, current crackling along it. */
    private static void emp(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float reach = a.scale(), life = a.piece().ticks;
        int seed = a.seed();
        float r = reach * out(t / 7), fade = 1 - smooth(6, life, t);
        if (c.soft()) {
            float shell = Math.min(10, reach) * out(t / 5);
            c.shell(o.add(0, 0.9, 0), shell, shell * 0.8F, shell, Mth.PI, EMP_PALE, 0.32F * (1 - smooth(2, 12, t)), 0.12F, Canvas.PLAIN, 0);
        }
        if (c.glow()) {
            if (t < 4) c.glow(o.add(0, 1, 0), 2.5F + t, EMP_PALE, 0.9F * (1 - t / 4));
            c.ring(o.add(0, 0.06, 0), UP, r, 0.18F, 0, TWO_PI, EMP_PALE, 0.8F * fade);
            c.ring(o.add(0, 0.06, 0), UP, r * 1.03F, 0.5F, 0, TWO_PI, EMP, 0.35F * fade);
            // Current jumping along the ring.
            for (int i = 0; i < 10; i++) {
                float ang = (i + hash(seed, i)) * TWO_PI / 10, span = 0.35F + 0.25F * hash(seed, i + 10);
                Vec3 p0 = o.add(cos(ang) * r, 0.15 + hash(seed, i + 20) * 0.5, sin(ang) * r);
                Vec3 p1 = o.add(cos(ang + span) * r, 0.15 + hash(seed, i + 30) * 0.5, sin(ang + span) * r);
                if ((int) (t * 2 + i) % 3 != 0) c.bolt(p0, p1, seed + i + (int) t, 0.2F, 0.03F, i % 2 == 0 ? EMP_PALE : EMP, 0.8F * fade);
            }
            // Arcs reaching up from the caster in the first moments.
            for (int i = 0; i < 4 && t < 6; i++) {
                float ang = hash(seed, i + 40) * TWO_PI;
                c.bolt(o.add(0, 1.2, 0), o.add(cos(ang) * 1.1, 1.6 + hash(seed, i + 50) * 0.6, sin(ang) * 1.1), seed + i * 7 + (int) t, 0.2F, 0.025F,
                        EMP_PALE, 0.7F * (1 - t / 6));
            }
        }
    }

    // ------------------------------------------------------------------
    // Meltdown Beam
    // ------------------------------------------------------------------

    /** A thick beam of heat: a wide orange glow, a hot body and a white core, rings of heat running along it. */
    private static void beam(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), span = to.subtract(from);
        float length = (float) span.length();
        if (length < 0.1F) return;
        Vec3 dir = span.scale(1 / length);
        float s = a.scale(), now = now(c, t);
        // Re-sent every two ticks for four: two copies overlap, each drawn at about half strength.
        float f = 0.55F * Mth.clamp((a.piece().ticks - t) / 1.5F, 0, 1);
        if (c.glow()) {
            c.line(from, to, 0.5F * s, EMBER, 0.35F * f, 0.25F * f);
            c.line(from, to, 0.22F * s, HEAT, 0.9F * f, 0.7F * f);
            c.line(from, to, 0.07F * s, WHITE_HOT, 1F * f, 0.9F * f);
            for (int i = 0; i < 6; i++) {
                float d = (now * 1.8F + i * length / 6) % length;
                c.ring(from.add(dir.scale(d)), dir, 0.3F * s + 0.05F * (float) Math.sin(now + i), 0.06F, 0, TWO_PI, HEAT, 0.7F * f);
            }
            c.glow(from, 0.6F * s, WHITE_HOT, 0.8F * f);
            c.glow(to, 1.3F * s, HEAT, 0.7F * f);
            c.glow(to, 0.6F * s, WHITE_HOT, 0.9F * f);
        }
        if (c.soft()) {
            int seed = (int) now;
            float k = (now % 4) / 4;
            c.cloud(to.add(0, k * 0.8, 0), 0.4F + k * 0.4F, 0.3F + k * 0.3F, 0.4F + k * 0.4F, seed % 8, now * 0.1F, 0.35F * f * (1 - k), Shades.smoke(c, SMOKE, 0.2F));
        }
    }

    // ------------------------------------------------------------------
    // Gamma Lance
    // ------------------------------------------------------------------

    /**
     * A bolt of gamma light: a ring snaps open at the hand, a bright head races down the line dragging a green-white
     * trail (it reads even from straight behind, as a receding star), and a flash and ring burst where it ends. A faint
     * afterglow hangs along the whole line, then fades.
     */
    private static void lance(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), span = to.subtract(from);
        float length = (float) span.length();
        if (length < 0.1F || !c.glow()) return;
        Vec3 dir = span.scale(1 / length);
        float s = a.scale(), life = a.piece().ticks, f = Mth.clamp((life - t) / 5, 0, 1);
        float travel = out(t / 3);
        Vec3 head = from.add(dir.scale(length * travel));
        // The muzzle: rings opening at the hand, facing along the shot.
        for (int i = 0; i < 2; i++) {
            float ti = t - i * 1.2F;
            if (ti < 0) continue;
            float k = smooth(0, 6, ti);
            c.ring(from.add(dir.scale(0.3 + k * 0.8)), dir, 0.2F + k * (0.9F + 0.4F * s), 0.06F, 0, TWO_PI, i == 0 ? WHITE_HOT : TOXIC, 0.85F * (1 - k));
        }
        c.glow(from, 0.5F + 0.4F * s, TOXIC, 0.7F * (1 - smooth(0, 6, t)));
        // The trail behind the head: wide green glow, a hot white core.
        Vec3 tail = from.add(dir.scale(Math.max(0, length * travel - 7)));
        if (t < 6) {
            c.line(tail, head, 0.32F * s, TOXIC, 0.1F, 0.7F);
            c.line(tail, head, 0.1F * s, WHITE_HOT, 0.2F, 1F);
            c.glow(head, 0.7F * s, WHITE_HOT, 0.95F);
            c.glow(head, 1.6F * s, TOXIC, 0.5F);
        }
        // The afterglow along the line.
        c.line(from, head, 0.12F * s, TOXIC, 0.45F * f, 0.3F * f);
        c.line(from, head, 0.035F * s, WHITE_HOT, 0.7F * f, 0.5F * f);
        // Where it ends: a flash and a ring facing back at the caster.
        if (travel > 0.98F) {
            float k = smooth(3, 11, t);
            c.glow(to, (1.2F + 1.5F * k) * s, TOXIC, 0.8F * (1 - k));
            c.glow(to, 0.6F * s, WHITE_HOT, 0.9F * (1 - k));
            c.ring(to, dir, (0.3F + 1.6F * k) * s, 0.08F, 0, TWO_PI, TOXIC, 0.8F * (1 - k));
        }
    }

    // ------------------------------------------------------------------
    // Critical Mass building
    // ------------------------------------------------------------------

    /**
     * The moment before: the caster swells with light as they rise, rings of heat collapse in on them faster and
     * faster, and the ground under them cracks and glows.
     */
    /** Full detonation pieces follow the synced countdown, including pauses from outside containment. */
    static float reactorCharge(Active a, ClientLevel level) {
        if (a.scale() < 30 || a.entity() < 0) return -1;
        Entity entity = level.getEntity(a.entity());
        return entity == null ? -1 : RadiationVisuals.charge(entity.getId(), entity.getUUID());
    }

    private static void charge(Canvas c, Active a, float t) {
        float span = Math.max(1, a.scale());
        float k = Mth.clamp(t / span, 0, 1);
        Entity e = a.bound(c);
        if (span >= 30 && e != null) {
            float progress = reactorCharge(a, c.level);
            if (progress < 0 && t > 6) return;
            k = Math.max(0, progress);
        } else if (t > span + 2) return;
        Vec3 body = (e != null ? e.getPosition(c.partial) : a.origin()).add(0, 1.0, 0);
        Vec3 ground = a.origin().add(0, 0.06, 0);
        int seed = a.seed();
        if (c.glow()) {
            MiniBlast.charge(c, body, k, t, 1.2F);
            // Rings collapsing inward, quicker as it comes.
            for (int i = 0; i < 4; i++) {
                float phase = (t * (0.06F + 0.12F * k) + i * 0.25F) % 1;
                float r = 4.5F * (1 - phase) + 0.3F;
                Vec3 axis = new Vec3(sin(i * 1.3F + t * 0.05F) * 0.4, 1, cos(i * 1.7F) * 0.4).normalize();
                c.ring(body, axis, r, 0.06F + 0.05F * k, 0, TWO_PI, i % 2 == 0 ? HEAT : WHITE_HOT, 0.75F * phase * (0.4F + 0.6F * k));
            }
            // The ground cracking under it.
            for (int i = 0; i < 9; i++) {
                float ang = (i + hash(seed, i)) * TWO_PI / 9, len = (1 + 5 * hash(seed, i + 9)) * k;
                c.bolt(ground, ground.add(cos(ang) * len, 0, sin(ang) * len), seed + i, 0.3F, 0.05F + 0.04F * k, EMBER, 0.8F * k);
            }
            c.ring(ground, UP, 1 + 5 * k, 0.15F, 0, TWO_PI, HEAT, 0.5F * k);
        }
        if (c.soft()) {
            // Dust lifting off the ground as the heat builds.
            for (int i = 0; i < 8; i++) {
                float ang = hash(seed, i + 30) * TWO_PI, d = 1.5F + 3 * hash(seed, i + 31);
                float rise = ((t * 0.04F + hash(seed, i + 32)) % 1) * 1.6F;
                c.cloud(ground.add(cos(ang) * d, 0.3 + rise, sin(ang) * d), 0.5F, 0.3F, 0.5F, i, ang + t * 0.02F, 0.3F * k, Shades.smoke(c, DUST, 0));
            }
        }
    }

    // ------------------------------------------------------------------
    // The older short effects, drawn here now (RadiationEffects and NuclearEffects forward to these)
    // ------------------------------------------------------------------

    /** A small pulse of heat (scale its radius): a white flash, a hot ring and a green ring following it out. */
    static void pulse(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float r = Math.max(.4F, a.scale()), life = a.piece().ticks, k = out(t / (life * .7F)), f = 1 - smooth(life * .4F, life, t);
        if (c.glow()) {
            if (t < 3) c.glow(o, r * .8F * (1 - t / 3), WHITE_HOT, 1 - t / 3);
            c.ring(o, UP, r * k, .06F, 0, TWO_PI, HEAT, f);
            c.ring(o, UP, r * k * .8F, .04F, 0, TWO_PI, TOXIC, f * .8F);
        }
    }

    /** A dose of sickness settling on a body (origin its middle, scale its width): green motes spiralling in, a flash. */
    static void dose(Canvas c, Active a, float t) {
        Vec3 mid = a.origin();
        float w = Math.max(.4F, a.scale()), life = a.piece().ticks, f = fade(t, life, 0, 6);
        if (!c.glow()) return;
        for (int i = 0; i < (UltArt.minimal() ? 4 : 9); i++) {
            float k = Mth.clamp((t - i * .6F) / 10, 0, 1), ang = i * 2.4F + k * 4;
            float r = w * (1.4F - 1.2F * k);
            Vec3 p = mid.add(Mth.cos(ang) * r, (hash(a.seed(), i) - .5F) * 1.4F * (1 - k), Mth.sin(ang) * r);
            c.glow(p, .07F, i % 3 == 0 ? WHITE_HOT : TOXIC, f * (1 - k * .5F));
        }
        if (t > 8) c.glow(mid, w * .9F * (1 - smooth(8, 14, t)), TOXIC_DEEP, f * .6F);
    }

    /** Sickness jumping from body to body (origin the centre, scale its reach): green arcs reaching out and a ring. */
    static void chain(Canvas c, Active a, float t) {
        Vec3 o = a.origin().add(0, 1, 0);
        float r = Math.max(1, a.scale()), life = a.piece().ticks, k = out(t / 10), f = 1 - smooth(life * .5F, life, t);
        if (!c.glow()) return;
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + hash(a.seed(), i);
            Vec3 tip = o.add(Mth.cos(ang) * r * k, -.6 + hash(a.seed(), i + 9) * .6, Mth.sin(ang) * r * k);
            c.bolt(o, tip, a.seed() + i * 7 + (int) (t / 2), .3F, .05F, TOXIC, f);
            c.bolt(o, tip, a.seed() + i * 7 + (int) (t / 2), .3F, .018F, WHITE_HOT, f * .7F);
        }
        c.ring(a.origin().add(0, .05, 0), UP, r * k, .05F, 0, TWO_PI, TOXIC_DEEP, f);
    }

    /** Fallout: grey-green ash drifting down over the scale's radius. */
    static void fallout(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float r = Math.max(2, a.scale()), life = a.piece().ticks, f = fade(t, life, 6, 20);
        if (!c.glow()) return;
        int n = UltArt.minimal() ? 12 : 36;
        for (int i = 0; i < n; i++) {
            float ang = hash(a.seed(), i) * TWO_PI, d = Mth.sqrt(hash(a.seed(), i + 40)) * r;
            float y = 6 * (1 - ((t * .02F + hash(a.seed(), i + 80)) % 1));
            Vec3 p = o.add(Mth.cos(ang) * d + Mth.sin(t * .05F + i) * .3, y, Mth.sin(ang) * d);
            c.glow(p, .06F, i % 4 == 0 ? TOXIC : DUST, f * .55F);
        }
    }

    // ------------------------------------------------------------------
    // Ultimates (radiation/RadiationUltimates)
    // ------------------------------------------------------------------

    /**
     * Point of No Return ({@code RadiationUltimates.PointOfNoReturn}): the core in his chest climbing from orange to
     * white, light running out through his veins, rings of heat shimmering up off him, the foe reddening in his grip;
     * the white-out; the blast in small, its fireball rolling up into a mushroom cloud; and the green-lit crater.
     */
    static void point(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity him = a.bound(c), foe = UltArt.foe(c, a);
        int grab = com.jayptucker.heroesevolved.radiation.RadiationUltimates.PointOfNoReturn.GRAB,
                blastAt = com.jayptucker.heroesevolved.radiation.RadiationUltimates.PointOfNoReturn.BLAST;
        float heat = com.jayptucker.heroesevolved.radiation.RadiationUltimates.PointOfNoReturn.heat(t);
        float[] glow = mix(mix(EMBER, HEAT, Math.min(1, heat * 2)), WHITE_HOT, Math.max(0, heat * 2 - 1));
        if (him instanceof LivingEntity body && t < blastAt + 2) {
            Vec3 core = com.jayptucker.heroesevolved.radiation.RadiationGeometry.core(body, c.partial);
            Vec3 feet = body.getPosition(c.partial);
            if (c.glow()) {
                c.glow(core, .3F + .9F * heat, glow, .4F + .6F * heat);
                c.glow(core, .12F + .3F * heat, WHITE_HOT, .5F + .5F * heat);
                // Veins: lines of light running out from the core over the body, more of them the hotter it runs.
                int veins = (int) (4 + 10 * heat);
                for (int i = 0; i < veins; i++) {
                    float ang = hash(a.seed(), i) * TWO_PI, len = .3F + .9F * hash(a.seed(), i + 30);
                    Vec3 tip = core.add(Mth.cos(ang) * .3, (hash(a.seed(), i + 60) - .5) * 1.6 * len, Mth.sin(ang) * .3);
                    c.bolt(core, tip, a.seed() + i, .08F, .02F, glow, heat);
                }
            }
            // Heat shimmering up off him in rings.
            for (int i = 0; i < 3; i++) {
                float k = ((t * .05F) + i / 3F) % 1;
                if (c.glow()) c.ring(feet.add(0, .2 + k * 2.4, 0), UP, .6F + .3F * k, .03F, 0, TWO_PI, HEAT, heat * (1 - k) * .7F);
            }
        }
        // The foe reddening in his grip.
        if (foe != null && t >= grab && t < blastAt && c.glow()) {
            Vec3 chest = foe.getPosition(c.partial).add(0, foe.getBbHeight() * .55, 0);
            c.glow(chest, foe.getBbHeight() * .5F, EMBER, heat * .4F);
        }
        // The blast in small: the vision's blast, its fireball rolling up into a mushroom cloud.
        if (t >= blastAt) {
            Vec3 at = him != null ? him.getPosition(c.partial) : a.origin();
            float age = t - blastAt, life = a.piece().ticks - blastAt;
            // Twice Critical Mass's size for its reach (radius / 80): a cloud you can see, but a blast in small.
            MiniBlast.draw(c, at, com.jayptucker.heroesevolved.radiation.RadiationUltimates.PointOfNoReturn.BLAST_RADIUS / 40F,
                    com.jayptucker.heroesevolved.radiation.RadiationUltimates.PointOfNoReturn.BLAST_RADIUS * 1.15F, age, life);
            if (c.soft()) c.disc(at.add(0, .04, 0), UP, 2.2F, SMOKE, .6F * fade(age, life, 2, 20), .1F);
            if (c.glow()) c.ring(at.add(0, .06, 0), UP, 2.4F, .06F, 0, TWO_PI, TOXIC, fade(age, life, 6, 20) * .6F);
        }
    }

    /**
     * Lead Heart, one second (re-sent each second; the second in the seed, -1 the panels blowing out): a dome of lead-glass
     * panels round him at the scale's radius, dark grey with green light in the seams, a hot glow inside; the end throws
     * the panels out on a wave of heat.
     */
    static void lead(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        float r = a.scale();
        int panels = 10;
        if (second < 0) {
            blast(c, feet, r * 1.6F, t, a.piece().ticks, 51, false);
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.radiation.RadiationUltimates.LeadHeart.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float lock = second == 0 ? smooth(0, 14, t) : 1;
        for (int row = 0; row < 2; row++)
            for (int i = 0; i < panels; i++) {
                float a0 = (i + row * .5F) * TWO_PI / panels, a1 = a0 + TWO_PI / panels;
                float y0 = row * r * .55F, y1 = (row + 1) * r * .55F;
                float rr0 = r * (row == 0 ? 1 : .82F), rr1 = r * (row == 0 ? .82F : .4F);
                float drop = (1 - lock) * 2;
                Vec3 p0 = feet.add(Mth.cos(a0) * rr0, y0 + drop, Mth.sin(a0) * rr0), p1 = feet.add(Mth.cos(a1) * rr0, y0 + drop, Mth.sin(a1) * rr0);
                Vec3 p2 = feet.add(Mth.cos(a1) * rr1, y1 + drop, Mth.sin(a1) * rr1), p3 = feet.add(Mth.cos(a0) * rr1, y1 + drop, Mth.sin(a0) * rr1);
                if (c.soft()) {
                    c.tri(p0, p1, p2, SMOKE, f * .45F * lock, f * .45F * lock, f * .45F * lock);
                    c.tri(p0, p2, p3, SMOKE, f * .45F * lock, f * .45F * lock, f * .45F * lock);
                }
                if (c.glow()) {
                    c.line(p0, p1, .03F, TOXIC, f * lock, f * lock);
                    c.line(p1, p2, .03F, TOXIC, f * lock, f * lock);
                }
            }
        if (c.glow()) c.glow(feet.add(0, 1, 0), r * .6F, HEAT, f * .18F);
    }

    /**
     * Cherenkov Hearth, one second (re-sent each second; the second in the seed): a reactor's core rising at the spot,
     * the blue of a reactor pool in a cage of dark rods, a blue ring on the ground at the scale's reach, motes rising.
     */
    static void hearth(Canvas c, Active a, float t) {
        int second = a.seed();
        boolean last = second >= com.jayptucker.heroesevolved.radiation.RadiationUltimates.CherenkovHearth.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float rise = second == 0 ? smooth(0, 16, t) : 1, clock = now(c, t);
        Vec3 base = a.origin();
        Vec3 core = base.add(0, .4 + 1.0 * rise, 0);
        // The cage of rods.
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + clock * .01F;
            Vec3 foot = base.add(Mth.cos(ang) * .7, 0, Mth.sin(ang) * .7);
            if (c.solid()) c.box(foot.add(0, 1.0 * rise, 0), .06F, 1.0F * rise, .06F, ang, 0, 0, SMOKE, 1);
        }
        if (c.glow()) {
            c.glow(core, 1.6F * rise, EMP, f * .35F);
            c.glow(core, .6F * rise, EMP_PALE, f * .85F);
            bead(c, core, .18F * rise, clock * .1F, f);
            c.ring(base.add(0, .05, 0), UP, a.scale() * rise, .05F, 0, TWO_PI, EMP, f * .5F);
            for (int i = 0; i < (UltArt.minimal() ? 6 : 16); i++) {
                float k = ((clock * .02F) + hash(second, i)) % 1, ang = hash(i, 7) * TWO_PI, r = .3F + hash(i, 9) * 1.4F;
                c.glow(base.add(Mth.cos(ang) * r, k * 3, Mth.sin(ang) * r), .05F, EMP_PALE, f * (1 - k));
            }
        }
    }

    // ------------------------------------------------------------------
    // Combos
    // ------------------------------------------------------------------

    /**
     * Containment, the radioactive player's half: heat cupped in the hands and poured across into the sphere, pulses running
     * down the stream; inside, a core that climbs from a reactor's blue through orange to white and fills the sphere, its
     * rings turning faster as it nears critical, then white light pressing out on the walls; at the blow a column of
     * white-hot fire goes straight up out of the open crown with a ring spreading at its head. No smoke: puffs this small
     * read as rocks. Origin the foe's feet, target the field-maker's, scale the foe's height, seed its id; the shape and the
     * beats are Containment's.
     */
    static void containCore(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        float tall = Math.max(.6F, a.scale()), radius = Containment.radius(tall), life = a.piece().ticks;
        Vec3 at = Containment.centre(a.origin(), tall);
        int pour = Containment.POUR, critical = Containment.CRITICAL, land = Containment.LAND;
        float heat = Containment.heat(Math.min(t, land));
        float[] col = heat < .55F ? mix(EMP, HEAT, heat / .55F) : mix(HEAT, WHITE_HOT, (heat - .55F) / .45F);
        Entity e = a.bound(c);
        if (t < land) {
            float flow = smooth(pour - 2, pour + 2, t) * (1 - smooth(critical, critical + 2, t));
            // In the cupped hands, and poured across into the sphere.
            if (e != null && flow > 0) {
                Vec3 hands = cupped(c, e);
                bead(c, hands, .12F + .1F * heat, t * .2F, flow);
                Vec3 into = at.add(hands.subtract(at).normalize().scale(radius));
                c.line(hands, into, .16F, TOXIC, flow * .3F, flow * .25F);
                c.line(hands, into, .06F, col, flow * .9F, flow * .8F);
                // Pulses running down the stream.
                for (int k = 0; k < 3; k++) {
                    float u = ((t - pour) / 4 + k / 3F) % 1;
                    if (u < 0) u += 1;
                    c.glow(hands.lerp(into, u), .18F + .1F * heat, col, flow * .8F * sin(u * Mth.PI));
                }
                // Where it pours in through the wall: a splash of light on the face.
                c.glow(into, .35F + .2F * heat, col, flow * .5F);
            }
            // The core inside, filling the sphere as it heats.
            float on = smooth(pour, pour + 4, t);
            if (on > 0) {
                float flicker = 1 + .12F * heat * sin(t * (1.5F + 3 * heat));
                c.glow(at, radius * (.35F + .75F * heat) * flicker, col, on * (.35F + .45F * heat));
                c.glow(at, radius * (.15F + .3F * heat), WHITE_HOT, on * heat);
                c.shell(at, radius * .96F, radius * .96F, radius * .96F, Mth.PI, col, on * (.08F + .3F * heat), .7F, Canvas.PLAIN, 0);
                for (int i = 0; i < 3; i++) {
                    float spin = t * (.05F + .25F * heat) * (1 + i * .3F) + i * 2;
                    Vec3 axis = new Vec3(sin(spin), 1.1 - i * .5, cos(spin * .8F + i)).normalize();
                    c.ring(at, axis, radius * (.4F + .15F * i + .2F * heat), .03F + .02F * heat, 0, TWO_PI, i == 1 ? TOXIC : col, on * .7F);
                }
            }
            // Critical: white light pressing out on the walls.
            if (t >= critical) c.glow(at, radius * (1.3F + .3F * smooth(critical, land, t)), WHITE_HOT, .5F + .4F * smooth(critical, land, t));
            return;
        }
        // The column, straight up out of the crown.
        float since = t - land, rise = Math.min(1, since / 4), grow = 1 - (1 - rise) * (1 - rise);
        float fade = 1 - smooth(6, life - land, since);
        Vec3 crown = at.add(0, radius, 0);
        float height = Containment.COLUMN * grow, w = radius * sin(Containment.OPEN) * (1 - .25F * smooth(4, 14, since));
        if (since < 4) c.glow(crown, radius * 2.2F * (1 - since / 4) + 1, WHITE_HOT, .8F * (1 - since / 4));
        c.tube(crown, w * 1.25F, height, HEAT, .5F * fade, .1F * fade, Canvas.PLAIN, since * .1F);
        c.tube(crown, w * .7F, height, WHITE_HOT, .9F * fade, .3F * fade, Canvas.PLAIN, -since * .12F);
        c.tube(crown, w * 1.7F, height * .8F, TOXIC, .2F * fade, 0, Canvas.PLAIN, since * .05F);
        // Its head: a ring spreading and a glow; a green ring at the crown where the sphere let it out.
        Vec3 head = crown.add(0, height, 0);
        float spread = Math.min(1, since / 8);
        c.ring(head, UP, w * (1.5F + 3 * spread), .35F, 0, TWO_PI, HEAT, .6F * fade);
        c.ring(head, UP, w * (1.5F + 3 * spread), .1F, 0, TWO_PI, WHITE_HOT, .8F * fade);
        c.glow(head, w * 2 + 1, HEAT, .5F * fade);
        c.ring(crown, UP, w * (1 + 2 * spread), .12F, 0, TWO_PI, TOXIC, .6F * fade);
    }

    /**
     * Ground Zero, the radioactive player's half: a ring on the ground at the blast's reach from the start, filling round
     * as the blow nears; a core grown in the cupped hands from a reactor's blue to white; thrown on an arc with a hot trail
     * to the regenerator and the foe, where it swells white between them, rings racing round it; then the blast, a flash,
     * a shock ring over the ground and a ball of fire boiling up. Origin the ground under the foe, target the regenerator's
     * start, scale the foe's height, seed its id; the beats are GroundZero's.
     */
    static void zeroCore(Canvas c, Active a, float t) {
        float tall = Math.max(.6F, a.scale()), life = a.piece().ticks;
        Vec3 ground = a.origin(), at = GroundZero.core(ground, tall);
        int throwAt = GroundZero.THROW, critical = GroundZero.CRITICAL, land = GroundZero.LAND, seed = a.seed() * 19 + 11;
        if (t >= land) {
            // The blast's flash, rings and cracks (its glow pass only: its dust and smoke puffs read as boulders at this
            // distance), and a fireball of light boiling up under a spreading cap.
            if (!c.glow()) return;
            float since = t - land, grow = out(since / 10), gone = 1 - smooth(8, life - land, since);
            blast(c, ground, GroundZero.RADIUS * .85F, since, life - land, seed, false);
            for (int i = 0; i < 4; i++) {
                Vec3 ball = ground.add(0, .8 + grow * 3.2 * (.4 + .2 * i), 0);
                c.glow(ball, (1 + .45F * i) * (.5F + .5F * grow), i == 0 ? WHITE_HOT : i == 3 ? EMBER : HEAT, .55F * gone);
            }
            Vec3 cap = ground.add(0, .8 + grow * 3.4, 0);
            c.ring(cap, UP, 1 + 1.6F * grow, .5F, 0, TWO_PI, HEAT, .45F * gone);
            c.ring(cap, UP, 1 + 1.6F * grow, .15F, 0, TWO_PI, WHITE_HOT, .7F * gone);
            return;
        }
        if (!c.glow()) return;
        // The reach, on the ground: a ring that fills round as the blast nears.
        float warn = smooth(0, 4, t);
        Vec3 floor = ground.add(0, .06, 0);
        c.ring(floor, UP, GroundZero.RADIUS, .05F, 0, TWO_PI, TOXIC, .4F * warn);
        c.ring(floor, UP, GroundZero.RADIUS, .12F, 0, TWO_PI * Math.min(1, t / land), HEAT, .7F * warn);
        Entity e = a.bound(c);
        Vec3 hands = e != null ? cupped(c, e) : at.add(0, 2, 0);
        if (t < throwAt) {
            float grow = smooth(0, throwAt, t);
            bead(c, hands, .08F + .14F * grow, t * .25F, smooth(0, 3, t));
            c.glow(hands, .35F + .4F * grow, mix(EMP, WHITE_HOT, grow), .5F);
            return;
        }
        if (t < critical) {
            // Thrown: out of the hands on an arc, a hot trail behind it.
            float u = (t - throwAt) / GroundZero.FLY;
            int n = 10;
            Vec3[] trail = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) trail[i] = zeroArc(hands, at, Math.max(0, u - .35F + .35F * i / n));
            c.ribbon(trail, .22F, HEAT, 0, .6F);
            c.ribbon(trail, .07F, WHITE_HOT, 0, .9F);
            bead(c, trail[n], .24F, t * .3F, 1);
            return;
        }
        // Critical: swelling white between the two, rings racing round it.
        float k = smooth(critical, land, t), flicker = 1 + .15F * sin(t * 4.1F);
        c.glow(at, (1.2F + 2.4F * k) * flicker, HEAT, .4F + .3F * k);
        c.glow(at, (.6F + 1.6F * k) * flicker, WHITE_HOT, .6F + .4F * k);
        bead(c, at, .25F + .3F * k, t * .5F, 1);
        for (int i = 0; i < 3; i++) {
            float spin = t * (.3F + .1F * i) + i * 2.1F;
            Vec3 axis = new Vec3(sin(spin), 1.2 - i * .6, cos(spin * .7F)).normalize();
            c.ring(at, axis, .8F + .9F * k + .2F * i, .04F + .03F * k, 0, TWO_PI, i == 1 ? TOXIC : HEAT, .7F);
        }
    }

    /** A thrown core's path: from the hands to {@code to}, rising and falling a block and a half on the way. */
    private static Vec3 zeroArc(Vec3 from, Vec3 to, float u) { return from.lerp(to, u).add(0, Mth.sin(u * Mth.PI) * 1.5, 0); }

    /**
     * Bottled Sun, the radioactive player's half: heat climbing through them once they stand beside the foe, a core in
     * their cupped hands and rings of light round their chest going from a reactor's blue to white; at critical a white
     * sphere swelling from them. At the blow the speedster's funnel fills with fire, lit on its wall from inside and
     * twisting with the wind, the shock stopped at its foot, and the blast vents straight up out of its top in a column.
     * Origin the funnel's foot, target the radioactive player's start, scale the foe's height, seed its id; the beats are
     * BottledSun's and the funnel's shape and turn Firewhirl's.
     */
    static void sunCore(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        Vec3 feet = a.origin();
        Entity foe = c.level.getEntity(a.seed()), e = a.bound(c);
        float width = foe != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(foe) : .6F, life = a.piece().ticks;
        double ring = Firewhirl.ring(width);
        int critical = BottledSun.CRITICAL, land = BottledSun.LAND;
        Vec3 chest = e != null ? e.getPosition(c.partial).add(0, 1.1, 0) : BottledSun.beside(feet, a.target(), width).add(0, 1.1, 0);
        if (t < land) {
            float heat = BottledSun.heat(t), on = smooth(BottledSun.IN - 2, BottledSun.IN + 2, t);
            if (on <= 0) return;
            float[] col = heat < .55F ? mix(EMP, HEAT, heat / .55F) : mix(HEAT, WHITE_HOT, (heat - .55F) / .45F);
            Vec3 hands = e != null ? cupped(c, e) : chest;
            c.glow(chest, .6F + 1.2F * heat, col, on * (.3F + .4F * heat));
            bead(c, t < critical ? hands : chest, .08F + .2F * heat, t * .3F, on);
            for (int i = 0; i < 3; i++) {
                float spin = t * (.08F + .3F * heat) * (1 + i * .3F) + i * 2;
                Vec3 axis = new Vec3(sin(spin), 1.1 - i * .5, cos(spin * .8F + i)).normalize();
                c.ring(chest, axis, .45F + .15F * i + .3F * heat, .03F + .02F * heat, 0, TWO_PI, i == 1 ? TOXIC : col, on * .75F);
            }
            if (t >= critical) {
                float k = smooth(critical, land, t);
                c.glow(chest, (.8F + 2.2F * k) * (1 + .12F * sin(t * 4.1F)), WHITE_HOT, .5F + .4F * k);
            }
            return;
        }
        // The blast, held in the funnel as the wind unwinds (Firewhirl's funnel sinks to two fifths of its height).
        float since = t - land, grow = out(since / 6), gone = 1 - smooth(6, life - land, since);
        double height = Firewhirl.HEIGHT * (1 - .6 * smooth(land, land + 12, t));
        float turn = (float) (Firewhirl.laps(land) * TWO_PI) + since * .35F;
        if (since < 4) c.glow(chest, 4 * (1 - since / 4) + 1.5F, WHITE_HOT, .9F * (1 - since / 4));
        // Fire filling it from the foot up, each glow as wide as the funnel at its height.
        for (int i = 0; i < 6; i++) {
            double h = height * (i + .5) / 6;
            if (h > height * Math.min(1, grow * 1.4)) break;
            c.glow(feet.add(0, h, 0), (float) Firewhirl.wall(h, ring) * 1.05F, i < 2 ? WHITE_HOT : HEAT, .45F * gone);
        }
        // Its wall lit from inside: hot streaks climbing it, twisting as the wind does.
        for (int i = 0; i < 7; i++) {
            int n = 12;
            Vec3[] pts = new Vec3[n];
            float phase = turn * .8F + i * TWO_PI / 7 + hash(a.seed(), i) * .5F;
            for (int k = 0; k < n; k++) {
                double h = height * Math.min(1, grow * 1.4) * (.05 + .95 * k / (n - 1));
                double r = Firewhirl.wall(h, ring) * .97;
                float ang = phase + (float) h * .55F;
                pts[k] = feet.add(Mth.cos(ang) * r, h, Mth.sin(ang) * r);
            }
            c.ribbon(pts, .22F, HEAT, .7F * gone, .2F * gone);
            c.ribbon(pts, .07F, WHITE_HOT, .8F * gone, .1F * gone);
        }
        // The shock, stopped at the funnel's foot; the ground left sick inside it.
        Vec3 floor = feet.add(0, .08, 0);
        c.ring(floor, UP, (float) ring * (.3F + .7F * out(since / 3)), .3F, 0, TWO_PI, WHITE_HOT, .8F * (1 - smooth(3, 10, since)));
        c.ring(floor, UP, (float) ring, .5F, 0, TWO_PI, HEAT, .6F * (1 - smooth(4, 14, since)));
        c.ring(floor.add(0, .03, 0), UP, (float) ring * .85F, .25F, 0, TWO_PI, TOXIC, .5F * gone);
        // Venting straight up out of its top, once the fire has climbed to it: the column grows out of the fire, never
        // floating over the funnel's faint upper wind.
        double fireTop = height * Math.min(1, grow * 1.4);
        float vent = smooth(2, 4, since) * (1 - smooth(BottledSun.VENT, BottledSun.VENT + 8, since));
        float mouth = (float) Firewhirl.wall(height, ring);
        Vec3 base = feet.add(0, fireTop * .6, 0);
        float up = (float) (fireTop * .4) + BottledSun.COLUMN * out((since - 2) / 5);
        c.tube(base, mouth * .6F, up, HEAT, .55F * vent, .05F * vent, Canvas.PLAIN, since * .1F);
        c.tube(base, mouth * .25F, up, WHITE_HOT, .7F * vent, .2F * vent, Canvas.PLAIN, -since * .12F);
        Vec3 head = base.add(0, up, 0);
        c.ring(head, UP, mouth * (1 + 2.2F * out(since / 8)), .35F, 0, TWO_PI, HEAT, .6F * vent);
        c.ring(head, UP, mouth * (1 + 2.2F * out(since / 8)), .1F, 0, TWO_PI, WHITE_HOT, .8F * vent);
        c.glow(head, mouth + 1, HEAT, .4F * vent);
    }

    // ------------------------------------------------------------------
    // The actives added December 2026: Blowback, Fuel Rod, Quarantine (numbers in RadiationGeometry)
    // ------------------------------------------------------------------

    /** The rod's lead-grey casing, between the bands of light. */
    private static final float[] LEAD = rgb(0x5E6668);

    static void actives(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case RAD_BLOWBACK -> blowback(c, a, t);
            case RAD_ROD -> rodThrown(c, a, t);
            case RAD_ROD_HELD -> rodHeld(c, a, t);
            case RAD_ROD_HOME -> rodHome(c, a, t);
            case RAD_QUARANTINE_MARK -> quarantineMark(c, a, t);
            case RAD_QUARANTINE -> quarantine(c, a, t);
            case RAD_QUARANTINE_HIT -> quarantineHit(c, a, t);
            default -> { }
        }
    }

    /** Your own first-person view? */
    private static boolean firstPerson(Entity e) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return e == mc.player && mc.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON;
    }

    /** A palm as the viewer sees it: low at the side of the view in first person, {@code RadiationGeometry}'s otherwise. */
    private static Vec3 palm(Canvas c, Entity e, boolean main) {
        if (!(e instanceof LivingEntity l)) return e.getPosition(c.partial).add(0, 1.2, 0);
        if (firstPerson(e)) return ConjureArt.hand(c, l, main);
        return main ? com.jayptucker.heroesevolved.radiation.RadiationGeometry.hand(l, c.partial)
                : com.jayptucker.heroesevolved.radiation.RadiationGeometry.offHand(l, c.partial);
    }

    /** The reactor in the chest, or (in first person) just under the view, where the hands draw from. */
    private static Vec3 chest(Canvas c, Entity e) {
        if (firstPerson(e)) return c.camera().add(e.getViewVector(c.partial).scale(.4)).add(0, -.55, 0);
        if (e instanceof LivingEntity l) return com.jayptucker.heroesevolved.radiation.RadiationGeometry.core(l, c.partial);
        return e.getPosition(c.partial).add(0, 1.1, 0);
    }

    /**
     * The fuel rod: a lead-grey casing {@code length} long along {@code dir}, three bands of green light round it and a
     * white-hot core showing at both ends; {@code heat} brightens the light (1 fresh, 0 burnt out).
     */
    private static void rod(Canvas c, Vec3 mid, Vec3 dir, float length, float heat, float spin, float alpha) {
        if (alpha < .01F || dir.lengthSqr() < 1e-6) return;
        Vec3 d = dir.normalize(), half = d.scale(length / 2);
        if (c.solid()) {
            float yaw = (float) Mth.atan2(-d.x, d.z), pitch = (float) Math.asin(Mth.clamp(-d.y, -1, 1));
            c.box(mid, .065F, .065F, length / 2, yaw, pitch, spin, LEAD, 1);
        }
        if (c.glow()) {
            c.line(mid.subtract(half), mid.add(half), .2F, TOXIC, .3F * heat * alpha, .3F * heat * alpha);
            for (int i = -1; i <= 1; i++)
                c.ring(mid.add(d.scale(i * length * .3)), d, .085F, .035F, 0, TWO_PI, i == 0 ? WHITE_HOT : TOXIC, .9F * heat * alpha);
            c.glow(mid.add(half), .22F, WHITE_HOT, .9F * heat * alpha);
            c.glow(mid.subtract(half), .16F, TOXIC, .7F * heat * alpha);
        }
    }

    /**
     * Blowback: a white flash between the palms the viewer sees, then the blast driving out along the aim from where it
     * was fired (origin; target the end of its reach): rings of heat racing and widening into a cone, a white-hot disc
     * at its front, chips of slag thrown ahead and smoke left at its end. Behind, a wake of heat follows the caster as
     * the recoil hurls them back (bound to them), with rings of thrust where they left.
     */
    private static void blowback(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), span = a.target().subtract(from);
        float length = (float) span.length();
        if (length < .1F) return;
        Vec3 dir = span.scale(1 / length);
        Vec3[] b = across(dir);
        Entity e = a.bound(c);
        float life = a.piece().ticks, f = Mth.clamp((life - t) / 5, 0, 1), struck = Math.min(3, a.scale());
        int seed = a.seed();
        if (c.glow()) {
            // The palms the viewer sees flare white as it leaves them.
            if (e != null && t < 4) {
                Vec3 l = palm(c, e, true), r = palm(c, e, false), mid = l.add(r).scale(.5);
                float k = 1 - t / 4;
                c.glow(l, .35F * k + .1F, WHITE_HOT, k);
                c.glow(r, .35F * k + .1F, WHITE_HOT, k);
                c.line(mid, from.add(dir.scale(.4)), .3F * k, WHITE_HOT, .8F * k, .5F * k);
            }
            c.glow(from, 1.4F * (1 - smooth(0, 5, t)) + .2F, WHITE_HOT, .9F * (1 - smooth(0, 6, t)));
            // The cone: rings racing out and widening, a white one leading.
            for (int i = 0; i < 5; i++) {
                float ti = t - i * .8F;
                if (ti <= 0) continue;
                float d = length * out(ti / 4), r = .3F + d * .55F, fade = (1 - smooth(3, 9, ti)) * f;
                c.ring(from.add(dir.scale(d)), dir, r, .1F + d * .025F, 0, TWO_PI, i == 0 ? WHITE_HOT : HEAT, .8F * fade);
                c.ring(from.add(dir.scale(d)), dir, r * 1.1F, .25F + d * .03F, 0, TWO_PI, EMBER, .3F * fade);
            }
            // The white-hot front: a disc pushed out to the end of its reach.
            float front = length * out(t / 3), fr = .4F + front * .55F, hot = 1 - smooth(2, 8, t);
            c.disc(from.add(dir.scale(front)), dir, fr, WHITE_HOT, .5F * hot, .1F * hot);
            // Rays of heat along it.
            for (int i = 0; i < 8; i++) {
                float ang = hash(seed, i) * TWO_PI, reach = length * out(t / 3) * (.7F + .3F * hash(seed, i + 10));
                Vec3 tip = from.add(dir.scale(reach)).add(b[0].scale(cos(ang) * reach * .45F)).add(b[1].scale(sin(ang) * reach * .45F));
                c.line(from.add(dir.scale(.3)), tip, .06F, i % 3 == 0 ? WHITE_HOT : HEAT, .7F * hot, 0);
            }
            // It landed on someone: the far end flashes.
            if (struck > 0 && t > 2) {
                float k = smooth(2, 9, t);
                c.glow(from.add(dir.scale(length * .7)), (1 + struck * .4F) * (1 - k) + .3F, HEAT, .7F * (1 - k));
            }
            // The recoil: rings of thrust behind where it was fired, and a wake of heat to the caster flying back.
            for (int i = 0; i < 2; i++) {
                float ti = t - i * 1.5F;
                if (ti <= 0) continue;
                float k = smooth(0, 6, ti);
                c.ring(from.subtract(dir.scale(.6 + 1.4 * k)), dir, .3F + .8F * k, .07F, 0, TWO_PI, i == 0 ? HEAT : EMBER, .7F * (1 - k));
            }
            if (e != null && t < 10) {
                Vec3 body = e.getPosition(c.partial).add(0, e.getBbHeight() * .55, 0);
                float k = 1 - smooth(4, 10, t);
                c.line(from, body, .45F, HEAT, .05F * k, .35F * k);
                c.line(from, body, .12F, WHITE_HOT, .1F * k, .6F * k);
            }
        }
        if (c.solid()) {
            // Slag chips thrown ahead of the front.
            for (int i = 0; i < 8; i++) {
                float ang = hash(seed, i + 30) * TWO_PI, spread = .25F + .3F * hash(seed, i + 31);
                float go = Math.min(length + 1.5F, t * (.9F + .5F * hash(seed, i + 32)));
                Vec3 at = from.add(dir.scale(go)).add(b[0].scale(cos(ang) * go * spread)).add(b[1].scale(sin(ang) * go * spread))
                        .add(0, -t * t * .012, 0);
                c.box(at, .07F, .05F, .07F, i, t * .5F + i, i, DEBRIS[i % DEBRIS.length], f > .05F ? 1 : 0);
            }
        }
        if (c.soft()) {
            // Smoke left where the blast ran out.
            for (int i = 0; i < 4; i++) {
                float k = smooth(2, 14, t), d = length * (.6F + .12F * i);
                float ang = hash(seed, i + 50) * TWO_PI, r = d * .35F;
                Vec3 p = from.add(dir.scale(d)).add(b[0].scale(cos(ang) * r)).add(b[1].scale(sin(ang) * r)).add(0, k * .7, 0);
                c.cloud(p, .5F + k * .6F, .35F + k * .4F, .5F + k * .6F, i, ang, .22F * k * f, Shades.smoke(c, SMOKE, .3F * (1 - k)));
            }
        }
    }

    /**
     * Fuel Rod thrown: pulled out of the chest into the hand the viewer sees, then flying to where it sticks over the
     * scale's ticks (the same {@code RadiationGeometry.rodFlight} the server lands it on), a hot tail behind it. Where it
     * strikes: a flash, a green ring on the struck plane and chips thrown back off it. RAD_ROD_HELD draws it from there.
     */
    private static void rodThrown(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 to = a.target(), from = a.origin();
        float flight = Math.max(1, a.scale());
        Vec3 hand = e != null ? palm(c, e, true) : from;
        Vec3 dir = to.subtract(from).lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : to.subtract(from).normalize();
        int seed = a.seed();
        if (t < flight) {
            float k = t / flight;
            // The rod leaves the hand the viewer sees and joins the server's line as it goes.
            Vec3 start = hand.lerp(from, smooth(0, .5F, k)), at = start.lerp(to, k);
            rod(c, at, dir, 1.1F, 1, t * .6F, 1);
            if (c.glow()) {
                Vec3 tail = start.lerp(to, Math.max(0, k - 2.5F / flight * 1.2F));
                c.line(tail, at, .22F, HEAT, 0, .55F);
                c.line(tail, at, .07F, WHITE_HOT, 0, .9F);
                if (e != null && t < 3) {
                    // Drawn out of the chest: a bright seam from the reactor to the hand.
                    float f = 1 - t / 3;
                    c.line(chest(c, e), hand, .12F, WHITE_HOT, .8F * f, .9F * f);
                    c.glow(chest(c, e), .4F * f + .1F, TOXIC, .8F * f);
                }
            }
            return;
        }
        // The strike answers.
        float since = t - flight, f = 1 - smooth(0, 6, since);
        if (c.glow()) {
            c.glow(to, .9F * f + .2F, WHITE_HOT, f);
            c.glow(to, 1.8F * f, TOXIC, .5F * f);
            c.ring(to, dir, .3F + 1.4F * out(since / 5), .07F, 0, TWO_PI, TOXIC, .85F * f);
            c.ring(to, dir, .2F + .8F * out(since / 4), .04F, 0, TWO_PI, WHITE_HOT, .9F * f);
        }
        if (c.solid()) for (int i = 0; i < 6; i++) {
            Vec3[] b = across(dir);
            float ang = hash(seed, i) * TWO_PI, go = since * (.12F + .1F * hash(seed, i + 6));
            Vec3 at = to.subtract(dir.scale(go)).add(b[0].scale(cos(ang) * go * 1.5)).add(b[1].scale(sin(ang) * go * 1.5)).add(0, -since * since * .01, 0);
            c.box(at, .05F, .04F, .05F, i, since * .6F + i, i, DEBRIS[i % DEBRIS.length], f > .05F ? 1 : 0);
        }
    }

    /** Is a homing rod leaving from about here, sent after this piece? Then the stuck rod is gone from it. */
    private static boolean recalled(Active a, Vec3 at) {
        for (Active o : SetPieceClient.running(com.jayptucker.heroesevolved.styles.Piece.RAD_ROD_HOME))
            if (o.start() >= a.start() && o.origin().distanceToSqr(at) < 9) return true;
        return false;
    }

    /**
     * The rod where it stuck, radiating (re-sent; bound to the foe it is in): the rod standing out of the body along the
     * line it came in on, its bands breathing, a faint green ring on the ground at its reach and pulses of sickness going
     * out to it, motes rising off it.
     */
    private static void rodHeld(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.RAD_ROD_HELD, c.level.getGameTime())) return;
        Entity e = a.bound(c);
        Vec3 dir = a.target().subtract(a.origin());
        dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : dir.normalize();
        Vec3 at = e != null ? e.getPosition(c.partial).add(0, e.getBbHeight() * .55, 0) : a.origin();
        if (recalled(a, at)) return;
        float f = Mth.clamp(t / 2 + .5F, 0, 1) * Mth.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1), clock = now(c, t);
        float breathe = .75F + .25F * sin(clock * .3F);
        // Half of it buried: the rod stands back along the way it came.
        rod(c, at.subtract(dir.scale(.35)), dir, 1.1F, breathe, 0, f);
        float reach = Math.max(1, a.scale());
        if (c.glow()) {
            Vec3 ground = e != null ? e.getPosition(c.partial).add(0, .05, 0) : at.add(0, .05, 0);
            c.ring(ground, UP, reach, .05F, clock * .04F, clock * .04F + 4.4F, TOXIC, .4F * f);
            float pulse = (clock % 20) / 20;
            c.ring(ground.add(0, .03, 0), UP, reach * out(pulse), .08F, 0, TWO_PI, TOXIC, .55F * f * (1 - pulse));
            c.glow(at, 1.2F, TOXIC, .25F * f * breathe);
            for (int i = 0; i < 5; i++) {
                float k = (clock * .04F + hash(a.entity() + 11, i)) % 1, ang = hash(i, 5) * TWO_PI;
                c.glow(at.add(cos(ang) * .3 * k, k * 1.4, sin(ang) * .3 * k), .06F, i % 2 == 0 ? TOXIC : WHITE_HOT, .7F * f * (1 - k));
            }
        }
    }

    /**
     * The rod called home (bound to its thrower): it tears free with a flash and flies back along a low arc to the hand
     * the viewer sees, over the scale's ticks ({@code RadiationGeometry.ROD_HOME}); as it lands, the Core it carried (the
     * seed) runs up the arm into the chest as beads of light.
     */
    private static void rodHome(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 from = a.origin();
        float home = Math.max(1, a.scale());
        Vec3 hand = e != null ? palm(c, e, true) : a.target();
        if (c.glow() && t < 4) {
            float k = 1 - t / 4;
            c.glow(from, .7F * k + .2F, WHITE_HOT, k);
            c.ring(from, hand.subtract(from).normalize(), .3F + .9F * (1 - k), .05F, 0, TWO_PI, TOXIC, .8F * k);
        }
        if (t < home) {
            float k = smooth(0, 1, t / home);
            Vec3 at = from.lerp(hand, k).add(0, sin(k * Mth.PI) * Math.min(2, from.distanceTo(hand) * .12), 0);
            Vec3 next = from.lerp(hand, Math.min(1, k + .1F)).add(0, sin(Math.min(1, k + .1F) * Mth.PI) * Math.min(2, from.distanceTo(hand) * .12), 0);
            Vec3 dir = next.subtract(at);
            rod(c, at, dir.lengthSqr() < 1e-6 ? hand.subtract(from) : dir, 1.1F, .9F, t * .8F, 1);
            if (c.glow()) {
                Vec3 tail = from.lerp(hand, Math.max(0, k - .25F)).add(0, sin(Math.max(0, k - .25F) * Mth.PI) * Math.min(2, from.distanceTo(hand) * .12), 0);
                c.line(tail, at, .16F, TOXIC, 0, .5F);
            }
            return;
        }
        // Home: the Core it carried runs into the chest.
        if (!c.glow() || e == null) return;
        float since = t - home, f = 1 - smooth(0, 4, since);
        Vec3 heart = chest(c, e);
        c.glow(hand, .5F * f + .1F, WHITE_HOT, f);
        int beads = Math.max(1, Math.min(5, a.seed() / 3));
        for (int i = 0; i < beads; i++) {
            float k = Mth.clamp(since / 3 - i * .15F, 0, 1);
            c.glow(hand.lerp(heart, out(k)), .1F, i % 2 == 0 ? HEAT : WHITE_HOT, f * (k < 1 ? 1 : 0));
        }
        c.glow(heart, .6F * smooth(1, 3, since) * f, HEAT, .7F * f);
    }

    /** A fence post's angle round the Quarantine ring. */
    private static final int POSTS = 14;

    /**
     * Quarantine's warning (scale its radius): a thin ring on the ground at once, a bright arc sweeping round it that
     * closes exactly as the fence stands ({@code RadiationGeometry.QUARANTINE_WINDUP}, this piece's life), the fence's
     * posts drawn as faint blueprint lines rising, and the ground inside tinted.
     */
    private static void quarantineMark(Canvas c, Active a, float t) {
        Vec3 o = a.origin().add(0, .05, 0);
        float r = Math.max(1, a.scale()), k = Mth.clamp(t / com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_WINDUP, 0, 1);
        float height = (float) com.jayptucker.heroesevolved.radiation.RadiationGeometry.FENCE_HEIGHT;
        if (c.glow()) {
            c.ring(o, UP, r, .04F, 0, TWO_PI, TOXIC, .5F);
            c.ring(o.add(0, .02, 0), UP, r, .12F, 0, TWO_PI * k, TOXIC, .85F);
            c.ring(o.add(0, .03, 0), UP, r, .04F, 0, TWO_PI * k, WHITE_HOT, .9F);
            // The sweep's bright head.
            c.glow(o.add(cos(TWO_PI * k) * r, .1, sin(TWO_PI * k) * r), .35F, WHITE_HOT, .9F * (1 - k * .5F));
            for (int i = 0; i < POSTS; i++) {
                float ang = i * TWO_PI / POSTS;
                if (ang > TWO_PI * k) break;
                Vec3 foot = o.add(cos(ang) * r, 0, sin(ang) * r);
                c.line(foot, foot.add(0, height * smooth(0, .4F, k - ang / TWO_PI + .2F), 0), .03F, TOXIC, .5F, .15F);
            }
        }
        if (c.soft()) c.disc(o, UP, r, TOXIC_DEEP, .12F * k, .2F * k);
    }

    /**
     * The Quarantine fence (re-sent each second, the second in the seed; target its top, scale its radius): lead posts
     * round the ring with green rails of light between them and a thin curtain of light, brightest in bars. In its first
     * second the posts snap up out of the ground in turn, each landing with a bright seam; in its last it fades.
     */
    private static void quarantine(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.RAD_QUARANTINE, c.level.getGameTime())) return;
        int second = a.seed();
        boolean first = second <= 0, last = second >= com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_TICKS / 20 - 1;
        float f = Mth.clamp(t / 2 + (first ? 0 : .5F), 0, 1) * (last ? 1 - smooth(14, 22, t) : 1);
        Vec3 o = a.origin();
        float r = Math.max(1, a.scale()), height = (float) (a.target().y - o.y), clock = now(c, t);
        for (int i = 0; i < POSTS; i++) {
            float ang = i * TWO_PI / POSTS;
            // First second: the posts snap up in turn round the ring.
            float rise = first ? smooth(i * .5F, i * .5F + 3, t) : 1;
            if (rise <= 0) continue;
            Vec3 foot = o.add(cos(ang) * r, 0, sin(ang) * r);
            float h = height * rise;
            if (c.solid()) c.box(foot.add(0, h / 2, 0), .07F, h / 2, .07F, -ang, 0, 0, LEAD, f > .05F ? 1 : 0);
            if (c.glow()) {
                c.glow(foot.add(0, h, 0), .2F, TOXIC, .8F * f);
                // The seam where it lands.
                if (first) {
                    float seam = smooth(i * .5F + 2.5F, i * .5F + 3, t) * (1 - smooth(i * .5F + 3, i * .5F + 7, t));
                    c.glow(foot.add(0, .1, 0), .5F, WHITE_HOT, seam);
                    c.ring(foot.add(0, .04, 0), UP, .2F + .4F * seam, .05F, 0, TWO_PI, WHITE_HOT, seam);
                }
            }
        }
        if (!c.glow()) return;
        float build = first ? smooth(2, POSTS * .5F + 4, t) : 1;
        // Rails of light round the ring, swept on as the posts stand.
        for (int k = 0; k < 3; k++) {
            float y = height * (.2F + .33F * k);
            c.ring(o.add(0, y, 0), UP, r, .05F, 0, TWO_PI * build, k == 1 ? WHITE_HOT : TOXIC, .7F * f);
        }
        float flicker = .8F + .2F * sin(clock * .5F);
        c.tube(o, r, height, TOXIC, .22F * f * build * flicker, .04F * f * build,
                (theta, phi) -> .3F + .7F * (float) Math.pow(Math.abs(cos(theta * POSTS / 2F + clock * .02F)), 6), clock * .01F);
        c.ring(o.add(0, .05, 0), UP, r, .1F, 0, TWO_PI, TOXIC, .6F * f);
    }

    /** A foe thrown back off the fence: a flash on it, a ring on its plane and chips of light thrown back off it. */
    private static void quarantineHit(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), away = a.target().subtract(at);
        away = away.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : away.normalize();
        float h = Math.max(.6F, a.scale()), f = 1 - smooth(0, a.piece().ticks, t), k = out(t / 5);
        int seed = a.seed();
        if (c.glow()) {
            c.glow(at, (.8F + h * .4F) * (1 - k) + .2F, WHITE_HOT, f);
            c.ring(at, away, .3F + h * .8F * k, .06F, 0, TWO_PI, TOXIC, .9F * f);
            c.bolt(at.add(0, -h / 2, 0), at.add(0, h / 2 + .6, 0), seed, .25F, .04F, TOXIC, .8F * f);
            for (int i = 0; i < 6; i++) {
                Vec3[] b = across(away);
                float ang = hash(seed, i) * TWO_PI, go = t * (.15F + .1F * hash(seed, i + 6));
                Vec3 p = at.add(b[0].scale(cos(ang) * go)).add(b[1].scale(sin(ang) * go)).add(away.scale(go * .6));
                c.glow(p, .07F, i % 2 == 0 ? TOXIC : WHITE_HOT, f);
            }
        }
    }
}
