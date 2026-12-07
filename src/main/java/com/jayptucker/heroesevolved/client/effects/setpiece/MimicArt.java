package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicSkills;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Empathic Mimicry: a heartbeat made visible. Gold threads draw tight between the empath and someone with a power,
 * a pulse runs down them in a heartbeat's rhythm, and what is taken blooms at the empath's chest in that power's own
 * colour. Palette: {@code E8C27A} thread, {@code FFF6E0} core, {@code 6B4422} the soft halo, plus the colour of whatever
 * is involved: a borrowed power's tint ({@code MimicColors}), or a lifted effect's own colour (Calm, Absorb Pain).
 */
final class MimicArt {
    private static final float[] THREAD = rgb(0xE8C27A), CORE = rgb(0xFFF6E0), HALO = rgb(0x6B4422);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private MimicArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity mimic = a.bound(c);
        Vec3 chest = mimic == null ? a.target() : mimic.getPosition(c.partial).add(0, mimic.getBbHeight() * .62, 0);
        float clock = c.time();
        switch (a.piece()) {
            case MIMIC_ATTUNE -> attune(c, a, t, chest, clock);
            case MIMIC_IMPRINT -> imprint(c, a, t, chest);
            case MIMIC_SHIFT -> shift(c, a, t, chest);
            default -> { }
        }
    }

    /** Three strands, sagging less as the attunement builds, with a heartbeat running from them to you. */
    private static void attune(Canvas c, Active a, float t, Vec3 chest, float clock) {
        int index = (int) floor(a.scale());
        float progress = a.scale() - index;
        float alpha = fade(t, a.piece().ticks, 2, 2) * (.45F + .55F * progress);
        float[] tint = rgb(MimicColors.color(index));
        Vec3 from = a.origin();
        int strands = minimal() ? 1 : 3;
        for (int s = 0; s < strands; s++) {
            Vec3[] points = strand(from, chest, (1 - progress) * .55F + .06F, s * TWO_PI / 3 + clock * .05F, .07F * (1 - progress));
            thread(c, points, .035F + .03F * progress, alpha * (s == 0 ? 1 : .55F));
        }
        // Lub-dub: two beats a second, each a bead of light travelling from them to you.
        float beat = (clock % 20) / 20F;
        for (float start : new float[]{0, .18F}) {
            float u = (beat - start) / .55F;
            if (u < 0 || u > 1) continue;
            Vec3 bead = from.lerp(chest, u).subtract(0, sin(PI * u) * ((1 - progress) * .55F + .06F), 0);
            if (c.glow()) {
                c.glow(bead, .22F + .1F * progress, tint, alpha * .8F);
                c.glow(bead, .08F, CORE, alpha);
            }
        }
        // A glimpse of their power: a small ring in its colour round their chest.
        ring(c, from, UP, .38F + .08F * sin(clock * .3F), .035F, tint, alpha * .8F);
    }

    /** The thread snaps straight, a pulse rushes to you, and their colour blooms out of your chest. */
    private static void imprint(Canvas c, Active a, float t, Vec3 chest) {
        boolean touched = a.scale() >= 32;
        int index = (int) floor(touched ? a.scale() - 32 : a.scale());
        float[] tint = rgb(MimicColors.color(index));
        // The server adds a half for the quiet take (MimicVisuals.SUBTLE); gifted mimics send .99 and keep the bloom.
        float fraction = a.scale() - (float) floor(a.scale());
        if (fraction > .4F && fraction < .6F) { glow(c, a, t, chest, tint, touched); return; }
        float life = a.piece().ticks;
        Vec3 from = a.origin();
        float rush = smooth(0, 4, t);
        float threadAlpha = 1 - smooth(4, 12, t);
        if (threadAlpha > .01F) {
            Vec3[] line = new Vec3[9];
            for (int i = 0; i < line.length; i++) line[i] = from.lerp(chest, i / 8.0);
            thread(c, line, .05F, threadAlpha);
            Vec3 front = from.lerp(chest, rush);
            if (c.glow()) {
                c.glow(front, .45F, tint, threadAlpha);
                c.glow(front, .14F, CORE, threadAlpha);
            }
        }
        if (t >= 3) {
            float bloom = smooth(3, 16, t), alpha = 1 - smooth(10, life, t);
            ring(c, chest, UP, .3F + 1.6F * bloom, .06F, tint, alpha);
            ring(c, chest.subtract(0, .45, 0), UP, .2F + 1.1F * smooth(5, 18, t), .045F, THREAD, alpha * .7F);
            if (!minimal()) {
                Vec3 facing = chest.subtract(from).multiply(1, 0, 1);
                Vec3 axis = facing.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : facing.normalize().cross(UP);
                ring(c, chest, axis, .25F + .9F * bloom, .04F, tint, alpha * .6F);
            }
            if (c.glow()) c.glow(chest, .9F * (1 - bloom) + .25F, tint, alpha * .8F);
        }
        // A touch leaves a handprint of light where the palm met them.
        if (touched) {
            float print = fade(t, 18, 1, 10);
            Vec3 normal = chest.subtract(from);
            normal = normal.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : normal.normalize();
            Vec3 palm = from.add(normal.scale(.32));
            if (c.glow()) {
                c.disc(palm, normal, .13F, tint, .9F * print, .2F * print);
                for (int f = 0; f < 5; f++) {
                    float angle = -.9F + f * .45F + (f == 0 ? -.35F : 0);
                    c.spoke(palm, normal, angle + HALF_PI, .14F, f == 0 ? .25F : .31F, .035F, CORE, print);
                }
                c.glow(palm, .35F, tint, .7F * print);
            }
        }
    }

    /**
     * The quiet take: a faint thread, then a soft gold glow round the empath. A thin gold ring rises from the waist to
     * the shoulders, and only a small ring of the power's colour shows at the heart.
     */
    private static void glow(Canvas c, Active a, float t, Vec3 chest, float[] tint, boolean touched) {
        float life = a.piece().ticks;
        Vec3 from = a.origin();
        float threadAlpha = .45F * (1 - smooth(3, 9, t));
        if (threadAlpha > .01F && !minimal()) {
            Vec3[] line = new Vec3[9];
            for (int i = 0; i < line.length; i++) line[i] = from.lerp(chest, i / 8.0);
            thread(c, line, .025F, threadAlpha);
            if (c.glow()) c.glow(from.lerp(chest, smooth(0, 4, t)), .16F, THREAD, threadAlpha);
        }
        float alpha = fade(t - 2, life - 2, 5, 12);
        if (alpha <= .01F) return;
        float rise = smooth(2, life - 4, t);
        if (c.glow()) {
            // A gold aura down the body: waist, heart and head, the heart brightest.
            c.glow(chest.add(0, -.5, 0), .55F, THREAD, .4F * alpha);
            c.glow(chest, .7F + .25F * rise, THREAD, .65F * alpha);
            c.glow(chest.add(0, .45, 0), .45F, THREAD, .35F * alpha);
            c.glow(chest, .2F, CORE, .5F * alpha);
        }
        ring(c, chest.add(0, -.55 + .75 * rise, 0), UP, .45F, .03F, THREAD, .75F * alpha);
        ring(c, chest, UP, .16F + .18F * rise, .018F, tint, .4F * alpha);
        // A touch still leaves its handprint, faint.
        if (touched && c.glow()) {
            float print = .6F * fade(t, 18, 1, 10);
            Vec3 normal = chest.subtract(from);
            normal = normal.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : normal.normalize();
            Vec3 palm = from.add(normal.scale(.32));
            c.disc(palm, normal, .12F, THREAD, .8F * print, .2F * print);
            c.glow(palm, .28F, THREAD, .6F * print);
        }
    }

    /** Switching: the gold of the empath drawn in to the heart, then the chosen power's colour opening out. */
    private static void shift(Canvas c, Active a, float t, Vec3 chest) {
        float[] tint = rgb(MimicColors.color((int) floor(a.scale())));
        float in = smooth(0, 6, t), out = smooth(6, 16, t);
        if (t < 7) ring(c, chest, UP, 1.2F - 1.05F * in, .05F, THREAD, 1 - smooth(5, 7, t));
        if (t >= 5) {
            float alpha = fade(t - 5, a.piece().ticks - 5, 1, 6);
            ring(c, chest, UP, .15F + 1.25F * out, .055F, tint, alpha);
            ring(c, chest.add(0, .35, 0), UP, .1F + .8F * out, .035F, tint, alpha * .6F);
            if (c.glow()) c.glow(chest, .55F * (1 - out) + .15F, tint, alpha);
        }
    }

    private static Vec3[] strand(Vec3 from, Vec3 to, float sag, float phase, float twist) {
        Vec3 axis = to.subtract(from);
        Vec3 side = axis.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : axis.normalize().cross(UP);
        if (side.lengthSqr() < 1.0E-4) side = new Vec3(1, 0, 0); else side = side.normalize();
        Vec3[] points = new Vec3[17];
        for (int i = 0; i < points.length; i++) {
            float u = i / 16F, edge = sin(PI * u);
            points[i] = from.lerp(to, u).subtract(0, sag * edge, 0).add(side.scale(sin(phase + u * TWO_PI) * twist * edge));
        }
        return points;
    }

    /**
     * A thread in three layers. It fades out only where it passes close to the camera: a thread running past a
     * front-view camera, or ending at your own chest in first person, would otherwise fill the screen.
     */
    private static void thread(Canvas c, Vec3[] points, float width, float alpha) {
        if (alpha < .01F) return;
        Vec3 eye = c.camera();
        float[] near = new float[points.length];
        for (int i = 0; i < points.length; i++)
            near[i] = alpha * (float) Math.clamp((points[i].distanceTo(eye) - .8) / 1.8, 0, 1);
        if (c.soft()) c.ribbon(points, widths(points.length, width * 3.2F), HALO, scaled(near, .35F));
        if (c.glow()) {
            c.ribbon(points, widths(points.length, width * 1.6F), THREAD, scaled(near, .55F));
            c.ribbon(points, widths(points.length, width * .45F), CORE, scaled(near, .95F));
        }
    }

    /** Where the {@code i}th of {@code n} voices of a Chorus circles, {@code clock} ticks in. */
    private static Vec3 voiceAt(Vec3 chest, int i, int n, float clock) {
        float ang = clock * .06F + i * TWO_PI / Math.max(1, n);
        return chest.add(cos(ang) * .95, .25 + sin(clock * .11F + i * 1.7F) * .12, sin(ang) * .95);
    }

    /**
     * Chorus ({@code mimicry/Chorus}): a ring of voices circling the empath, one per remembered power in its own colour,
     * each a turning ring round a bright bead on a gold thread back to his chest, with a slow halo binding them. The
     * voices are packed in the seed (five bits each, the count from bit 27). Bound to him; re-sent each second.
     */
    static void chorus(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, java.util.Set.of(com.jayptucker.heroesevolved.styles.Piece.MIMIC_CHORUS), c.level.getGameTime())) return;
        Entity mimic = a.bound(c);
        if (mimic == null) return;
        int packed = a.seed(), n = Math.min(5, packed >>> 27 & 7);
        float life = a.piece().ticks, f = Math.clamp(t / 4 + (a.scale() > 0 && t > 0 ? .5F : 0), 0, 1) * Math.clamp((life - t) / 2 + .3F, 0, 1);
        float clock = c.time();
        Vec3 chest = mimic.getPosition(c.partial).add(0, mimic.getBbHeight() * .62, 0);
        ring(c, chest.add(0, .25, 0), UP, .95F, .02F, THREAD, f * .45F);
        for (int i = 0; i < n; i++) {
            int index = packed >>> (i * 5) & 31;
            float[] tint = rgb(MimicColors.color(index));
            Vec3 at = voiceAt(chest, i, n, clock);
            Vec3 axis = at.subtract(chest).normalize();
            ring(c, at, axis, .16F + .03F * sin(clock * .3F + i), .025F, tint, f);
            if (c.glow()) {
                c.glow(at, .28F, tint, f * .55F);
                c.glow(at, .09F, CORE, f);
            }
            thread(c, new Vec3[] {chest, chest.lerp(at, .5).add(0, -.12, 0), at}, .012F, f * .5F);
        }
    }

    /** One voice of a Chorus speaking: a bolt in its power's colour from the chest to the foe, a bloom where it lands. */
    static void voice(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float[] tint = rgb(MimicColors.color((int) floor(a.scale())));
        float life = a.piece().ticks, f = fade(t, life, .5F, 6), k = smooth(0, 3, t);
        Vec3 head = from.lerp(to, k);
        if (c.glow()) {
            c.bolt(from.lerp(to, Math.max(0, k - .6F)), head, a.seed() * 13 + 1, .22F, .07F, tint, f * .8F);
            c.bolt(from.lerp(to, Math.max(0, k - .6F)), head, a.seed() * 13 + 1, .22F, .025F, CORE, f);
            c.glow(head, .3F, tint, f * .7F);
            if (t >= 3) {
                float b = smooth(3, 10, t);
                c.glow(to, .4F + .6F * b, tint, f * (1 - b));
            }
        }
        if (t >= 3) ring(c, to, to.subtract(from).normalize(), .2F + .8F * smooth(3, 10, t), .04F, tint, f * (1 - smooth(3, 10, t)));
    }

    // ------------------------------------------------------------------
    // The empath's own skills (mimicry/MimicSkills)
    // ------------------------------------------------------------------

    /**
     * Empathic Mimicry's own skills, each a thread from the hand or the heart and a bloom in the colour of the power
     * involved: Borrowed Strike's whip, Empathic Surge's heartbeat and threads, Calm's settling ring and lifted motes,
     * Absorb Pain's beads running into the heart, Sense Powers' heartbeat racing out and the people it finds, and
     * Overcharge's rings closing on the hands.
     */
    static void skill(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity bound = a.bound(c);
        switch (a.piece()) {
            case MIMIC_LASH -> lash(c, a, t, bound);
            case MIMIC_SURGE -> surge(c, a, t, bound);
            case MIMIC_CALM -> calm(c, a, t, bound);
            case MIMIC_ABSORB -> absorb(c, a, t, bound);
            case MIMIC_SENSE -> sense(c, a, t, bound);
            case MIMIC_OVERCHARGE -> overcharge(c, a, t, bound);
            default -> { }
        }
    }

    private static boolean link(Active a) { return a.seed() >= 0 && (a.seed() & MimicSkills.LINK) != 0; }

    private static Vec3 heart(Canvas c, Entity e, Vec3 fallback) { return e instanceof LivingEntity l ? MimicGeometry.heart(l, c.partial) : fallback; }

    private static Vec3 feet(Canvas c, Entity e, Vec3 fallback) { return e != null ? e.getPosition(c.partial) : fallback; }

    /** Dims a shape at {@code at} as it nears the camera, so the empath's own hands and heart never fill their view. */
    private static float near(Canvas c, Vec3 at) { return (float) Math.clamp((at.distanceTo(c.camera()) - .6) / 1.2, 0, 1); }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, float u) { return a.lerp(b, u).lerp(b.lerp(c, u), u); }

    /**
     * Borrowed Strike: the thread is whipped out of the open lead hand, a wave rolling along it as it flies, and pulls
     * straight as it lands; the foe blooms in the channelled power's colour (the empath's gold with none), a ring on the
     * plane of the blow and chips thrown back off it.
     */
    private static void lash(Canvas c, Active a, float t, Entity mimic) {
        float[] tint = rgb(MimicColors.color((int) floor(a.scale())));
        Vec3 hand = mimic instanceof LivingEntity l ? MimicGeometry.hand(l, c.partial, true, 1) : a.origin();
        Entity foe = c.level == null ? null : c.level.getEntity(a.seed());
        Vec3 to = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .55, 0) : a.target();
        float life = a.piece().ticks, reach = smooth(0, 2.5F, t), alpha = 1 - smooth(6, 14, t);
        Vec3 d = to.subtract(hand);
        Vec3 dir = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
        Vec3 side = dir.cross(UP);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        int n = minimal() ? 10 : 20;
        Vec3[] p = new Vec3[n + 1];
        float settle = 1 - smooth(1.5F, 5, t);
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, along = u * reach;
            // A whip's wave rolls out along the thread and dies as it pulls straight.
            float wave = sin(along * PI * 3 - t * 1.6F) * .35F * settle * sin(PI * u);
            p[i] = hand.add(d.scale(along)).add(side.scale(wave)).add(up.scale(wave * .4F));
        }
        thread(c, p, .045F, alpha);
        if (c.glow()) {
            if (t < 3) {
                c.glow(p[n], .3F, tint, alpha);
                c.glow(p[n], .1F, CORE, alpha);
            }
            if (t < 4) c.glow(hand, .25F * (1 - t / 4), CORE, near(c, hand));
        }
        if (t < 2.5F) return;
        float k = smooth(2.5F, 10, t), f = 1 - smooth(6, life, t);
        ring(c, to, dir, .2F + .9F * k, .05F, tint, f);
        ring(c, to, dir, .1F + .5F * smooth(3.5F, 12, t), .035F, THREAD, f * .7F);
        if (c.glow()) {
            c.glow(to, .8F * (1 - k) + .2F, tint, f * .8F);
            if (!minimal()) for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + hash(a.seed(), i) * .5F;
                Vec3 out = side.scale(cos(ang)).add(up.scale(sin(ang))).scale(.3 + .8 * k).subtract(dir.scale(.4 * k));
                c.line(to.add(out.scale(.6)), to.add(out), .02F, tint, 0, f * .8F);
            }
        }
    }

    /** How strongly the heart beats {@code t} ticks in: lub at 0, dub at 6. */
    private static float beats(float t) {
        return Math.max(Math.max(0, 1 - Math.abs(t) / 3), Math.max(0, 1 - Math.abs(t - 6) / 3));
    }

    /**
     * Empathic Surge. The empath (seed 0): two heartbeats, lub and dub, ring out from the chest and across the ground to
     * the reach. A friend (a link): a gold thread from the empath's heart snaps tight to their chest, a bead runs down it
     * on each beat, and their chest blooms when it arrives.
     */
    private static void surge(Canvas c, Active a, float t, Entity bound) {
        float life = a.piece().ticks;
        if (!link(a)) {
            Vec3 heart = heart(c, bound, a.origin()), feet = feet(c, bound, a.target());
            float reach = a.scale(), close = near(c, heart);
            for (float beat : new float[]{0, 6}) {
                float u = t - beat;
                if (u < 0) continue;
                float k = smooth(0, 14, u), f = (1 - k) * Math.clamp(u / 1.5F, 0, 1);
                ring(c, heart, UP, .3F + reach * k, .06F, THREAD, f * Math.max(close, k));
                ring(c, feet.add(0, .06, 0), UP, .3F + reach * k, .04F, THREAD, f * .6F);
            }
            if (c.glow()) {
                float f = fade(t, life, 2, 8);
                c.glow(heart, .35F + .45F * beats(t), THREAD, (.6F * beats(t) + .2F) * f * close);
                c.glow(heart, .12F, CORE, f * close);
            }
            return;
        }
        Vec3 from = a.origin(), to = bound instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target();
        float tight = smooth(0, 4, t), f = fade(t, life, 1, 10);
        thread(c, strand(from, to, (1 - tight) * .6F + .04F, 0, 0), .03F, f);
        for (float beat : new float[]{1, 7}) {
            float u = (t - beat) / 5;
            if (u < 0 || u > 1 || !c.glow()) continue;
            Vec3 bead = from.lerp(to, u);
            c.glow(bead, .22F, THREAD, f);
            c.glow(bead, .08F, CORE, f);
        }
        for (float beat : new float[]{6, 12}) {
            float u = t - beat;
            if (u < 0 || u > 10) continue;
            float k = smooth(0, 8, u);
            ring(c, to, UP, .25F + .7F * k, .04F, THREAD, f * (1 - k));
        }
    }

    /**
     * Calm. The empath (seed 0): a soft gold ring settles slowly out across the ground to the reach, another is drawn in
     * from the chest to the heart, and the heart glows with a slow breath. A lifted effect (a link): motes in its own
     * colour drift up from where it was and arc into the heart, turning gold as they near.
     */
    private static void calm(Canvas c, Active a, float t, Entity bound) {
        float life = a.piece().ticks;
        Vec3 heart = heart(c, bound, a.origin());
        float close = near(c, heart);
        if (!link(a)) {
            Vec3 feet = feet(c, bound, a.target());
            float reach = a.scale(), f = fade(t, life, 2, 10), k = smooth(0, 26, t), ease = 1 - (1 - k) * (1 - k);
            ring(c, feet.add(0, .05, 0), UP, .4F + reach * ease, .07F, THREAD, f * (1 - k * .6F));
            ring(c, feet.add(0, .05, 0), UP, .3F + reach * .7F * smooth(4, 30, t), .03F, THREAD, f * .5F * (1 - smooth(20, life, t)));
            float in = smooth(0, 12, t);
            ring(c, heart, UP, 1.3F - 1.1F * in, .04F, THREAD, f * (1 - smooth(10, 14, t)) * Math.max(close, 1 - in));
            if (c.glow()) {
                float breathe = .5F + .5F * sin(t * .35F);
                c.glow(heart, .3F + .2F * breathe, THREAD, f * .5F * close);
                c.glow(heart, .1F, CORE, f * close);
            }
            return;
        }
        // Lifted toward white: a dark effect colour (Weakness is near black) would vanish drawn as light.
        float[] tint = mix(rgb(a.seed() & 0xFFFFFF), CORE, .35F);
        int order = (int) floor(a.scale()) - 1;
        Vec3 from = a.origin(), mid = from.lerp(heart, .5).add(0, .6, 0);
        int motes = minimal() ? 2 : 5;
        for (int i = 0; i < motes; i++) {
            float start = 3 + order * 1.5F + i * 2.2F, u = smooth(start, start + 14, t);
            if (t < start || u >= 1 || !c.glow()) continue;
            Vec3 at = bezier(from, mid, heart, u).add(sin(t * .4F + i) * .08F * (1 - u), 0, cos(t * .37F + i) * .08F * (1 - u));
            float f = Math.clamp((t - start) / 3, 0, 1) * (1 - smooth(.85F, 1, u)) * near(c, at);
            float[] col = mix(tint, THREAD, u);
            c.glow(at, .14F, col, f * .8F);
            c.glow(at, .05F, CORE, f);
        }
        if (t < 10) ring(c, from, UP, .2F + .4F * smooth(0, 10, t), .03F, tint, (1 - smooth(4, 10, t)) * near(c, from));
    }

    /**
     * Absorb Pain: three gold strands tighten between the friend and the empath's heart (the first piece only); each
     * harmful effect runs down them as a bead in its own colour, one after another, and rings at the heart as it goes in;
     * gold rises round the friend's chest as they mend.
     */
    private static void absorb(Canvas c, Active a, float t, Entity bound) {
        float life = a.piece().ticks;
        Vec3 heart = heart(c, bound, a.target()), from = a.origin();
        int order = (int) floor(a.scale()) - 1;
        float[] tint = a.seed() < 0 ? THREAD : mix(rgb(a.seed() & 0xFFFFFF), CORE, .35F);
        float f = fade(t, life, 2, 8);
        if (order <= 0) {
            float tight = smooth(0, 5, t);
            int strands = minimal() ? 1 : 3;
            for (int s = 0; s < strands; s++)
                thread(c, strand(from, heart, (1 - tight) * .45F + .05F, s * TWO_PI / 3 + t * .08F, .06F * (1 - tight)), .03F, f * (s == 0 ? 1 : .55F));
            float m = smooth(6, 22, t);
            ring(c, from.add(0, -.4 + .8 * m, 0), UP, .45F, .04F, THREAD, f * (1 - m) * .9F);
            if (c.glow() && t > 6) c.glow(from, .5F * (1 - m) + .1F, CORE, f * .5F * (1 - m));
        }
        float start = 5 + Math.max(0, order) * 4, u = smooth(start, start + 9, t);
        if (t >= start && u < 1 && c.glow()) {
            Vec3 bead = from.lerp(heart, u);
            float g = f * near(c, bead);
            c.glow(bead, .24F, tint, g);
            c.glow(bead, .08F, CORE, g);
        }
        if (t >= start + 9 && t < start + 18) {
            float k = smooth(start + 9, start + 18, t);
            ring(c, heart, UP, .15F + .6F * k, .04F, tint, f * (1 - k) * Math.max(near(c, heart), k));
        }
    }

    /**
     * Sense Powers. The empath (seed 0): two heartbeats race out along the ground to 48 blocks, thinning as they go, while
     * the heart glows and dims slowly. A person found (a link, sent to the empath alone): when the beat reaches them, a ring
     * in their power's colour flares at their chest and a thin thread of light rises off them.
     */
    private static void sense(Canvas c, Active a, float t, Entity bound) {
        float life = a.piece().ticks;
        float reach = (float) MimicSkills.SENSE_RANGE;
        if (!link(a)) {
            Vec3 heart = heart(c, bound, a.origin()), feet = feet(c, bound, a.target());
            for (float beat : new float[]{2, 9}) {
                float u = t - beat;
                if (u < 0) continue;
                float k = smooth(0, 18, u), f = (1 - k) * Math.clamp(u / 2, 0, 1);
                ring(c, feet.add(0, .08, 0), UP, .5F + reach * k, .06F + .15F * k, THREAD, f * (.9F - .5F * k));
            }
            if (c.glow()) {
                float f = fade(t, life, 3, 10) * near(c, heart), pulse = .5F + .5F * sin(t * .5F);
                c.glow(heart, .25F + .2F * pulse, THREAD, f * .6F);
                c.glow(heart, .08F, CORE, f);
            }
            return;
        }
        float[] tint = rgb(MimicColors.color(a.seed() & 0xFFFFFF));
        Vec3 chest = bound instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial) : a.target();
        double dist = Math.sqrt(chest.subtract(a.origin()).horizontalDistanceSqr());
        // When the first beat's ring (radius .5 + reach * smooth(0, 18, u), from tick 2) reaches them.
        float arrive = 20;
        for (int i = 0; i <= 36; i++) {
            float u = i * .5F;
            if (.5F + reach * smooth(0, 18, u) >= dist) { arrive = 2 + u; break; }
        }
        float age = t - arrive;
        if (age < 0) return;
        float f = fade(age, life - arrive, 1, 10), k = smooth(0, 8, age);
        ring(c, chest, UP, .3F + .8F * k, .05F, tint, f * (1 - k * .5F));
        ring(c, chest, UP, .45F, .025F, tint, f * .6F);
        Vec3 top = chest.add(0, 1.2 + 2.5 * k, 0);
        thread(c, new Vec3[]{chest.add(0, .4, 0), chest.lerp(top, .5), top}, .02F, f * .6F);
        if (c.glow()) c.glow(chest, .4F, tint, f * .5F);
    }

    /**
     * Overcharge: rings in the channelled power's colour close onto both hands (round the wrist and across the palm) and
     * flare there, then one opens from the heart.
     */
    private static void overcharge(Canvas c, Active a, float t, Entity bound) {
        if (!(bound instanceof LivingEntity body)) return;
        float[] tint = rgb(MimicColors.color((int) floor(a.scale())));
        float life = a.piece().ticks, close = smooth(0, 8, t), f = fade(t, life, 1, 6), shut = 1 - smooth(7, 10, t);
        Vec3 aim = body.getViewVector(c.partial);
        for (boolean lead : new boolean[]{true, false}) {
            Vec3 hand = MimicGeometry.hand(body, c.partial, lead, .55F);
            float seen = near(c, hand);
            ring(c, hand, UP, .6F - .48F * close, .035F, tint, f * shut * seen);
            ring(c, hand, aim, .45F - .35F * close, .03F, tint, f * .7F * shut * seen);
            if (t > 7 && c.glow()) {
                float flare = 1 - smooth(7, 16, t);
                c.glow(hand, .35F * flare + .1F, tint, f * flare * seen);
                c.glow(hand, .1F, CORE, f * seen);
            }
        }
        Vec3 heart = MimicGeometry.heart(body, c.partial);
        if (t > 8) {
            float k = smooth(8, 18, t);
            ring(c, heart, UP, .2F + .7F * k, .04F, tint, f * (1 - k) * Math.max(near(c, heart), k));
        }
    }

    private static float[] widths(int n, float width) {
        float[] w = new float[n];
        java.util.Arrays.fill(w, width);
        return w;
    }

    private static float[] scaled(float[] alpha, float k) {
        float[] out = new float[alpha.length];
        for (int i = 0; i < alpha.length; i++) out[i] = alpha[i] * k;
        return out;
    }

    private static void ring(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float[] tint, float alpha) {
        if (alpha < .01F || radius < .02F) return;
        if (c.soft()) c.ring(at, axis, radius, width * 2.4F, 0, TWO_PI, HALO, alpha * .3F);
        if (c.glow()) {
            c.ring(at, axis, radius, width, 0, TWO_PI, tint, alpha * .8F);
            c.ring(at, axis, radius, width * .35F, 0, TWO_PI, CORE, alpha * .9F);
        }
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /**
     * The alternate finishers ({@code mimicry/MimicFinishers}). Echo: gold threads from the empath's chest to the gold
     * outline of the foe (drawn by BodyCopies), a halo round the outline as it rises, and a flash where its blow lands.
     * Borrowed Strength: a gold shimmer of rings rising round the empath as a kept power's finisher begins. Echo is bound
     * to the foe, the empath's entity id in the seed; Borrowed Strength to the empath.
     */
    static void alternates(Canvas c, Active a, float t) {
        if (c.solid()) return;
        float life = a.piece().ticks, f = fade(t, life, 2, 6);
        if (a.piece() == com.jayptucker.heroesevolved.styles.Piece.FINISH_BORROW) {
            net.minecraft.world.entity.Entity me = a.bound(c);
            if (me == null) return;
            Vec3 feet = me.getPosition(c.partial);
            for (int k = 0; k < 3; k++) {
                float q = (t * .07F + k / 3F) % 1;
                ring(c, feet.add(0, .1 + 2 * q, 0), UP, .55F - .2F * q, .03F, THREAD, f * sin(PI * q));
            }
            if (c.glow()) c.glow(feet.add(0, 1.1, 0), .8F, THREAD, f * .3F * (1 - smooth(0, life, t)));
            return;
        }
        float h = Math.max(.6F, a.scale());
        net.minecraft.world.entity.Entity foe = a.bound(c), owner = c.level.getEntity(a.seed());
        Vec3 feet = foe != null && foe.isAlive() ? foe.getPosition(c.partial) : a.origin();
        Vec3 echo = feet.add(a.facing().scale(1.25)).add(0, h * .6, 0);
        int rise = com.jayptucker.heroesevolved.combat.FinisherBeats.ECHO_RISE, land = com.jayptucker.heroesevolved.combat.FinisherBeats.ECHO_LAND;
        float up = smooth(rise, rise + 5, t), gone = 1 - smooth(land + 1, land + 5, t);
        if (owner != null && t < land + 5) {
            Vec3 heart = owner.getPosition(c.partial).add(0, 1.15, 0);
            for (int k = 0; k < 2; k++) thread(c, strand(heart, echo, .35F * (1 - up), t * .2F + k * 2, .12F), .02F, f * up * gone * .8F);
        }
        if (t >= rise && t < land + 4) {
            ring(c, echo.subtract(0, h * .6 - .05, 0), UP, .55F + .1F * sin(t * .5F), .03F, THREAD, f * up * gone);
            if (c.glow()) c.glow(echo, .7F + h * .2F, THREAD, f * .25F * up * gone);
        }
        if (t >= land - 1 && c.glow()) {
            float flash = 1 - smooth(land, land + 4, t);
            Vec3 hit = feet.add(0, h * .6, 0).add(a.facing().scale(.3));
            c.glow(hit, .3F + .9F * flash, CORE, f * flash);
            ring(c, hit, a.facing(), .2F + 1.1F * smooth(land, land + 6, t), .04F, THREAD, f * (1 - smooth(land, land + 6, t)));
        }
    }

    /**
     * Take It In (the finisher, {@code mimicry/TakeItIn}): three gold threads sag between the foe and the empath's chest,
     * draw tight while they feel what it felt, and snap straight; a pulse runs along them into the chest and blooms there
     * as the foe goes still. A foe with a power to take burns the threads brighter. Bound to the foe, the empath's entity id
     * in the seed; origin its feet; scale its height (+ POWERED).
     */
    static void finisher(Canvas c, Active a, float t) {
        boolean powered = a.scale() >= com.jayptucker.heroesevolved.mimicry.TakeItIn.POWERED;
        float h = Math.max(.6F, a.scale() - (powered ? com.jayptucker.heroesevolved.mimicry.TakeItIn.POWERED : 0));
        float life = a.piece().ticks, f = fade(t, life, 2, 6) * (powered ? 1 : .85F);
        net.minecraft.world.entity.Entity foe = a.bound(c), owner = c.level.getEntity(a.seed());
        if (owner == null) return;
        Vec3 from = (foe != null ? foe.getPosition(c.partial) : a.origin()).add(0, h * .6, 0);
        Vec3 heart = owner.getPosition(c.partial).add(0, 1.15, 0);
        int tight = com.jayptucker.heroesevolved.mimicry.TakeItIn.TIGHT, snap = com.jayptucker.heroesevolved.mimicry.TakeItIn.SNAP;
        int land = com.jayptucker.heroesevolved.mimicry.TakeItIn.LAND;
        float sag = .7F * (1 - smooth(tight, snap, t)), reach = smooth(0, 5, t), gone = 1 - smooth(land, land + 5, t);
        for (int k = 0; k < 3; k++) {
            float spread = (k - 1) * .18F;
            int n = 14;
            Vec3[] pts = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n * reach;
                pts[i] = from.lerp(heart, u).add(0, -sag * sin(PI * u) + spread * sin(PI * u), spread * .5 * sin(PI * u));
            }
            thread(c, pts, .025F, f * gone);
        }
        // The pulse running into the chest, and the bloom there.
        if (t >= snap && t < land + 6 && c.glow()) {
            float k = smooth(snap, land, t);
            Vec3 bead = from.lerp(heart, k);
            if (k < 1) { c.glow(bead, .18F, CORE, f); c.glow(bead, .35F, THREAD, f * .5F); }
            float bloom = smooth(land - 1, land + 1, t) * (1 - smooth(land + 1, land + 6, t));
            if (bloom > 0) ring(c, heart, heart.subtract(from).normalize(), .2F + .6F * smooth(land, land + 6, t), .05F, CORE, bloom * f);
        }
    }

    // ------------------------------------------------------------------
    // Ultimates (mimicry/MimicUltimates)
    // ------------------------------------------------------------------

    /** The voices of an Ultimate, read from the companion piece bound to the empath (packed like a Chorus). */
    private static int[] voices(Canvas c, int entity) {
        Active v = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.MIMIC_ULT_VOICES, entity);
        int packed = v == null ? (3 << 27) : v.seed(), n = Math.max(1, Math.min(5, packed >>> 27 & 7));
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = packed >>> (i * 5) & 31;
        return out;
    }

    /**
     * Everything at Once ({@code MimicUltimates.EverythingAtOnce}): gold threads taking hold of the foe; for each
     * remembered power a strike in its own colour (a bolt from the hand, a ring and a bloom where it lands, a ring left
     * turning on the foe); then every colour braided into one twisting rope and driven through as a white-gold lance.
     */
    static void everything(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity empath = a.bound(c), foe = UltArt.foe(c, a);
        float h = Math.max(.8F, a.scale()), clock = c.time();
        Vec3 chest = empath != null ? empath.getPosition(c.partial).add(0, empath.getBbHeight() * .62, 0) : a.origin().add(0, 1.1, 0);
        Vec3 target = (foe != null ? foe.getPosition(c.partial) : a.target()).add(0, h * .55, 0);
        int[] voices = voices(c, a.entity());
        int hold = com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce.HOLD,
                first = com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce.FIRST,
                every = com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce.EVERY,
                braid = com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce.BRAID,
                lance = com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce.LANCE;
        // The hold: gold threads.
        float held = UltArt.window(t, 0, lance + 2, 3, 2);
        for (int i = 0; i < 3; i++)
            thread(c, strand(chest, chest.lerp(target, smooth(0, hold, t)), .3F, clock * .1F + i * 2.1F, .18F), .03F, held * .8F);
        // Each remembered power in its own colour.
        for (int i = 0; i < voices.length; i++) {
            float at = first + i * every, age = t - at;
            if (age < -2) continue;
            float[] tint = rgb(MimicColors.color(voices[i]));
            if (age < 12) {
                float k = smooth(-2, 1, age), f = 1 - smooth(4, 12, age);
                if (c.glow()) {
                    c.bolt(chest, chest.lerp(target, k), i * 31 + 7, .25F, .07F, tint, f * .8F);
                    c.bolt(chest, chest.lerp(target, k), i * 31 + 7, .25F, .025F, CORE, f);
                }
                if (age >= 1) {
                    float b = smooth(1, 10, age);
                    ring(c, target, target.subtract(chest), .2F + 1.1F * b, .05F, tint, f * (1 - b));
                    if (c.glow()) c.glow(target, .5F + .8F * b, tint, f * (1 - b) * .8F);
                }
            }
            // A ring of that colour left turning round the foe until the lance.
            if (age >= 1 && t < lance + 4) {
                float stay = UltArt.window(t, at + 1, lance + 4, 3, 4);
                Vec3 axis = new Vec3(Math.cos(i * 1.3 + clock * .05), .8, Math.sin(i * 1.3 + clock * .05));
                ring(c, target, axis, .7F + .12F * i, .025F, tint, stay * .8F);
            }
        }
        // The braid: every colour twisted into one rope, then the lance.
        float braiding = UltArt.window(t, braid, lance + 10, 4, 8);
        if (braiding > 0) {
            float tight = smooth(braid, lance, t);
            for (int i = 0; i < voices.length; i++) {
                Vec3[] pts = strand(chest, target, .15F * (1 - tight), clock * .3F + i * TWO_PI / voices.length, .3F * (1 - tight) + .05F);
                float[] w = widths(pts.length, .04F);
                if (c.glow()) c.ribbon(pts, w, rgb(MimicColors.color(voices[i])), scaled(widths(pts.length, 1), braiding * .8F));
            }
        }
        if (t >= lance && t < lance + 18) {
            float age = t - lance, f = 1 - smooth(4, 18, age);
            Vec3 beyond = target.add(target.subtract(chest).normalize().scale(3));
            if (c.glow()) {
                c.line(chest, beyond, .3F, THREAD, f * .5F, f * .3F);
                c.line(chest, beyond, .09F, CORE, f, f * .6F);
                c.glow(target, 1.6F * (1 - smooth(0, 6, age)), CORE, f);
            }
            for (int i = 0; i < voices.length; i++)
                ring(c, target, target.subtract(chest), .3F + 2.4F * smooth(0, 12, age - i), .05F, rgb(MimicColors.color(voices[i])), f);
        }
    }

    /** A gift carried to a friend (bound to them; the empath's id in the seed, the power's index in the scale): a thread of its colour and a bloom on them. */
    static void gift(Canvas c, Active a, float t) {
        Entity friend = a.bound(c), empath = a.seed() >= 0 ? c.level.getEntity(a.seed()) : null;
        if (friend == null) return;
        float[] tint = rgb(MimicColors.color((int) Math.floor(a.scale())));
        float f = fade(t, a.piece().ticks, 2, 12), k = smooth(0, 10, t);
        Vec3 to = friend.getPosition(c.partial).add(0, friend.getBbHeight() * .6, 0);
        Vec3 from = empath != null ? empath.getPosition(c.partial).add(0, empath.getBbHeight() * .62, 0) : a.origin().add(0, 1.1, 0);
        thread(c, strand(from, from.lerp(to, k), .4F, c.time() * .1F, .1F), .03F, f);
        if (t >= 10) {
            float b = smooth(10, 24, t);
            ring(c, to, UP, .3F + 1.1F * b, .05F, tint, f * (1 - b));
            if (c.glow()) c.glow(to, .6F, tint, f * .5F * (1 - b));
        }
    }
}
