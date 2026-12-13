package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combo.GroundZero;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Claire Bennet's blood and heartbeat as set pieces, in the look her older effects already have
 * ({@code RegenerationEffects}): crimson for blood, warm gold for life. Blood is drawn with normal blending, so it reads
 * as blood rather than light; only its wet highlight glows. Four primitives draw every piece:
 * <ul>
 *   <li>{@link #strand}: a sagging, wavering ribbon of blood between two points;</li>
 *   <li>{@link #drops}: beads of blood travelling along a line;</li>
 *   <li>{@link #beat}: a heartbeat ring that jumps twice (lub-dub);</li>
 *   <li>{@link #ecg}: a heart-monitor trace whose spikes can flatten.</li>
 * </ul>
 * Palette: {@code B0101C} blood, {@code FF4050} bright, {@code 3A060C} clot, {@code FFD9A0} life, {@code FFF4F0} core.
 */
final class RegenArt {
    private static final float[] BLOOD = rgb(0xB0101C), BRIGHT = rgb(0xFF4050), CLOT = rgb(0x3A060C), LIFE = rgb(0xFFD9A0),
            CORE = rgb(0xFFF4F0);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private RegenArt() {}

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), end = a.target();
        Entity bound = a.bound(c);
        float life = a.piece().ticks, size = a.scale();
        float clock = (c.tick() % 2400 + c.tickPartial());
        int seed = a.seed();
        switch (a.piece()) {
            case REGEN_STREAM -> {
                Vec3 from = bound == null ? at : bound.getPosition(c.partial).add(0, 1.1, 0)
                        .add(bound.getViewVector(c.partial).scale(0.55));
                float alpha = fade(t, life, 1, 2) * 0.6F;
                strand(c, from, end, clock * 0.4F, 0.09F, alpha, 0.35F);
                drops(c, from, end, clock * 0.09F, minimal() ? 3 : 6, 0.07F, alpha * 1.6F, 0.35F);
                if (c.glow()) c.glow(end, 0.35F, BRIGHT, alpha * 0.5F);
            }
            case REGEN_FAN -> fan(c, at, end.subtract(at), t, seed);
            case REGEN_IMPACT -> {
                Vec3 ground = at.add(0, 0.06, 0);
                float p = clamp(t / 20, 0, 1), open = 1 - (float) Math.pow(1 - clamp(t / 8, 0, 1), 3);
                if (c.soft()) for (int i = 0; i < (minimal() ? 6 : 12); i++) {
                    float ang = i * TWO_PI / 12 + hash(seed, i) * 0.4F, reach = size * (0.4F + 0.5F * hash(seed, i + 30)) * open;
                    Vec3 d = new Vec3(cos(ang), 0, sin(ang));
                    gash(c, ground.add(d.scale(0.3)), ground.add(d.scale(0.3 + reach)), seed + i, 0.07F, (1 - p) * 0.9F);
                }
                beat(c, ground.add(0, 0.02, 0), UP, size, t, 1 - p);
                if (c.glow() && t < 4) c.glow(at.add(0, 0.8, 0), 0.9F, BRIGHT, 0.6F * (1 - t / 4));
            }
            case REGEN_PAYBACK -> {
                Vec3 o = bound == null ? at : bound.getPosition(c.partial);
                float alpha = fade(t, life, 0.5F, 10);
                beat(c, o.add(0, 0.06, 0), UP, size, t, alpha);
                beat(c, o.add(0, 1.1, 0), UP, size * 0.6F, t - 2, alpha * 0.7F);
                if (c.glow() && t < 5) c.glow(o.add(0, 1.1, 0), 0.7F, LIFE, 0.7F * (1 - t / 5));
            }
            case REGEN_FEIGN -> {
                if (bound == null) return;
                Vec3 o = bound.getPosition(c.partial);
                // Above the body lying still: a heart monitor whose beat slows and flattens.
                float alpha = fade(t, life, 2, 2) * 0.8F;
                Vec3 right = Vec3.directionFromRotation(0, bound.getYRot() + 90);
                ecg(c, o.add(0, 1.0, 0), right, 1.4F, clock * 0.05F, alpha, clamp(1 - size, 0, 1) * 0.8F);
            }
            case REGEN_CPR -> {
                Vec3 o = bound == null ? at : bound.getPosition(c.partial);
                float alpha = fade(t, life, 1, 6);
                Vec3 chest = o.add(0, Math.max(0.6, size * 0.6), 0);
                for (int i = 0; i < 3; i++) {
                    float k = clamp((t - i * 5) / 5, 0, 1);
                    if (k > 0 && k < 1) beat(c, chest, UP, 0.4F + 0.5F * k, k * 6, alpha * (1 - k));
                }
                Vec3 right = Vec3.directionFromRotation(0, (bound == null ? 0 : bound.getYRot()) + 90);
                // Flat at first, then the beat comes back.
                ecg(c, o.add(0, Math.max(1.6, size + 0.4), 0), right, 1.2F, t * 0.05F, alpha, clamp(1 - t / 12, 0, 1));
            }
            default -> { }
        }
    }

    /** Bloodletting: a fan of blood flung from the palm, arcing and falling, splashing where it lands. */
    private static void fan(Canvas c, Vec3 from, Vec3 dir, float t, int seed) {
        Vec3 d = dir.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = d.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        float reach = (float) dir.length();
        int count = minimal() ? 9 : 18;
        float travel = clamp(t / 7, 0, 1);
        for (int i = 0; i < count; i++) {
            float spread = (i / (float) (count - 1) - 0.5F) * 1.2F + (hash(seed, i) - 0.5F) * 0.15F;
            float far = reach * (0.55F + 0.45F * hash(seed, i + 40));
            Vec3 aim = d.add(side.scale(spread)).normalize();
            float k = travel;
            Vec3 p = from.add(aim.scale(far * k)).add(0, 0.6 * k - 1.6 * k * k, 0);
            Vec3 tail = from.add(aim.scale(far * Math.max(0, k - 0.15F))).add(0, 0.6 * (k - 0.15) - 1.6 * (k - 0.15) * (k - 0.15), 0);
            float alpha = fade(t, 16, 0.5F, 6);
            if (c.soft()) c.line(tail, p, 0.06F, BLOOD, alpha * 0.5F, alpha);
            if (c.glow()) c.glow(p, 0.06F, BRIGHT, alpha * 0.5F);
            if (travel >= 1 && c.soft()) {
                // A splash where it lands.
                Vec3 land = from.add(aim.scale(far)).add(0, -1.0, 0);
                c.disc(land, UP, 0.15F + 0.1F * hash(seed, i + 70), CLOT, alpha * 0.7F, alpha * 0.2F);
            }
        }
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** A ribbon of blood from one point to another, sagging by {@code sag} and wavering, with a wet glowing line along it. */
    static void strand(Canvas c, Vec3 from, Vec3 to, float phase, float width, float alpha, float sag) {
        if (alpha < 0.01F) return;
        int n = 24;
        Vec3[] pts = new Vec3[n + 1];
        Vec3 dir = to.subtract(from);
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, bend = 4 * u * (1 - u);
            pts[i] = from.add(dir.scale(u)).add(0, -sag * bend, 0).add(side.scale(0.05 * bend * sin(u * 12 + phase * 6)));
        }
        // Each point fades near the camera, so a stream passing the viewer doesn't fill the screen.
        float[] w = new float[n + 1], wet = new float[n + 1], body = new float[n + 1], shine = new float[n + 1];
        Vec3 eye = c.camera();
        for (int i = 0; i <= n; i++) {
            float near = (float) clamp((pts[i].distanceTo(eye) - 1.2) / 2.4, 0, 1);
            w[i] = width; wet[i] = width * 0.3F; body[i] = alpha * near; shine[i] = alpha * 0.6F * near;
        }
        if (c.soft()) c.ribbon(pts, w, BLOOD, body);
        if (c.glow()) c.ribbon(pts, wet, BRIGHT, shine);
    }

    /** Beads of blood moving along a sagging line; {@code phase} slides them. */
    static void drops(Canvas c, Vec3 from, Vec3 to, float phase, int count, float size, float alpha, float sag) {
        if (alpha < 0.01F) return;
        Vec3 dir = to.subtract(from);
        for (int i = 0; i < count; i++) {
            float u = frac(phase + i / (float) count), bend = 4 * u * (1 - u);
            Vec3 p = from.add(dir.scale(u)).add(0, -sag * bend, 0);
            if (c.soft()) c.disc(p, c.camera().subtract(p), size, BLOOD, alpha, alpha * 0.5F);
            if (c.glow()) c.glow(p, size * 0.6F, BRIGHT, alpha * 0.4F);
        }
    }

    /** A dark, jagged split in the ground (soft pass, normal blending, so it stays dark). */
    static void gash(Canvas c, Vec3 from, Vec3 to, int seed, float width, float alpha) {
        if (!c.soft() || alpha < 0.01F) return;
        Vec3 d = to.subtract(from), side = d.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 last = from;
        for (int i = 1; i <= 5; i++) {
            float u = i / 5F, kink = i == 5 ? 0 : (hash(seed, i) - 0.5F) * 0.35F * (float) d.length() / 2;
            Vec3 next = from.add(d.scale(u)).add(side.scale(kink));
            c.line(last, next, width * (1.2F - u * 0.7F), CLOT, alpha, alpha);
            last = next;
        }
    }

    /** A heartbeat ring across {@code axis} that jumps twice (lub-dub) as it spreads, crimson going to gold. */
    static void beat(Canvas c, Vec3 at, Vec3 axis, float radius, float t, float alpha) {
        if (alpha < 0.01F || t < 0) return;
        for (int i = 0; i < 2; i++) {
            float k = clamp((t - i * 3) / 15, 0, 1);
            if (k <= 0 || k >= 1) continue;
            float r = radius * (1 - (1 - k) * (1 - k));
            float[] col = mix(BRIGHT, LIFE, k);
            if (c.soft()) c.ring(at, axis, r, 0.16F, 0, TWO_PI, BLOOD, alpha * (1 - k) * 0.35F);
            if (c.glow()) {
                c.ring(at, axis, r, 0.07F, 0, TWO_PI, col, alpha * (1 - k) * 0.9F);
                c.ring(at, axis, r, 0.025F, 0, TWO_PI, CORE, alpha * (1 - k) * 0.6F);
            }
        }
    }

    /**
     * A heart-monitor trace across {@code right}, {@code width} long, scrolling with {@code phase}. {@code flat} from 0 (a
     * healthy beat) to 1 (a flatline) shrinks the spikes.
     */
    static void ecg(Canvas c, Vec3 center, Vec3 right, float width, float phase, float alpha, float flat) {
        if (alpha < 0.01F || !c.glow()) return;
        int n = 48;
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, beat = frac(u * 2 - phase);
            float spike = beat < 0.08F ? sin(beat / 0.08F * PI) * 0.3F : beat < 0.14F ? -sin((beat - 0.08F) / 0.06F * PI) * 0.12F : 0;
            pts[i] = center.add(right.scale((u - 0.5) * width)).add(0, spike * (1 - flat), 0);
        }
        float[] col = mix(BRIGHT, LIFE, 1 - flat);
        c.ribbon(pts, 0.035F, col, alpha, alpha);
        c.ribbon(pts, 0.012F, CORE, alpha * 0.8F, alpha * 0.8F);
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    private static final float[] BONE = rgb(0xEDE3D0);

    /** A point on a shell round {@code centre}, the same for every viewer. */
    private static Vec3 shellPoint(Vec3 centre, double radius, int seed, int i) {
        double a = hash(seed, i) * TWO_PI, y = hash(seed, i + 50) * 1.6 - .8;
        double r = Math.sqrt(Math.max(0, 1 - y * y * .6));
        return centre.add(Math.cos(a) * r * radius, y * radius * .7, Math.sin(a) * r * radius);
    }

    /**
     * What the older short {@code REGEN_*} effects draw now (the kind's ordinal in the seed's high bits), in blood that
     * moves the wrong way: drawn back into the body, flowing along a strand to a friend, pushed out of a wound; with a
     * heartbeat for every save and gold where life comes back.
     */
    static void fx(Canvas c, Active a, float t) {
        var kinds = com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.values();
        int ordinal = a.seed() >>> 16, seed = a.seed() & 0xFFFF;
        if (ordinal >= kinds.length) return;
        Vec3 o = a.origin(), to = a.target();
        float size = a.scale(), clock = c.tick() % 2400 + c.tickPartial();
        switch (kinds[ordinal]) {
            case REGENERATION -> {
                float alpha = fade(t, 12, 2, 6);
                Vec3 chest = o.add(0, 1.1, 0);
                for (int i = 0; i < (minimal() ? 2 : 4); i++) {
                    Vec3 from = shellPoint(chest, .9 * Math.max(.6, size), seed, i);
                    drops(c, from, chest, smooth(0, 10, t), 1, .06F, alpha, .1F);
                }
                if (c.glow()) c.glow(chest, .25F, LIFE, alpha * .35F);
            }
            case REGEN_MEND -> {
                // Blood rushes back in from all round, a gold seam closes up the body from the feet, bones click home.
                float alpha = fade(t, 24, 1, 8);
                Vec3 chest = o.add(0, 1.1, 0);
                int strands = minimal() ? 4 : 8;
                float pull = smooth(0, 9, t);
                for (int i = 0; i < strands; i++) {
                    Vec3 from = shellPoint(chest, 1.6, seed, i);
                    Vec3 head = from.lerp(chest, pull);
                    strand(c, from.lerp(chest, Math.max(0, pull - .45F)), head, clock * .4F + i, .045F, alpha * (1 - smooth(9, 13, t)), .15F);
                    drops(c, from, chest, pull, 1, .07F, alpha * (1 - smooth(9, 13, t)), .15F);
                }
                float rise = smooth(4, 16, t);
                if (c.glow() && t > 4) {
                    c.ring(o.add(0, .1 + 1.8 * rise, 0), UP, .5F - .1F * rise, .05F, 0, TWO_PI, LIFE, alpha * .8F * (1 - smooth(14, 20, t)));
                    c.ring(o.add(0, .1 + 1.8 * rise, 0), UP, .5F - .1F * rise, .015F, 0, TWO_PI, CORE, alpha * (1 - smooth(14, 20, t)));
                    for (int i = 0; i < 3; i++) {
                        float at = 5 + i * 3;
                        if (t > at && t < at + 3) c.glow(o.add((hash(seed, i + 9) - .5) * .5, .3 + 1.3 * hash(seed, i + 19), (hash(seed, i + 29) - .5) * .5),
                                .2F, BONE, alpha * (1 - (t - at) / 3));
                    }
                    c.glow(chest, .7F * (1 - smooth(9, 14, t)) * smooth(7, 9, t), BRIGHT, alpha * .7F);
                }
                beat(c, o.add(0, .06, 0), UP, .8F + Math.max(0, size) * .3F, t - 8, alpha);
            }
            case BLOOD_THREAD, REGEN_BOND -> {
                boolean drawnIn = kinds[ordinal] == com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.REGEN_BOND;
                float alpha = fade(t, 16, 1, 6), flow = smooth(0, 8, t);
                Vec3 from = drawnIn ? to : o, end = drawnIn ? o : to;
                strand(c, from, from.lerp(end, flow), clock * .4F, .05F + .03F * Math.min(2, size), alpha * .8F, .35F);
                drops(c, from, end, flow, minimal() ? 2 : 4, .07F, alpha, .35F);
                if (t > 6) {
                    if (c.glow()) c.glow(end, .45F * (1 - smooth(10, 16, t)), drawnIn ? BRIGHT : LIFE, alpha * .7F);
                    beat(c, end, UP, .45F, t - 6, alpha * .8F);
                }
            }
            case HEALING_AURA -> {
                float alpha = fade(t, 20, 2, 8), r = Math.max(1, size);
                beat(c, o.add(0, .08, 0), UP, r, t, alpha);
                if (c.glow()) {
                    c.ring(o.add(0, .12, 0), UP, r * .4F, .03F, 0, TWO_PI, LIFE, alpha * .6F);
                    for (int i = 0; i < (minimal() ? 4 : 10); i++) {
                        double ang = hash(seed, i) * TWO_PI, rr = Math.sqrt(hash(seed, i + 40)) * r;
                        float up = ((t * .05F) + hash(seed, i + 80)) % 1;
                        c.glow(o.add(Math.cos(ang) * rr, .2 + 1.6 * up, Math.sin(ang) * rr), .07F, LIFE, alpha * .7F * sin(up * PI));
                    }
                }
            }
            case REGEN_EJECT -> {
                Vec3 out = to.subtract(o);
                fan(c, o, out.lengthSqr() < 1e-4 ? UP : out.normalize().scale(.6), t, seed);
                if (c.glow() && t < 4) c.glow(o, .35F, CORE, 1 - t / 4);
            }
            case REGEN_RECKLESS -> {
                float alpha = fade(t, 12, .5F, 6);
                Vec3 axis = o.subtract(to);
                axis = axis.lengthSqr() < 1e-4 ? UP : axis.normalize();
                Vec3 side = (Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP).cross(axis).normalize(), up = side.cross(axis).normalize();
                if (c.soft()) for (int i = 0; i < 4; i++) {
                    double ang = i * Math.PI / 2 + hash(seed, i) * .6;
                    Vec3 d = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                    gash(c, o, o.add(d.scale(.35 + .2 * hash(seed, i + 4))), seed + i, .04F, alpha);
                }
                beat(c, o, axis, .45F, t, alpha * .8F);
                if (c.glow() && t < 3) c.glow(o, .5F, CORE, alpha * (1 - t / 3));
            }
            case REGEN_SECOND_LIFE -> {
                float alpha = fade(t, 30, 2, 10), h = Math.max(1, size), climb = smooth(0, 14, t);
                if (c.glow()) c.helix(o, h * climb, .55F, .45F, 2, clock * .05F, .03F, LIFE, alpha * .8F, 28);
                if (c.soft()) c.helix(o.add(0, .05, 0), h * climb, .5F, .4F, 2, clock * .05F + PI, .05F, BLOOD, alpha * .7F, 28);
                Vec3 chest = o.add(0, h * .6, 0);
                beat(c, chest, UP, .7F, t - 10, alpha);
                beat(c, chest, UP, .95F, t - 18, alpha * .8F);
                if (t > 12) ecg(c, o.add(0, h + .5, 0), (Math.abs(to.subtract(o).x) > 1e-3 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1)), .9F,
                        clock * .1F, alpha * smooth(12, 16, t), 1 - smooth(16, 22, t));
            }
            case REGEN_REVIVE -> {
                float alpha = fade(t, 30, .5F, 10);
                Vec3 chest = o.add(0, Math.max(.6, size * .6), 0);
                if (c.glow() && t < 6) { c.glow(chest, 1.4F * (1 - t / 6), BRIGHT, alpha); c.glow(chest, .6F * (1 - t / 6), CORE, alpha); }
                for (int i = 0; i < (minimal() ? 4 : 9); i++)
                    drops(c, shellPoint(chest, 2.2, seed, i), chest, smooth(0, 10, t), 1, .08F, alpha * (1 - smooth(10, 14, t)), .1F);
                for (int k = 0; k < 3; k++) beat(c, o.add(0, .08, 0), UP, 1.2F + k * 1.4F, t - k * 5, alpha * (1 - k * .2F));
            }
            case REGEN_SEVER -> {
                Vec3 out = to.subtract(o);
                fan(c, o, out.lengthSqr() < 1e-4 ? UP : out.normalize(), t, seed);
                if (c.glow() && t < 6) c.glow(o, .3F, BONE, 1 - t / 6);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ Last One Standing (the signature)

    /**
     * Claire, standing her ground: her heart beats out across the ground in crimson rings a little harder each second, a
     * ring of dried blood marks how far she is drawing them from, and fine cracks open and close over her body as the
     * wounds land and heal. Re-sent while it lasts; the seed's low bits count the seconds so far.
     */
    static void stand(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        float alpha = fade(t, a.piece().ticks, 2, 2), r = Math.max(2, a.scale());
        float clock = c.tick() % 2400 + c.tickPartial(), beatT = clock % 20;
        int second = a.seed() & 0xFF;
        float hard = Math.min(1, .4F + second * .12F);
        beat(c, feet.add(0, .06, 0), UP, 1.4F + 2.2F * hard, beatT, alpha * hard);
        if (c.soft()) c.ring(feet.add(0, .05, 0), UP, r, .18F, 0, TWO_PI, CLOT, alpha * .35F);
        if (c.glow()) c.ring(feet.add(0, .07, 0), UP, r, .03F, 0, TWO_PI, BRIGHT, alpha * .45F);
        float h = e != null ? e.getBbHeight() : 1.8F;
        if (c.soft()) for (int i = 0; i < 5; i++) {
            float open = sin((clock * .15F + hash(a.entity(), i) * 6.28F)) * .5F + .5F;
            double ang = hash(a.entity(), i + 10) * TWO_PI, y = .3 + h * .6 * hash(a.entity(), i + 20);
            Vec3 at = feet.add(Math.cos(ang) * .33, y, Math.sin(ang) * .33);
            gash(c, at, at.add(0, .25 * open, 0).add(Math.cos(ang) * .02, 0, Math.sin(ang) * .02), i, .025F, alpha * open);
        }
    }

    /** A foe drawn to her: a sagging cord of blood from its head to her chest, pulsing with her heart. */
    static void taunt(Canvas c, Active a, float t) {
        Entity foe = a.bound(c), her = c.level.getEntity(a.seed());
        if (foe == null || her == null) return;
        float alpha = fade(t, a.piece().ticks, 2, 2);
        float clock = c.tick() % 2400 + c.tickPartial();
        float beatK = Math.max(0, 1 - (clock % 20) / 4);
        Vec3 from = foe.getPosition(c.partial).add(0, foe.getBbHeight() * .85, 0);
        Vec3 chest = her.getPosition(c.partial).add(0, her.getBbHeight() * .62, 0);
        strand(c, from, chest, clock * .3F, .03F + .02F * beatK, alpha * .7F, .5F);
        if (c.glow()) c.glow(from, .14F + .1F * beatK, BRIGHT, alpha * .6F);
    }

    /** The banked wounds let go: a flash, one great lub-dub racing out over the ground, cracks and a ring of spray. */
    static void release(Canvas c, Active a, float t) {
        Vec3 feet = a.origin();
        float r = Math.max(2, a.scale()), life = a.piece().ticks, alpha = fade(t, life, .5F, 10);
        if (c.glow() && t < 5) { c.glow(feet.add(0, 1.1, 0), 2.2F * (1 - t / 5), BRIGHT, alpha); c.glow(feet.add(0, 1.1, 0), .9F * (1 - t / 5), CORE, alpha); }
        beat(c, feet.add(0, .06, 0), UP, r, t, alpha);
        float open = 1 - (float) Math.pow(1 - clamp(t / 7, 0, 1), 3);
        if (c.soft()) for (int i = 0; i < (minimal() ? 8 : 16); i++) {
            float ang = i * TWO_PI / 16 + hash(a.seed(), i) * .3F, reach = r * (.4F + .5F * hash(a.seed(), i + 30)) * open;
            Vec3 d = new Vec3(cos(ang), 0, sin(ang));
            gash(c, feet.add(0, .07, 0).add(d.scale(.4)), feet.add(0, .07, 0).add(d.scale(.4 + reach)), a.seed() + i, .07F, alpha * (1 - smooth(12, life, t)));
        }
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + .3F;
            fan(c, feet.add(0, 1, 0), new Vec3(cos(ang), .35, sin(ang)), t, a.seed() + i);
        }
    }

    // ------------------------------------------------------------------ The December 2026 actives

    /** Where a body's chest is drawn: the same height the server aims at ({@code PassItOn.chest}). */
    private static Vec3 chest(Entity e, float partial) { return e.getPosition(partial).add(0, e.getBbHeight() * .62, 0); }

    /** Her hand, as it is seen: the first-person hand from your own eyes, the body's otherwise. */
    private static Vec3 palm(Canvas c, Entity her, Vec3 fallback) {
        return her instanceof LivingEntity body ? ConjureArt.hand(c, body, true) : fallback;
    }

    /**
     * In Harm's Way ({@code regeneration/InHarmsWay}): the first sending draws her leap, a streak of blood thrown on an arc
     * from where she stood to where she lands, and a heartbeat ring as she comes down between them and the enemy. While it
     * lasts, a cord of blood runs from her chest to theirs, pulsing with her heart, a gold band round their chest says they
     * are covered, and a ring on the ground round them marks how far she may go ({@code InHarmsWay.REACH}, the scale). Out
     * of it, the cord goes thin and the ring burns bright. Re-sent every second; the newer sending takes its place.
     */
    static void cover(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.REGEN_COVER, a.start() + (long) t)) return;
        Entity friend = a.bound(c), her = c.level.getEntity(a.seed());
        boolean first = a.origin().distanceToSqr(a.target()) > .25;
        float life = a.piece().ticks, f = fade(t, life, first ? 0 : 2, 6), reach = Math.max(1, a.scale());
        float clock = c.tick() % 2400 + c.tickPartial(), pulse = Math.max(0, 1 - (clock % 20) / 4);
        if (first && t < 16) {
            // The leap: a streak of blood on an arc, its head bright, then the landing's lub-dub on the ground.
            float k = smooth(0, 6, t), gone = 1 - smooth(6, 14, t);
            arc(c, a.origin(), a.target(), .9F, Math.max(0, k - .4F), k, .07F, gone);
            if (c.glow() && k < 1) c.glow(arcPoint(a.origin(), a.target(), .9F, k), .25F, BRIGHT, .8F);
            beat(c, a.target().add(0, -.94, 0), UP, 1.4F, t - 6, gone);
        }
        if (friend == null) return;
        Vec3 feet = friend.getPosition(c.partial), heart = chest(friend, c.partial);
        boolean close = her != null && her.distanceTo(friend) <= reach;
        float hold = close ? 1 : .3F;
        if (her != null) strand(c, chest(her, c.partial), heart, clock * .3F, (.03F + .02F * pulse) * (close ? 1 : .5F), f * .75F * hold, .25F);
        if (c.glow()) {
            float r = Math.max(.45F, friend.getBbWidth() * .9F);
            c.ring(heart, UP, r, .04F + .02F * pulse, 0, TWO_PI, LIFE, f * .55F * hold);
            c.ring(heart, UP, r, .012F, 0, TWO_PI, CORE, f * .5F * hold);
            c.ring(feet.add(0, .07, 0), UP, reach, .03F, 0, TWO_PI, BRIGHT, f * (close ? .22F : .6F));
        }
        if (c.soft()) c.ring(feet.add(0, .05, 0), UP, reach, .14F, 0, TWO_PI, CLOT, f * .25F);
    }

    /**
     * A blow meant for a friend, taken (In Harm's Way): where it would have landed on them, a gold flash and a ring on the
     * plane facing her (it never lands); the wound torn out of them and drawn across in a cord of blood with beads running
     * ahead; then a gash opening across her chest, her heart answering, and the gash closing. Bigger for a bigger wound.
     */
    static void taken(Canvas c, Active a, float t) {
        Entity her = a.bound(c), friend = c.level.getEntity(a.seed());
        Vec3 from = friend != null ? chest(friend, c.partial) : a.origin(), to = her != null ? chest(her, c.partial) : a.target();
        float life = a.piece().ticks, f = fade(t, life, 0, 6), wound = clamp(a.scale() / 10, .3F, 2);
        Vec3 axis = to.subtract(from);
        axis = axis.lengthSqr() < 1e-4 ? UP : axis.normalize();
        // Spared: the blow's flash turns gold on them, a ring on its plane, a few beads thrown off toward her.
        if (t < 8) {
            float k = t / 8;
            if (c.glow()) { c.glow(from, .7F * (1 - k), CORE, f); c.ring(from, axis, .3F + .6F * k, .05F, 0, TWO_PI, LIFE, f * (1 - k)); }
        }
        float pull = smooth(0, 5, t), gone = 1 - smooth(5, 9, t);
        strand(c, from.lerp(to, Math.max(0, pull - .55F)), from.lerp(to, pull), t * .2F, .05F + .03F * wound, f * gone, .12F);
        drops(c, from, to, pull * .95F, minimal() ? 2 : 4, .06F, f * gone, .12F);
        if (t < 5) return;
        // Hers now: a gash across her chest that opens and closes, and her heart answering.
        Vec3 across = axis.cross(UP);
        across = across.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : across.normalize();
        float open = smooth(5, 7, t) * (1 - smooth(9, life, t)) * (.18F + .1F * wound);
        if (open > .01F) gash(c, to.subtract(across.scale(open)).add(0, .05, 0), to.add(across.scale(open)).add(0, -.05, 0), a.seed(), .045F, f);
        beat(c, to, UP, .6F + .35F * wound, t - 5, f);
        if (c.glow() && t < 9) c.glow(to, .4F * (1 - (t - 5) / 4), BRIGHT, f);
    }

    /**
     * No Holding Back ({@code regeneration/NoHoldingBack}): the haymaker drawn from her fist to the struck face as a hot
     * streak, arriving when the pose's fist does ({@code RegenMotion.ARRIVED}); then the face answers: a white flash, a
     * heartbeat ring on its plane, cracks run out across it and a fan of blood thrown out the far side. Her arm pays: chips
     * of bone burst back from the fist and fall.
     */
    static void shatter(Canvas c, Active a, float t) {
        Entity her = c.level.getEntity(a.seed());
        Vec3 fist = palm(c, her, a.origin()), face = a.target();
        Vec3 drive = face.subtract(a.origin());
        drive = drive.lengthSqr() < 1e-4 ? UP : drive.normalize();
        float arrive = com.jayptucker.heroesevolved.regeneration.RegenMotion.ARRIVED, size = Math.max(.8F, a.scale());
        int seed = a.seed() * 31 + 7;
        if (t < arrive + 2) {
            float k = clamp(t / arrive, 0, 1), tail = Math.max(0, k - .5F);
            if (c.glow()) {
                c.line(fist.lerp(face, tail), fist.lerp(face, k), .09F, BRIGHT, .2F, .9F);
                c.line(fist.lerp(face, tail), fist.lerp(face, k), .03F, CORE, .2F, .9F);
            }
        }
        float age = t - arrive;
        if (age < 0) return;
        float f = fade(age, a.piece().ticks - arrive, 0, 10);
        if (c.glow() && age < 4) { c.glow(face, 1.1F * (1 - age / 4), BRIGHT, f); c.glow(face, .5F * (1 - age / 4), CORE, f); }
        beat(c, face, drive, .7F + .25F * size, age, f);
        Vec3 side = Math.abs(drive.y) > .9 ? new Vec3(1, 0, 0) : drive.cross(UP).normalize(), up = side.cross(drive).normalize();
        float open = 1 - (float) Math.pow(1 - clamp(age / 4, 0, 1), 3);
        for (int i = 0; i < 6; i++) {
            double ang = i * TWO_PI / 6 + hash(seed, i) * .7;
            Vec3 d = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            gash(c, face, face.add(d.scale((.25 + .35 * hash(seed, i + 6)) * size * open)), seed + i, .05F, f);
        }
        fan(c, face, drive.scale(2.5), age, seed);
        // Her arm: bone thrown back from the fist, tumbling down.
        if (c.soft() && age < 14) for (int i = 0; i < (minimal() ? 3 : 6); i++) {
            Vec3 out = drive.scale(-.6).add(side.scale(hash(seed, i + 20) - .5)).add(up.scale(hash(seed, i + 30) * .8)).normalize();
            Vec3 p = fist.add(out.scale(age * .09)).add(0, -.012 * age * age, 0);
            c.shard(p, p.add(out.scale(.1)), .025F, 3, age * .8F + i, BONE, f * (1 - age / 14));
        }
        if (c.glow() && age < 5) c.glow(fist, .3F * (1 - age / 5), BONE, f);
    }

    /**
     * One run of Pass It On ({@code regeneration/PassItOn}). The plan first: a faint gold thread along the whole arc. Then
     * the blood: a cord thrown from her hand (the first run) or the last friend's chest along a low arc, its head hot,
     * arriving in exactly the run's travel (the scale) as the server heals them; then a heartbeat ring and a flash of gold on
     * them. The last run comes home to her and lands red and gold: her Regrowth.
     */
    static void pass(Canvas c, Active a, float t) {
        int herId = a.seed() >> 3, hop = a.seed() & 7;
        Entity her = c.level.getEntity(herId), to = a.bound(c);
        Vec3 from = hop == 0 ? palm(c, her, a.origin()) : a.origin(), end = to != null ? chest(to, c.partial) : a.target();
        boolean home = to != null && to.getId() == herId;
        float travel = Math.max(1, a.scale()), life = a.piece().ticks, f = fade(t, life, 0, 8);
        float lift = (float) Math.min(1.6, .25 + .06 * from.distanceTo(end));
        float u = clamp(t / travel, 0, 1), k = 1 - (1 - u) * (1 - u);
        if (c.glow() && u < 1) arcLine(c, from, end, lift, k, 1, .012F, LIFE, .35F * smooth(0, 2, t));
        float gone = 1 - smooth(travel, travel + 6, t);
        arc(c, from, end, lift, Math.max(0, k - .35F), k, .06F, f * gone);
        Vec3 head = arcPoint(from, end, lift, k);
        if (c.glow() && u < 1) { c.glow(head, .22F, BRIGHT, f); c.glow(head, .1F, CORE, f); }
        if (t < travel) return;
        float age = t - travel;
        beat(c, end, UP, home ? .8F : 1.1F, age, f);
        if (c.glow() && age < 6) c.glow(end, (home ? .5F : .8F) * (1 - age / 6), home ? BRIGHT : LIFE, f);
        if (c.glow() && home && age < 6) c.glow(end, .3F * (1 - age / 6), LIFE, f);
    }

    /** A point on a low arc from {@code from} to {@code to}, raised {@code lift} at its middle. */
    private static Vec3 arcPoint(Vec3 from, Vec3 to, float lift, float u) {
        return from.lerp(to, u).add(0, lift * 4 * u * (1 - u), 0);
    }

    /** A length of blood along that arc, from {@code u0} to {@code u1}, with its wet line glowing. */
    private static void arc(Canvas c, Vec3 from, Vec3 to, float lift, float u0, float u1, float width, float alpha) {
        if (alpha < .01F || u1 - u0 < 1e-3F) return;
        if (c.soft()) arcLine(c, from, to, lift, u0, u1, width, BLOOD, alpha * .85F);
        if (c.glow()) arcLine(c, from, to, lift, u0, u1, width * .3F, BRIGHT, alpha * .6F);
    }

    private static void arcLine(Canvas c, Vec3 from, Vec3 to, float lift, float u0, float u1, float width, float[] col, float alpha) {
        int n = 16;
        Vec3[] pts = new Vec3[n + 1];
        float[] w = new float[n + 1], al = new float[n + 1];
        Vec3 eye = c.camera();
        for (int i = 0; i <= n; i++) {
            float u = u0 + (u1 - u0) * i / n;
            pts[i] = arcPoint(from, to, lift, u);
            // The tail thins out behind the head, and nothing fills the screen as it passes the camera.
            float near = (float) clamp((pts[i].distanceTo(eye) - .8) / 1.6, 0, 1);
            w[i] = width * (.35F + .65F * i / n);
            al[i] = alpha * near * (.3F + .7F * i / n);
        }
        c.ribbon(pts, w, col, al);
    }

    // ------------------------------------------------------------------
    // Ultimates (regeneration/RegenUltimates)
    // ------------------------------------------------------------------

    /**
     * Can't Stop Me ({@code RegenUltimates.CantStopMe}): the gash the foe opens across her chest, closing from the edges
     * in over the rest of it; a heartbeat ring and a flash of life-gold at every blow she lands (a wound closing); blood
     * thrown out of the foe at each; a smear of it as she lifts the foe; and the slam's ring of blood and bone.
     */
    static void brawl(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity her = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 facing = a.facing();
        float h = Math.max(.8F, a.scale());
        int seed = a.seed() * 13 + 3;
        int walk = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.WALK,
                first = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.FIRST,
                every = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.EVERY,
                blows = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.BLOWS,
                slam = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.SLAM,
                closed = com.jayptucker.heroesevolved.regeneration.RegenUltimates.CantStopMe.CLOSED;
        if (her != null && t >= walk) {
            // The gash across her chest, closing from both ends toward the middle as the fight goes on.
            Vec3 chest = her.getPosition(c.partial).add(0, 1.3, 0).add(facing.scale(.22));
            Vec3 across = UltArt.side(facing).scale(.32);
            float open = 1 - smooth(walk + 4, closed, t);
            if (open > .02F) gash(c, chest.subtract(across.scale(open)), chest.add(across.scale(open)).add(0, -.18 * open, 0), seed, .06F, 1);
            if (t < walk + 10) drops(c, chest, chest.add(facing.scale(.6)).add(0, -1.2, 0), (t - walk) / 10F, 5, .05F, 1 - smooth(walk + 4, walk + 10, t), .1F);
            if (t >= closed && t < closed + 14) {
                float k = smooth(closed, closed + 14, t);
                if (c.glow()) c.glow(chest, .8F * (1 - k), LIFE, 1 - k);
                beat(c, chest, facing, 1.4F, t - closed, 1);
            }
        }
        Vec3 foeChest = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .6, 0) : a.target().add(0, h * .6, 0);
        for (int i = 0; i < blows; i++) {
            float at = first + i * every, age = t - at;
            if (age < 0 || age > 14) continue;
            float f = 1 - smooth(2, 14, age);
            fan(c, foeChest, facing, age, seed + i * 7);
            if (her != null) {
                Vec3 heart = her.getPosition(c.partial).add(0, 1.25, 0);
                beat(c, heart, UP, .9F, age, f);
                if (c.glow()) c.glow(heart, .45F * (1 - smooth(0, 6, age)), LIFE, f);
            }
        }
        if (t >= slam) {
            float age = t - slam, f = fade(age, a.piece().ticks - slam, 0, 14);
            Vec3 floor = (foe != null ? foe.getPosition(c.partial) : a.target()).add(0, .05, 0);
            beat(c, floor, UP, 4.5F, age, f);
            for (int i = 0; i < 8; i++) {
                float ang = i * TWO_PI / 8 + hash(seed, i);
                gash(c, floor, floor.add(Math.cos(ang) * (1.2 + 1.6 * smooth(0, 6, age)), 0, Math.sin(ang) * (1.2 + 1.6 * smooth(0, 6, age))), seed + i, .05F, f * .8F);
                fan(c, floor.add(0, .3, 0), new Vec3(Math.cos(ang), .5, Math.sin(ang)), age, seed + 40 + i);
            }
            if (c.soft() && age < 10) for (int i = 0; i < 5; i++) {
                float ang = i * TWO_PI / 5 + hash(seed, i + 60);
                Vec3 p = floor.add(Math.cos(ang) * age * .2, .2 + age * .12 - .015 * age * age, Math.sin(ang) * age * .2);
                c.shard(p, p.add(Math.cos(ang) * .2, .15, Math.sin(ang) * .2), .05F, 3, ang + age, BONE, f);
            }
        }
    }

    /**
     * Unkillable, one second (re-sent each second; the second in the seed, -1 the burst): her veins lit gold under the
     * skin, a heartbeat ring every second, blood beading and drawn back in; the burst is a ring of blood thrown out.
     */
    static void undying(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        if (second < 0) {
            float f = 1 - smooth(4, a.piece().ticks, t);
            beat(c, feet.add(0, .06, 0), UP, 6, t, 1);
            for (int i = 0; i < 12; i++) {
                float ang = i * TWO_PI / 12;
                Vec3 dir = new Vec3(Math.cos(ang), .35, Math.sin(ang));
                drops(c, feet.add(0, 1.2, 0), feet.add(dir.scale(5)), smooth(0, 14, t) * .9F, 3, .07F, f, 1.2F);
            }
            return;
        }
        boolean last = second >= com.jayptucker.heroesevolved.regeneration.RegenUltimates.Unkillable.TICKS / 20 - 1;
        float f = Math.clamp(t / 2 + (second > 0 ? .5F : 0), 0, 1) * (last ? 1 - smooth(10, 22, t) : Math.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        Vec3 heart = feet.add(0, 1.25, 0);
        beat(c, heart, UP, 1.6F, t, f);
        if (c.glow()) {
            c.glow(heart, .35F + .1F * net.minecraft.util.Mth.sin(t * .6F), LIFE, f * .6F);
            for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + second * .3F;
                Vec3 tip = feet.add(Math.cos(ang) * .3, .3 + i * .22, Math.sin(ang) * .3);
                c.line(heart, tip, .02F, LIFE, f * .6F, f * .2F);
            }
        }
        if (second == 0) beat(c, feet.add(0, .06, 0), UP, 3, t, 1);
    }

    /**
     * Lifeblood to one friend (bound to them; her id in the seed): a strand of blood from her open palm to them with
     * beads running along it, a heartbeat ring on them as it arrives.
     */
    static void lifeblood(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        net.minecraft.world.entity.Entity friend = a.bound(c), her = a.seed() >= 0 ? c.level.getEntity(a.seed()) : null;
        float h = Math.max(.6F, a.scale()), life = a.piece().ticks, f = fade(t, life, 2, 12);
        Vec3 to = friend != null ? friend.getPosition(c.partial).add(0, h * .6, 0) : a.target().add(0, 1, 0);
        Vec3 from = her != null ? UltArt.hand(her, c.partial, 1, .55) : a.origin().add(0, 1.3, 0);
        float reach = smooth(0, 10, t);
        strand(c, from, from.lerp(to, reach), t * .05F, .05F, f, .35F);
        drops(c, from, to, t * .04F, 4, .06F, f * reach, .35F);
        if (t >= 10) beat(c, to, UP, 1.3F, t - 10, f);
    }

    /** A friend held at their last heart by Lifeblood: a gold flash, a heartbeat and the ECG coming back. */
    static void saved(Canvas c, Active a, float t) {
        net.minecraft.world.entity.Entity friend = a.bound(c);
        Vec3 feet = friend != null ? friend.getPosition(c.partial) : a.origin();
        float h = Math.max(.6F, a.scale()), f = fade(t, a.piece().ticks, 0, 10);
        Vec3 chest = feet.add(0, h * .6, 0);
        if (c.glow()) c.glow(chest, 1.2F * (1 - smooth(0, 8, t)), LIFE, f);
        beat(c, chest, UP, 2, t, f);
        Vec3 view = c.camera().subtract(chest).multiply(1, 0, 1);
        Vec3 right = view.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-view.z, 0, view.x).normalize();
        ecg(c, chest.add(0, h * .6, 0), right, 1.2F, t * .08F, f, 1 - smooth(0, 14, t));
    }

    // ------------------------------------------------------------------
    // Combos (combat/PowerCombos)
    // ------------------------------------------------------------------

    private static final float[] SCORCH = rgb(0xFF8A3A);

    /**
     * Ground Zero, the regenerator's half: a heartbeat as they seize the foe, a strand of blood from their chest to it while
     * they hold on, and a heart monitor over their head racing as the heat climbs. In the blast they burn: cracks of fire
     * all over the body and the monitor flat. Then the heart starts again, two beats and the trace jumping back, and a band
     * of gold life climbs the body from the feet, closing the cracks behind it. Origin the ground under the foe, target the
     * regenerator's start, scale the foe's height, seed its id; the beats are GroundZero's.
     */
    static void zeroBody(Canvas c, Active a, float t) {
        Entity body = a.bound(c);
        if (body == null) return;
        int grab = GroundZero.GRAB, critical = GroundZero.CRITICAL, land = GroundZero.LAND, beatAt = GroundZero.BEAT,
                mended = GroundZero.MENDED, seed = a.seed() * 37 + 1;
        float f = fade(t, a.piece().ticks, 1, 6), tall = Math.max(.6F, a.scale());
        Vec3 feet = body.getPosition(c.partial), chest = feet.add(0, 1.1, 0), core = GroundZero.core(a.origin(), tall);
        Vec3 toFoe = core.subtract(chest).multiply(1, 0, 1);
        toFoe = toFoe.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : toFoe.normalize();
        // The monitor faces the camera, so it is never seen edge-on.
        Vec3 view = feet.subtract(c.camera()).multiply(1, 0, 1);
        Vec3 right = (view.lengthSqr() < 1e-4 ? toFoe : view.normalize()).cross(UP).normalize();
        // The grip: a heartbeat toward the foe as they seize it, and a strand of blood holding on.
        if (t >= grab && t < land) {
            beat(c, chest, toFoe, .5F, t - grab, f * .8F);
            strand(c, chest, core, t * .3F, .06F, .55F * f, .1F);
        }
        // The monitor over the head: racing as the heat climbs, flat in the blast, back with the heart.
        float heat = smooth(grab, land, t);
        float flat = t < land ? 0 : t < beatAt ? 1 : 1 - smooth(beatAt, beatAt + 5, t);
        float phase = t < land ? t * (.05F + .1F * heat) : t * .05F;
        ecg(c, feet.add(0, 2.4, 0), right, 1.2F, phase, f * .85F * smooth(grab - 3, grab, t), flat);
        // The burn: cracks of fire over the body, from critical until the gold band closes them.
        if (t >= critical && c.glow()) {
            float burn = smooth(critical, land, t), band = smooth(beatAt, mended, t) * 2.0F;
            int n = minimal() ? 8 : 20;
            for (int i = 0; i < n; i++) {
                float y = .1F + hash(seed, i) * 1.75F;
                if (y < band) continue;
                float ang = hash(seed, i + 40) * TWO_PI, len = .16F + .2F * hash(seed, i + 80), flick = .7F + .3F * sin(t * 1.7F + i);
                Vec3 p = feet.add(cos(ang) * .3, y, sin(ang) * .3);
                Vec3 q = p.add(cos(ang + 1.6F) * len * .5, (hash(seed, i + 120) - .5F) * len, sin(ang + 1.6F) * len * .5);
                c.line(p, q, .05F, SCORCH, flick * burn * f, flick * burn * f * .5F);
            }
            if (t >= land && t < land + 6) c.glow(chest, 1.4F, SCORCH, .6F * (1 - (t - land) / 6));
            // Gold life climbing the body.
            if (band > 0 && band < 2) {
                Vec3 at = feet.add(0, band, 0);
                c.ring(at, UP, .45F, .06F, 0, TWO_PI, LIFE, .8F * f);
                c.glow(at, .5F, LIFE, .4F * f);
            }
        }
        // The heart starting again: two beats from the chest, and a glow as they stand mended.
        if (t >= beatAt) beat(c, chest, UP, .8F, t - beatAt, f);
        if (t >= mended && t < mended + 5 && c.glow()) c.glow(chest, 1F, LIFE, .5F * (1 - (t - mended) / 5));
    }
}
