package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.gifted.SiegeGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * Gifted mobs ({@code gifted/}). One idea: a sigil over the head in the power's own colour. A guardian wears a halo of
 * pale gold; an evil gift wears a broken crown of crimson thorns. Its rarity is the number of beads on the sigil, and a
 * mini-boss has a second ring turning the other way. While it winds a move up, a ring at its feet fills in its power's
 * colour (full when the move lands) and its hands glow where the move will leave them; unbound, flames climb it.
 * <p>
 * Pieces: {@code GIFT_AWAKEN} (light spirals up the body and closes into the sigil), {@code GIFT_TURN} (crimson cracks
 * climb a villager, a ring closes in on them, and the halo breaks into thorns), {@code GIFT_UNBOUND} (rings burst
 * along the ground, a pillar flares and the crown throws bolts), and a renegade's siege: {@code GIFT_MARK} (a ring of
 * thorns closing on the villager it marked, a clock filling round it and a line from the renegade to them),
 * {@code GIFT_MARK_BROKEN} (the ring thrown apart as they are saved, a ring of gold) and {@code GIFT_RETURN} (a renegade
 * brought back: the crown breaks off, gold climbs it, a flash, and a halo).
 * <p>
 * Palette: the power's colour ({@code MimicColors}), {@code FFE7A0} halo gold, {@code D6283A} crimson, {@code 8E1020}
 * deep crimson, {@code FFF8EC} core, {@code 1A0A10} shadow (normal blending).
 */
final class GiftArt {
    private static final float[] GOLD = rgb(0xFFE7A0), CRIMSON = rgb(0xD6283A), DEEP = rgb(0x8E1020), CORE = rgb(0xFFF8EC),
            SHADOW = rgb(0x1A0A10), HALO = rgb(0xD9A93A), QUIET = rgb(0x8C96A0), QUIET_DARK = rgb(0x3A4048);
    /** How far off a sigil is still drawn. */
    private static final double RANGE = 48;

    private GiftArt() {}

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    private static float[] power(int index) { return rgb(MimicColors.color(index)); }

    // ------------------------------------------------------------------
    // Live: every gifted mob's sigil, cast and flames
    // ------------------------------------------------------------------

    static boolean live() { return ClientGifted.any(); }

    static void drawLive(Canvas c) {
        if (c.level == null) return;
        long now = c.level.getGameTime();
        float clock;
        boolean minimal = minimal();
        for (Map.Entry<Integer, ClientGifted.State> e : ClientGifted.all().entrySet()) {
            Entity entity = c.level.getEntity(e.getKey());
            if (!(entity instanceof LivingEntity body) || !body.isAlive() || body.isInvisible()) continue;
            Vec3 feet = body.getPosition(c.partial);
            if (feet.distanceToSqr(c.cx, c.cy, c.cz) > RANGE * RANGE) continue;
            ClientGifted.State s = e.getValue();
            clock = (float) com.jayptucker.heroesevolved.client.ClientMobTime.elapsed(entity.getId(), 0, c.partial) % 24000;
            // Dampened (a Nullifier round, a field): the crown greys and stops turning, and its flames go out.
            boolean quiet = s.dampened();
            float[] p = quiet ? QUIET : power(s.power());
            float dim = (s.spent() ? .4F : 1) * (quiet ? .55F : 1);
            float spinClock = quiet ? 0 : clock;
            // Sylar wears no crown: what he holds is his, and his own art shows it.
            if (!(body instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity)) sigil(c, body, feet, s, p, spinClock, dim, minimal);
            if (s.casting()) cast(c, body, feet, s, p, s.castProgress(now, c.partial), clock, minimal);
            if (s.unbound() && !minimal && !quiet) flames(c, body, feet, s, s.breaking() ? CRIMSON : p, clock, dim * (s.breaking() ? 1.4F : 1));
            if (s.warded()) ward(c, body, feet, s, p, clock, minimal);
        }
    }

    /**
     * The sigil: a halo floating over a guardian, or a thorned crown sitting on an evil gift's head, with beads for its
     * rarity. Its body is drawn with normal blending (the SOFT pass) so its colour holds against a bright sky; additive
     * light only rims it, beads it and tips the thorns. Additive crimson alone washed out to pink at noon.
     */
    private static void sigil(Canvas c, LivingEntity body, Vec3 feet, ClientGifted.State s, float[] p, float clock, float dim, boolean minimal) {
        boolean evil = s.evil();
        // Dampened, the whole crown goes grey, thorns and all, not only its power's colour.
        float[] deep = s.dampened() ? QUIET_DARK : DEEP, crimson = s.dampened() ? QUIET : CRIMSON;
        Vec3 head = feet.add(0, body.getBbHeight() + (evil ? .08 : .32), 0);
        // Staggered, the sigil wobbles.
        Vec3 axis = s.staggered() ? new Vec3(sin(clock * .9F) * .45, 1, cos(clock * .7F) * .45) : UP;
        float spin = clock * .05F, r = evil ? .27F : .3F;
        int thorns = 5 + s.rarity() * 2;
        if (c.soft()) {
            if (evil) {
                c.ring(head, axis, r, .05F, 0, TWO_PI, deep, .9F * dim);
                if (!minimal)
                    for (int i = 0; i < thorns; i++) {
                        Vec3[] thorn = thorn(head, r, spin, i, thorns, body.getId());
                        c.line(thorn[0], thorn[1], .05F, deep, .95F * dim, .6F * dim);
                    }
            } else c.ring(head, axis, r, .05F, 0, TWO_PI, HALO, .75F * dim);
            if (s.spent())
                for (int i = 0; i < 3; i++) {
                    float a = i * 2.1F + body.getId();
                    c.line(head.add(cos(a) * r, 0, sin(a) * r), head.add(cos(a + .5F) * r * .6, .05, sin(a + .5F) * r * .6), .02F, SHADOW, .7F, .3F);
                }
            return;
        }
        if (!c.glow()) return;
        c.ring(head, axis, r, .13F, 0, TWO_PI, p, .22F * dim);
        c.ring(head, axis, r, .03F, 0, TWO_PI, evil ? crimson : GOLD, .7F * dim);
        c.ring(head, axis, r, .012F, 0, TWO_PI, CORE, .8F * dim);
        int beads = s.rarity() + 1;
        for (int i = 0; i < beads; i++) {
            float a = spin + i * TWO_PI / beads;
            c.glow(head.add(cos(a) * r, 0, sin(a) * r), .09F, p, .95F * dim);
        }
        if (s.boss() && !minimal) c.ring(head.add(0, .06, 0), axis, r + .14F, .025F, -spin * 2, -spin * 2 + TWO_PI * .7F, p, .55F * dim);
        if (evil && !minimal) {
            // White-hot tips, a breath of the power's colour round each.
            for (int i = 0; i < thorns; i++) {
                Vec3[] thorn = thorn(head, r, spin, i, thorns, body.getId());
                c.line(thorn[0], thorn[1], .014F, crimson, .5F * dim, .7F * dim);
                c.glow(thorn[1], .08F, p, .35F * dim);
                c.glow(thorn[1], .04F, CORE, .7F * dim);
            }
        } else if (!evil) c.glow(head, .6F, GOLD, .18F * dim);
    }

    /** One thorn of the crown: its base on the ring and its tip, tilted out, each its own height. */
    private static Vec3[] thorn(Vec3 head, float r, float spin, int i, int thorns, int seed) {
        float a = spin * .5F + i * TWO_PI / thorns, h = .14F + .09F * hash(seed, i);
        Vec3 base = head.add(cos(a) * r, 0, sin(a) * r);
        return new Vec3[] {base, base.add(cos(a) * .06, h, sin(a) * .06)};
    }

    /**
     * A move winding up: a ring at the feet fills clockwise in the power's colour (full as it lands), sparks climb off
     * it, and the hands glow where the move will leave them.
     */
    private static void cast(Canvas c, LivingEntity body, Vec3 feet, ClientGifted.State s, float[] p, float k, float clock, boolean minimal) {
        if (!c.glow()) return;
        Vec3 ground = feet.add(0, .06, 0);
        float r = .9F + .12F * s.rarity(), start = -Mth.HALF_PI;
        c.ring(ground, UP, r, .05F, 0, TWO_PI, p, .18F);
        c.ring(ground, UP, r, .07F, start, start + TWO_PI * k, p, .75F);
        c.ring(ground, UP, r, .02F, start, start + TWO_PI * k, CORE, .9F);
        for (int i = 0; i < 4; i++) c.spoke(ground, UP, start + i * Mth.HALF_PI, r - .18F, r + .18F, .03F, p, .5F + .4F * k);
        // A move that hits all round it shows exactly how far (GiftGeometry, the radius the server uses): get outside it.
        if (s.area() > 0) {
            float a = s.area();
            c.ring(ground, UP, a, .06F, 0, TWO_PI, p, .25F + .2F * k);
            c.ring(ground, UP, a, .09F, start, start + TWO_PI * k, CRIMSON, .65F);
            c.ring(ground, UP, a * k, .03F, 0, TWO_PI, p, .35F);
        }
        if (!minimal)
            for (int i = 0; i < 3; i++) {
                float a = hash(body.getId(), i) * TWO_PI + clock * .03F, rise = ((clock * .05F + i / 3F) % 1);
                Vec3 at = ground.add(cos(a) * r, rise * 1.6, sin(a) * r);
                c.line(at, at.add(0, .3, 0), .03F, p, .6F * (1 - rise), 0);
            }
        float yaw = Mth.rotLerp(c.partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-sin(yaw), 0, cos(yaw)), right = new Vec3(-cos(yaw), 0, -sin(yaw));
        float h = body.getBbHeight(), glow = .18F + .3F * k, alpha = .45F + .45F * k;
        MobMoves.Pose pose = MobMoves.Pose.values()[Math.clamp(s.pose(), 0, MobMoves.Pose.values().length - 1)];
        switch (pose) {
            case CAST -> {
                Vec3 up = feet.add(0, h * .98, 0);
                c.glow(up.add(right.scale(.5)), glow, p, alpha);
                c.glow(up.subtract(right.scale(.5)), glow, p, alpha);
            }
            case POINT -> c.glow(feet.add(0, h * .72, 0).add(forward.scale(.6)).add(right.scale(.3)), glow, p, alpha);
            case SLAM -> c.glow(feet.add(0, h + .25, 0).add(forward.scale(.2)), glow * 1.3F, p, alpha);
            default -> c.glow(feet.add(0, h * .6, 0).add(forward.scale(.35)), glow, p, alpha);
        }
    }

    /**
     * A renegade's ward ({@code gifted/RenegadeFight}): three rings of its power's colour turning round the body like a
     * cage, each drawn only as far round as the ward has left, so a cracking ward opens gaps you can see; a faint shell
     * glows inside them.
     */
    private static void ward(Canvas c, LivingEntity body, Vec3 feet, ClientGifted.State s, float[] p, float clock, boolean minimal) {
        if (!c.glow()) return;
        float left = s.wardLeft(), h = body.getBbHeight();
        Vec3 centre = feet.add(0, h * .5, 0);
        float r = Math.max(body.getBbWidth(), h) * .62F;
        int rings = minimal ? 1 : 3;
        for (int i = 0; i < rings; i++) {
            float tilt = .5F + i * 1.05F, turn = clock * (.03F + .01F * i) + i * 2.1F;
            Vec3 axis = new Vec3(sin(tilt) * cos(turn), cos(tilt), sin(tilt) * sin(turn)).normalize();
            float arc = TWO_PI * left, from = clock * .02F + i * 1.3F;
            c.ring(centre, axis, r, .05F, from, from + arc, p, .45F);
            c.ring(centre, axis, r, .015F, from, from + arc, CORE, .7F);
        }
        c.glow(centre, r * 1.1F, p, .08F + .08F * left);
    }

    /** Unbound: two strands of flame climb it, its power's colour and crimson (or gold, for a guardian). */
    private static void flames(Canvas c, LivingEntity body, Vec3 feet, ClientGifted.State s, float[] p, float clock, float dim) {
        if (!c.glow()) return;
        float h = body.getBbHeight(), w = body.getBbWidth() * .75F, pulse = .75F + .25F * sin(clock * .4F);
        c.helix(feet, h + .2F, w, w * .55F, 1.5F, clock * .12F, .06F, p, .5F * pulse * dim, 24);
        c.helix(feet, h + .1F, w * .9F, w * .5F, 1.5F, clock * .12F + Mth.PI, .05F, s.evil() ? CRIMSON : GOLD, .45F * pulse * dim, 24);
        c.glow(feet.add(0, h * .55, 0), h * .7F, p, .14F * pulse * dim);
    }

    // ------------------------------------------------------------------
    // Pieces
    // ------------------------------------------------------------------

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case GIFT_AWAKEN -> awaken(c, a, t);
            case GIFT_TURN -> turn(c, a, t);
            case GIFT_UNBOUND -> unbound(c, a, t);
            case GIFT_MARK -> mark(c, a, t);
            case GIFT_MARK_BROKEN -> markBroken(c, a, t);
            case GIFT_RETURN -> bringBack(c, a, t);
            default -> {}
        }
    }

    /** A gift waking: light spirals up the body from a ring on the ground, flashes at the head, and becomes the sigil. */
    private static void awaken(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        int index = (int) Math.floor(a.scale());
        boolean evil = a.scale() - index >= .5F;
        float[] p = power(index), ring = evil ? CRIMSON : GOLD;
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        float h = e != null ? e.getBbHeight() : 1.95F, life = a.piece().ticks;
        float out = 1 - smooth(life - 6, life, t);
        float rise = smooth(0, 14, t);
        // The ground ring draws in as the light leaves it.
        c.ring(feet.add(0, .06, 0), UP, 1.3F - .9F * rise, .08F, 0, TWO_PI, p, .6F * (1 - rise) + .05F);
        if (t < 18) {
            float fade = 1 - smooth(14, 18, t);
            c.helix(feet, (h + .35F) * rise, .9F, .32F, 2.5F, t * .35F, .07F, p, .8F * fade, 32);
            c.helix(feet, (h + .35F) * rise, .9F, .32F, 2.5F, t * .35F + Mth.PI, .025F, CORE, .9F * fade, 32);
        }
        Vec3 head = feet.add(0, h + .32, 0);
        if (t > 12) {
            float flash = smooth(12, 15, t) * (1 - smooth(15, 22, t));
            c.glow(head, 1.4F * flash + .2F, CORE, .9F * flash);
            float form = smooth(14, 20, t);
            c.ring(head, UP, .3F * form, .05F, 0, TWO_PI, ring, .8F * out);
            float wave = smooth(14, 30, t);
            c.ring(head, UP, .3F + 2.6F * wave, .06F, 0, TWO_PI, p, .5F * (1 - wave) * out);
        }
    }

    /**
     * A villager turning: crimson cracks climb them and scorch spreads under them, a ring closes in on them (the gift
     * swallowing them), a flash hides the moment they become an illager, and a crown of thorns bursts up and settles.
     */
    private static void turn(Canvas c, Active a, float t) {
        Vec3 feet = a.origin();
        int index = (int) Math.floor(Math.max(0, a.scale()));
        float[] p = power(index);
        float life = a.piece().ticks, out = 1 - smooth(life - 8, life, t);
        int seed = a.seed() >>> 3;
        if (c.soft()) {
            float scorch = smooth(0, 20, t);
            c.disc(feet.add(0, .05, 0), UP, .4F + 1.6F * scorch, SHADOW, .45F * out, 0);
            return;
        }
        if (!c.glow()) return;
        float climb = smooth(0, 20, t);
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + hash(seed, i);
            Vec3 base = feet.add(cos(ang) * .32, .05, sin(ang) * .32);
            Vec3 top = base.add(cos(ang + .4F) * .06, .2 + 1.7 * climb * (.7 + .3 * hash(seed, i + 9)), sin(ang + .4F) * .06);
            c.bolt(base, top, seed + i + (int) (t / 3), .12F, .035F, i % 2 == 0 ? CRIMSON : DEEP, .8F * out);
        }
        Vec3 chest = feet.add(0, 1, 0);
        c.glow(chest, .6F + 1.4F * climb, DEEP, .3F * out);
        // The ring closes inward: something is taken, not given.
        float close = smooth(10, 22, t);
        if (t < 24) c.ring(feet.add(0, .08, 0), UP, 3F - 2.7F * close, .1F, 0, TWO_PI, CRIMSON, .7F * (1 - smooth(20, 24, t)));
        // The flash the body changes under (Renegades.TURN_TICKS, 21): bright enough to hide the swap.
        float flash = smooth(17, 21, t) * (1 - smooth(21, 28, t));
        if (flash > 0) {
            c.glow(chest, 2.2F * flash + .2F, CRIMSON, .85F * flash);
            c.glow(chest, 1.3F * flash, CORE, .9F * flash);
        }
        // The crown: thorns burst up from the head and settle.
        if (t > 20) {
            float burst = smooth(20, 26, t), settle = smooth(26, 34, t);
            Vec3 head = feet.add(0, 2.03, 0);
            c.glow(head, 1.6F * (1 - settle) + .3F, CRIMSON, .7F * (1 - settle * .7F) * out);
            for (int i = 0; i < 9; i++) {
                float ang = i * TWO_PI / 9 + hash(seed, i + 30);
                float reach = .3F + (1.4F - 1.1F * settle) * burst;
                Vec3 base = head.add(cos(ang) * .3, 0, sin(ang) * .3);
                c.line(base, base.add(cos(ang) * reach * .4, reach, sin(ang) * reach * .4), .04F, CRIMSON, .8F * out, .1F * out);
            }
            c.ring(head, UP, .3F, .05F, 0, TWO_PI, CRIMSON, .8F * burst * out);
            float wave = smooth(22, 40, t);
            c.ring(feet.add(0, .08, 0), UP, .5F + 5F * wave, .08F, 0, TWO_PI, p, .5F * (1 - wave));
        }
    }

    /** Unbound: three rings burst along the ground one after another, a pillar flares, the crown throws bolts upward. */
    private static void unbound(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        int index = (int) Math.floor(a.scale());
        float[] p = power(index);
        Entity e = a.bound(c);
        Vec3 feet = e != null ? e.getPosition(c.partial) : a.origin();
        float h = e != null ? e.getBbHeight() : 1.95F, life = a.piece().ticks;
        int seed = a.seed() >>> 3;
        for (int i = 0; i < 3; i++) {
            float k = smooth(i * 4, i * 4 + 16, t);
            if (k <= 0 || k >= 1) continue;
            float r = .6F + 6.5F * k;
            c.ring(feet.add(0, .07, 0), UP, r, .2F, 0, TWO_PI, p, .22F * (1 - k));
            c.ring(feet.add(0, .07, 0), UP, r, .07F, 0, TWO_PI, i == 1 ? CRIMSON : p, .7F * (1 - k));
            c.ring(feet.add(0, .07, 0), UP, r, .02F, 0, TWO_PI, CORE, .8F * (1 - k));
        }
        float pillar = smooth(0, 4, t) * (1 - smooth(10, 24, t));
        c.line(feet, feet.add(0, 14, 0), .5F * pillar + .05F, p, .45F * pillar, 0);
        c.line(feet, feet.add(0, 10, 0), .14F, CORE, .7F * pillar, 0);
        Vec3 head = feet.add(0, h + .32, 0);
        float bolts = 1 - smooth(8, 22, t);
        for (int i = 0; i < 5; i++) {
            float ang = i * TWO_PI / 5 + hash(seed, i);
            c.bolt(head, head.add(cos(ang) * 1.2, 2.5 + hash(seed, i + 7) * 2, sin(ang) * 1.2), seed + i + (int) (t / 2), .3F, .04F,
                    i % 2 == 0 ? CRIMSON : p, .8F * bolts);
        }
        c.glow(feet.add(0, h * .55, 0), 2.4F * (1 - smooth(4, life, t)), p, .35F);
    }

    // ------------------------------------------------------------------
    // A renegade's siege (gifted/Renegades, on SiegeGeometry's clock)
    // ------------------------------------------------------------------

    /**
     * The Mark: a ring of crimson thorns round the marked villager's feet, closing on them as the renegade's blow becomes
     * possible (radius {@link SiegeGeometry#ring}), with a clock round the ring's first width filling as it closes, a
     * thorned sigil over their head, and a line of crimson dashes running from the renegade to them. Closed, the ring hugs
     * their feet and throbs. Re-sent every {@link SiegeGeometry#MARK_EVERY} ticks; each copy carries how far it had closed.
     */
    private static void mark(Canvas c, Active a, float t) {
        if (!c.soft() && !c.glow()) return;
        float life = a.piece().ticks, f = Mth.clamp(t / 2, 0, 1) * Mth.clamp((life - t) / 2, 0, 1);
        if (f <= 0) return;
        int index = (int) Math.floor(Math.max(0, a.scale()) / 2);
        float sent = Math.max(0, a.scale()) - index * 2;
        boolean shut = sent >= .999F;
        float k = shut ? 1 : Math.min(1, sent + t / SiegeGeometry.MARK_TICKS);
        float[] p = power(index);
        float clock = c.level != null ? (c.level.getGameTime() % 24000) + c.partial : t;
        Entity prey = a.bound(c);
        Vec3 feet = prey != null ? prey.getPosition(c.partial) : a.origin();
        float h = prey != null ? prey.getBbHeight() : 1.95F;
        Vec3 ground = feet.add(0, .07, 0);
        float r = SiegeGeometry.ring(k), throb = k >= 1 ? .75F + .25F * sin(clock * .6F) : 1;
        int thorns = 10;
        float spin = clock * .02F;
        Entity hunter = c.level != null ? c.level.getEntity(a.seed()) : null;
        if (hunter != null && hunter.distanceToSqr(feet) > 48 * 48) hunter = null;
        if (c.soft()) {
            c.ring(ground, UP, r, .09F, 0, TWO_PI, DEEP, .85F * f * throb);
            for (int i = 0; i < thorns; i++) {
                float ang = spin + i * TWO_PI / thorns;
                Vec3 base = ground.add(cos(ang) * r, 0, sin(ang) * r);
                float inward = Math.min(.38F, r * .45F);
                c.shard(base, base.add(-cos(ang) * inward, .16 + .08 * hash(i, 3), -sin(ang) * inward), .055F, 3, 0, DEEP, .92F * f);
            }
            c.disc(ground.add(0, -.01, 0), UP, r + .1F, SHADOW, .22F * k * f, 0);
            // The sigil: three thorns over their head, pointing down at them.
            Vec3 head = feet.add(0, h + .45 + .05 * sin(clock * .2F), 0);
            for (int i = 0; i < 3; i++) {
                float ang = spin * 3 + i * TWO_PI / 3;
                Vec3 top = head.add(cos(ang) * .2, .18, sin(ang) * .2);
                c.shard(top, head, .05F, 3, 0, DEEP, .9F * f);
            }
            if (hunter != null) dashes(c, hunter, feet, h, clock, k, DEEP, .45F * f, .05F);
            return;
        }
        // The clock: round the ring's first width, filling as it closes.
        float start = -Mth.HALF_PI;
        if (k < 1) {
            c.ring(ground, UP, SiegeGeometry.MARK_RING, .03F, 0, TWO_PI, CRIMSON, .15F * f);
            c.ring(ground, UP, SiegeGeometry.MARK_RING, .05F, start, start + TWO_PI * k, CRIMSON, .6F * f);
            c.ring(ground, UP, SiegeGeometry.MARK_RING, .016F, start, start + TWO_PI * k, CORE, .7F * f);
        }
        c.ring(ground, UP, r, .2F, 0, TWO_PI, p, .2F * f * throb);
        c.ring(ground, UP, r, .035F, 0, TWO_PI, CRIMSON, .75F * f * throb);
        c.ring(ground, UP, r, .012F, 0, TWO_PI, CORE, .75F * f * throb);
        for (int i = 0; i < thorns; i++) {
            float ang = spin + i * TWO_PI / thorns;
            float inward = Math.min(.38F, r * .45F);
            c.glow(ground.add(cos(ang) * (r - inward), .18, sin(ang) * (r - inward)), .07F, CORE, .6F * f);
        }
        Vec3 head = feet.add(0, h + .45 + .05 * sin(clock * .2F), 0);
        c.glow(head.add(0, .08, 0), .3F, CRIMSON, (.3F + .3F * k) * f * throb);
        if (hunter != null) dashes(c, hunter, feet, h, clock, k, CRIMSON, (.25F + .5F * k) * f, .025F);
        if (k >= 1) c.glow(feet.add(0, h * .5, 0), .9F, CRIMSON, .16F * f * throb);
    }

    /** The renegade's line to its mark: dashes from its chest to theirs, running toward them, brighter as the ring closes. */
    private static void dashes(Canvas c, Entity hunter, Vec3 feet, float h, float clock, float k, float[] col, float alpha, float width) {
        Vec3 from = hunter.getPosition(c.partial).add(0, hunter.getBbHeight() * .7, 0), to = feet.add(0, h * .6, 0);
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1) return;
        int n = Math.max(3, (int) (len / .8));
        float run = (clock * (.05F + .1F * k)) % 1;
        for (int i = 0; i < n; i++) {
            double s0 = (i + run) / n, s1 = s0 + .45 / n;
            if (s1 > 1) continue;
            c.line(from.add(d.scale(s0)), from.add(d.scale(s1)), width, col, alpha, alpha);
        }
    }

    /** A mark broken: the thorns are thrown off and tumble away from whoever saved them, and a ring of gold opens. */
    private static void markBroken(Canvas c, Active a, float t) {
        if (!c.soft() && !c.glow()) return;
        Vec3 feet = a.origin(), ground = feet.add(0, .07, 0);
        int index = (int) Math.floor(Math.max(0, a.scale()));
        float[] p = power(index);
        float life = a.piece().ticks, e = smooth(0, life, t), out = 1 - smooth(life - 6, life, t);
        Vec3 away = feet.subtract(a.target()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
        int seed = a.seed() >>> 3;
        if (c.soft()) {
            for (int i = 0; i < 10; i++) {
                float ang = i * TWO_PI / 10 + hash(seed, i);
                Vec3 out2 = new Vec3(cos(ang), 0, sin(ang)).add(away.scale(.6)).normalize();
                float fly = .6F + 2.4F * e * (.7F + .5F * hash(seed, i + 5));
                Vec3 base = ground.add(out2.scale(fly)).add(0, .15 + 1.4 * e - 1.9 * e * e, 0);
                float tumble = t * (.3F + .2F * hash(seed, i + 9));
                Vec3 tip = base.add(cos(ang + tumble) * .22, .2 * cos(tumble), sin(ang + tumble) * .22);
                c.shard(base, tip, .05F, 3, 0, DEEP, .9F * (1 - e));
            }
            float wave = smooth(0, 14, t);
            c.ring(ground, UP, .5F + 3F * wave, .07F, 0, TWO_PI, HALO, .6F * (1 - wave));
            return;
        }
        float flash = 1 - smooth(0, 7, t);
        c.glow(feet.add(0, 1, 0), 1.6F * flash + .1F, GOLD, .7F * flash);
        c.glow(feet.add(0, 1, 0), .9F * flash, CORE, .9F * flash);
        float wave = smooth(0, 14, t);
        c.ring(ground, UP, .5F + 3F * wave, .2F, 0, TWO_PI, GOLD, .35F * (1 - wave));
        c.ring(ground, UP, .5F + 3F * wave, .03F, 0, TWO_PI, CORE, .8F * (1 - wave));
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + hash(seed, i + 20);
            Vec3 at = ground.add(cos(ang) * (.4 + 2.2 * e), .2 + 1.1 * e - 1.4 * e * e, sin(ang) * (.4 + 2.2 * e));
            c.glow(at, .08F, i % 2 == 0 ? CRIMSON : p, .8F * out * (1 - e));
        }
    }

    /**
     * A renegade brought back: the crown's thorns break off and fall, the crimson cracks run back down into the ground,
     * a ring of gold climbs it, and under the flash at {@link SiegeGeometry#RETURN_TICKS} it is a villager again; a halo
     * settles over them and a wave of gold runs out along the ground.
     */
    private static void bringBack(Canvas c, Active a, float t) {
        if (!c.soft() && !c.glow()) return;
        Vec3 feet = a.origin(), ground = feet.add(0, .07, 0);
        int index = (int) Math.floor(Math.max(0, a.scale()));
        float[] p = power(index);
        float life = a.piece().ticks, out = 1 - smooth(life - 8, life, t), swap = SiegeGeometry.RETURN_TICKS;
        int seed = a.seed() >>> 3;
        float h = 1.95F;
        Vec3 crown = feet.add(0, h + .08, 0);
        float fall = smooth(2, swap + 6, t);
        if (c.soft()) {
            for (int i = 0; i < 9; i++) {
                float ang = i * TWO_PI / 9 + hash(seed, i);
                Vec3 base = crown.add(cos(ang) * (.3 + .9 * fall), .5 * fall - 2.3 * fall * fall, sin(ang) * (.3 + .9 * fall));
                float tumble = t * .25F * (1 + hash(seed, i + 4));
                Vec3 tip = base.add(cos(ang) * .06 * cos(tumble), .2 * cos(tumble), sin(ang) * .06 * cos(tumble));
                if (fall < 1) c.shard(base, tip, .045F, 3, 0, DEEP, .9F * (1 - fall));
            }
            if (t > swap) c.ring(feet.add(0, h + .32, 0), UP, .3F * smooth(swap, swap + 6, t), .05F, 0, TWO_PI, HALO, .75F * out);
            return;
        }
        // The cracks run back down into the ground.
        float recede = smooth(0, swap - 2, t);
        if (recede < 1)
            for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + hash(seed, i + 12);
                Vec3 base = feet.add(cos(ang) * .32, .05, sin(ang) * .32);
                Vec3 top = base.add(0, .2 + 1.6 * (1 - recede), 0);
                c.bolt(base, top, seed + i + (int) (t / 3), .1F, .03F, i % 2 == 0 ? CRIMSON : DEEP, .7F * (1 - recede));
            }
        // Gold climbs it from the feet to the head.
        float climb = smooth(0, swap, t);
        if (t < swap + 4) {
            float fade = 1 - smooth(swap, swap + 4, t);
            Vec3 at = feet.add(0, (h + .2) * climb, 0);
            c.ring(at, UP, .62F, .14F, 0, TWO_PI, GOLD, .35F * fade);
            c.ring(at, UP, .62F, .03F, 0, TWO_PI, CORE, .85F * fade);
            c.helix(feet, (h + .3F) * climb, .7F, .4F, 2, t * .3F, .05F, GOLD, .6F * fade, 28);
            c.helix(feet, (h + .3F) * climb, .7F, .4F, 2, t * .3F + Mth.PI, .03F, p, .5F * fade, 28);
        }
        // The flash the body changes under.
        float flash = smooth(swap - 4, swap, t) * (1 - smooth(swap, swap + 10, t));
        if (flash > 0) {
            c.glow(feet.add(0, 1, 0), 2.6F * flash + .2F, GOLD, .85F * flash);
            c.glow(feet.add(0, 1, 0), 1.5F * flash, CORE, .95F * flash);
        }
        if (t > swap) {
            Vec3 head = feet.add(0, h + .32, 0);
            float form = smooth(swap, swap + 6, t);
            c.ring(head, UP, .3F * form, .03F, 0, TWO_PI, GOLD, .8F * out);
            c.glow(head, .5F, GOLD, .25F * out);
            float wave = smooth(swap + 2, life, t);
            c.ring(ground, UP, .5F + 5.5F * wave, .2F, 0, TWO_PI, GOLD, .3F * (1 - wave));
            c.ring(ground, UP, .5F + 5.5F * wave, .03F, 0, TWO_PI, CORE, .7F * (1 - wave));
        }
    }
}
