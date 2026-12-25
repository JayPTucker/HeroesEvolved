package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.*;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What both End fights share: the altars and the updrafts beside them, a fighter pouring their power into an altar, what
 * lands on the ground and rolls along it, and the way home. The Dragon's own moves are {@link SealArt}'s, Sylar's are
 * {@link InheritanceArt}'s. All of it is broken ground, fire, air and light: nothing here is a sign or a ring on the floor.
 */
final class EndBattleArt {
    private static final float[] GOLD = rgb(0xFFD58A), AIR = rgb(0xA9D8FF), HOME = rgb(0x7BE8F4), DUST = rgb(0xB9B48A);
    private static final Set<Piece> FIELD = Set.of(Piece.END_BATTLE_FIELD), CHANNEL = Set.of(Piece.END_BATTLE_CHANNEL);
    private static final BlockState STONE = Blocks.END_STONE.defaultBlockState();

    private EndBattleArt() {}

    static void draw(Canvas c, Active a, float t) {
        float alpha = Math.min(smooth(0, 2, t), 1 - smooth(a.piece().ticks - 4, a.piece().ticks, t));
        switch (a.piece()) {
            case END_BATTLE_FIELD -> { if (!SetPieceClient.superseded(a, FIELD, c.level.getGameTime())) field(c, a, alpha); }
            case END_BATTLE_CHANNEL -> { if (!SetPieceClient.superseded(a, CHANNEL, c.level.getGameTime())) channel(c, a, alpha); }
            case END_BATTLE_REFUGE -> { if (!SetPieceClient.superseded(a, Piece.END_BATTLE_REFUGE, c.level.getGameTime())) gate(c, a.origin(), alpha, c.time()); }
            case END_BATTLE_PHASE -> phase(c, a, t);
            case END_BATTLE_IMPACT -> impact(c, a, t);
            case END_BATTLE_WAVE -> wave(c, a, t);
            case END_BATTLE_POOL -> pool(c, a, t);
            case END_BATTLE_BOLT -> bolt(c, a, alpha);
            default -> {}
        }
    }

    /** The altars, the updrafts beside them, and in the first fight the Dragon itself. */
    private static void field(Canvas c, Active a, float alpha) {
        EndView v = EndClientState.view();
        if (!v.active() || v.stage() == EndBattle.VICTORY) return;
        if (a.bound(c) instanceof EnderDragon dragon) SealArt.body(c, dragon, v, alpha);
        if (a.bound(c) instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity him && him.supercharged()) FreeEnergyArt.held(c, him, 1);
        for (int i = 0; i < v.anchors().size(); i++) {
            Vec3 focus = v.anchors().get(i);
            if (v.inheritance()) altar(c, focus, clamp(v.charge() / EndTuning.CHANNEL_TICKS, 0, 1), alpha, i);
            updraft(c, focus.add(6, -3.4, 0), alpha, i, 20);
        }
        SpireArt.field(c, v, alpha);
    }
    /** An altar anyone can pour a power into: a flame standing in its cage, taller and whiter the more is in it. */
    private static void altar(Canvas c, Vec3 at, float full, float alpha, int i) {
        float time = c.time() + i * 37, high = .9F + 1.5F * full;
        Vec3[] l = new Vec3[8]; float[] w = new float[8], al = new float[8];
        for (int j = 0; j < 8; j++) {
            float u = j / 7F;
            l[j] = at.add(sin(time * .13F + u * 4) * .12 * u, -.45 + high * u, cos(time * .11F + u * 5) * .12 * u);
            w[j] = (.30F + .16F * full) * (float) Math.pow(1 - u, .6) * smooth(-.2F, .25F, u) + .02F;
            al[j] = alpha * (1 - u * u) * smooth(0, .1F, u + .03F);
        }
        Radiance.plasma(c, l, w, al, GOLD, .5F, .45F + .5F * full, i * .23F);
        Radiance.lamp(c, at.add(0, .3, 0), 5 + 6 * full, GOLD, (.35F + .6F * full) * alpha * (.92F + .08F * sin(time * .5F)), false, 0, i * .2F);
    }
    /** Air that goes up and takes you with it: a soft shaft with bits of the island riding it. */
    static void updraft(Canvas c, Vec3 at, float alpha, int n, float high) {
        if (at.distanceToSqr(c.camera()) > 90 * 90) return;
        Radiance.column(c, at, at.add(0, high, 0), 1.5F, 1.9F, .20F * alpha, 0, AIR, 1.6F, n * .3F);
        int bits = minimal() ? 5 : 12;
        for (int i = 0; i < bits; i++) {
            float k = (c.time() * (.010F + .006F * hash(n, i)) + hash(n, i + 40)) % 1, ang = i * 2.399F + k * 9, r = .5F + 1.1F * hash(n, i + 80), s = (.05F + .09F * hash(n, i + 120)) * smooth(0, .08F, k) * (1 - smooth(.85F, 1, k));
            Vec3 p = at.add(cos(ang) * r, .2 + k * (high - 1), sin(ang) * r);
            if (c.solid() && s > .01F) c.block(STONE, p, s, s, s, ang * 2, k * 14, ang);
        }
        if (c.soft()) {
            var shade = Shades.smoke(c, DUST, 0);
            for (int i = 0; i < 3; i++) {
                float k = (c.time() * .012F + i / 3F) % 1, ang = i * 2.1F + k * 3;
                c.cloud(at.add(cos(ang) * 1.1, .3 + k * 5, sin(ang) * 1.1), .5F + k, .5F + k * .6F, .5F + k, i, ang, .13F * alpha * sin(k * PI), shade);
            }
        }
    }

    /** Someone pouring their power into an altar: it runs out of both their hands into the flame, in their own colour. */
    private static void channel(Canvas c, Active a, float alpha) {
        if (!(a.bound(c) instanceof LivingEntity player)) return;
        float[] tint = rgb(MimicColors.color(a.seed() & 31));
        float full = clamp((a.seed() >>> 5) / (float) EndTuning.CHANNEL_TICKS, 0, 1);
        for (int h = 0; h < 2; h++) {
            Vec3 hand = PortalArt.hand(c, player, a.target(), h == 1), way = a.target().subtract(hand), side = perpendicular(way);
            Vec3[] l = new Vec3[14]; float[] w = new float[14], al = new float[14];
            for (int i = 0; i < 14; i++) {
                float k = i / 13F;
                l[i] = hand.add(way.scale(k)).add(side.scale(sin(k * PI) * (h == 0 ? -.45 : .45) + sin(k * 9 - c.time() * .5F + h) * .07 * sin(k * PI))).add(0, sin(k * PI) * .25, 0);
                w[i] = .07F + (.05F + .10F * full) * k;
                al[i] = alpha * (.45F + .55F * Math.max(0, sin((k * 3 - c.time() * .11F + h * .5F) * TWO_PI)));
            }
            Radiance.plasma(c, l, w, al, tint, .3F, .5F + .4F * full, h * .4F);
            Radiance.glow(c, hand, .2F + .1F * full, tint, alpha, .7F, .4F, h);
        }
        Radiance.lamp(c, a.target(), 5 + 5 * full, tint, .7F * alpha, false, 0, .3F);
    }

    /** A phase over: whatever holds it in gives, and the whole island feels it go. */
    private static void phase(Canvas c, Active a, float t) {
        Vec3 at = a.at(c).add(0, 1.4, 0);
        float[] tint = SealArt.light();
        if (t < 16) {
            float k = easeOut(t / 16);
            Refraction.halo(c, at, 1 + 17 * k, 1.1F, 1 - k, .5F, .25F, 1 - k);
            Radiance.lamp(c, at, 26, tint, 1 - k, true, 0, .4F);
        }
        InheritanceArt.dust(c, ground(c, at), 2, 15, t, 50, 26, 1.5F, .4F, DUST, 7);
    }

    /** Something heavy, or something thrown, comes down: slabs of the island round it if it hit the island, sparks if not. */
    private static void impact(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        float[] tint = a.seed() == 7 ? GOLD : SealArt.light();
        int seed = (int) (at.x * 41 + at.z * 23);
        Vec3 floor = ground(c, at);
        if (at.y - floor.y < 1.6) { InheritanceArt.impact(c, floor, a.scale(), t, 24, tint, seed, 1); return; }
        InheritanceArt.sparks(c, at, new Vec3(0, .3, 0), t, 14, 22, .5F, tint, seed);
        if (t >= 9) return;
        float k = easeOut(t / 9);
        Refraction.halo(c, at, a.scale() * (.2F + k), .8F, 1 - k, .5F, .25F, 1 - k);
        Radiance.glow(c, at, a.scale() * (.4F + .3F * k), tint, 1 - k, .8F, .8F, seed * .1F);
        Radiance.lamp(c, at, a.scale() * 3, tint, 1 - k, true, 0, .3F);
    }

    /**
     * The ground itself going out in a lip from under a blow of its wings or a landing: the server's own radius
     * ({@link SealGeometry#WAVE_SPEED}), and no higher than can be jumped. The front is the highest; it settles behind.
     */
    private static void wave(Canvas c, Active a, float t) {
        float r = (float) (t * SealGeometry.WAVE_SPEED), most = (float) SealGeometry.BUFFET_REACH;
        int seed = (int) (a.origin().x * 13 + a.origin().z * 7);
        if (c.solid()) for (int row = 0; row < 4; row++) {
            float at = r - row * 1.25F, up = new float[] {.85F, 1, .55F, .2F}[row] * smooth(0, 3, at) * (1 - smooth(most - 1, most + 1.5F, r - row * .4F));
            if (at < 1 || at > most || up <= .02F) continue;
            int n = Math.min(minimal() ? 30 : 84, (int) (at * TWO_PI / 1.25F));
            for (int i = 0; i < n; i++) {
                float h = hash(seed + row, i), ang = (i + .35F * h + row * .5F) * TWO_PI / n, s = .42F + .22F * h;
                Vec3 p = ground(c, a.origin().add(cos(ang) * at, 0, sin(ang) * at)).add(0, s * (up * 1.25 - .75), 0);
                c.block(STONE, p, s * .8F, s * .7F, s * 1.1F, ang, 0, (row == 0 ? .55F : row == 1 ? .15F : -.3F) * up);
            }
        }
        if (r > most + 5) return;
        float gone = 1 - smooth(most - 2, most + 5, r);
        // Light and air under the lip, and the dust it leaves.
        int n = 48;
        Vec3[] l = new Vec3[n + 1]; float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n;
            l[i] = ground(c, a.origin().add(cos(ang) * Math.min(r, most), 0, sin(ang) * Math.min(r, most))).add(0, .12, 0);
            w[i] = .5F; al[i] = gone * .75F * (.55F + .45F * hash(seed, i % n)) * smooth(0, 2, t);
        }
        Radiance.plasma(c, l, w, al, SealArt.light(), .6F, .45F, seed * .1F);
        if (c.soft()) {
            var shade = Shades.smoke(c, DUST, 0);
            int puffs = minimal() ? 14 : 34;
            for (int i = 0; i < puffs; i++) {
                float ang = (i + hash(seed, i + 60)) * TWO_PI / puffs, back = Math.min(r, most) - 1.5F - 2.5F * hash(seed, i + 90), s = .5F + .5F * hash(seed, i + 30);
                if (back < .5F) continue;
                c.cloud(ground(c, a.origin().add(cos(ang) * back, 0, sin(ang) * back)).add(0, s * .7, 0), s, s * .8F, s, i, ang + t * .03F, .34F * gone, shade);
            }
        }
    }

    /** Its breath lying on the ground and burning, as long as it does. */
    private static void pool(Canvas c, Active a, float t) {
        float life = Math.max(1, a.seed());
        if (t > life) return;
        InheritanceArt.burning(c, a.origin(), a.scale() * (.7F + .3F * smooth(0, 6, t)), smooth(0, 4, t) * (1 - smooth(life - 14, life, t)), t, SealArt.light(), SealArt.BREATH, (float) floorMod((int) (a.origin().x * 7 + a.origin().z * 3), 50) * .02F, true);
    }
    private static int floorMod(int a, int b) { return Math.floorMod(a, b); }

    /** A splinter of its own hide on its way down, burning; one a fighter turned round burns gold. */
    private static void bolt(Canvas c, Active a, float alpha) {
        Entity body = a.bound(c);
        Vec3 at = a.at(c), v = body == null ? a.origin().subtract(a.target()) : body.getDeltaMovement(), way = v.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : v.normalize();
        float[] tint = a.seed() == 7 ? GOLD : SealArt.light();
        SealArt.splinter(c, at, way, 1.7F, alpha, tint);
        Vec3[] l = new Vec3[7]; float[] w = new float[7], al = new float[7];
        for (int i = 0; i < 7; i++) { float k = i / 6F; l[i] = at.subtract(way.scale(.6 + 6.5 * k)).add(sin(c.time() * .8F + k * 5) * .08 * k, 0, cos(c.time() * .7F + k * 5) * .08 * k); w[i] = .5F * (1 - k) + .03F; al[i] = alpha * (1 - k) * .9F; }
        Radiance.plasma(c, l, w, al, tint, .5F, .7F, a.entity() * .11F);
        Radiance.lamp(c, at, 9, tint, .6F * alpha, false, 0, .1F);
    }

    /** The way home, out on its own rock: a tear with a lit edge, and the air in it bent. */
    private static void gate(Canvas c, Vec3 at, float alpha, float time) {
        int n = 40;
        Vec3[] l = new Vec3[n + 1]; float[] w = new float[n + 1], al = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n, wob = 1 + .05F * sin(ang * 3 + time * .07F);
            l[i] = at.add(cos(ang) * 1.15 * wob, sin(ang) * 1.8 * wob, 0);
            w[i] = .16F + .05F * sin(ang * 5 - time * .11F); al[i] = alpha;
        }
        Refraction.halo(c, at, 1.3F, 1, .8F * alpha, .4F, .2F, alpha);
        Radiance.plasma(c, l, w, al, HOME, .45F, .6F, .3F);
        Radiance.glow(c, at, 1.4F, HOME, .28F * alpha, .1F, .9F, .6F);
        Radiance.lamp(c, at, 9, HOME, .5F * alpha, false, 0, .2F);
    }

    // ------------------------------------------------------------------ shared by the End's drawings

    /** {@code at} on the ground there. */
    /** The ground under (or a step or two over) {@code at}. A pillar's top isn't it: what runs past the foot of one stays at the foot. */
    static Vec3 ground(Canvas c, Vec3 at) {
        double top = EndGeometry.waveHeight(c.level, at.x, at.z, at.y);
        return new Vec3(at.x, (top > at.y + 6 ? at.y : top) + .02, at.z);
    }
    static Vec3 perpendicular(Vec3 way) { Vec3 side = way.cross(new Vec3(0, 1, 0)); return side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize(); }
    static boolean minimal() { return net.minecraft.client.Minecraft.getInstance().options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL; }
}
