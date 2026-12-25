package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.SealSpires;
import com.jayptucker.heroesevolved.endgame.SpireGeometry;
import com.jayptucker.heroesevolved.endgame.SpireView;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The tower crystals' part in the Living Seal's fight (endgame/SealSpires): what every standing crystal gives the Dragon,
 * running to it along a thread anyone can follow back to its pillar; the two linked pillars' domes, the Ability Dampener's
 * own look ({@link DampenerArt#dome}); and the strand that ties their two crystals together, which burns down like a fuse
 * from one to the other while there is still time to break the second.
 */
final class SpireArt {
    /** What the crystals give (rose), what ties the two together (pale violet), and what a dome is made of. */
    private static final float[] GIVES = rgb(0xFF8FD8), TIES = rgb(0xC9A6FF), LATE = rgb(0xFF5A6E), GLASS = rgb(0x6E4BA8), HUM = rgb(0xBFE3DC), DUST = rgb(0xB9B48A);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** The crystals standing on this client, looked for twice a second. */
    private static List<EndCrystal> crystals = List.of();
    private static long looked = -1;
    private static Object in;

    private SpireArt() {}

    // ------------------------------------------------------------------ all fight long

    static void field(Canvas c, EndView v, float alpha) {
        if (v.stage() != EndBattle.DRAGON) return;
        SpireView s = v.spires();
        mending(c, v, s, alpha);
        for (int i = 0; i < s.tops().size(); i++) {
            int state = s.state(i);
            Vec3 top = s.tops().get(i);
            if (state == SpireGeometry.DOMED)
                DampenerArt.dome(c, SpireGeometry.heart(top), (float) SpireGeometry.DOME, HALF_PI + .14F, top.add(0, .04, 0), alpha, 2.4F);
            if (state == SpireGeometry.DOMED || state == SpireGeometry.OPEN) up(c, s.feet().get(i), (float) (top.y - s.feet().get(i).y) + 4, alpha, 40 + i);
        }
        if (s.tops().size() == 2 && s.state(0) != SpireGeometry.GONE && s.state(1) != SpireGeometry.GONE && s.state(0) != SpireGeometry.NONE && s.state(1) != SpireGeometry.NONE) tie(c, v, s, alpha);
    }

    /** The way up to a flat top: an altar's updraft, with the strand's own light on the ground it starts from and rings of it climbing, so it can be found from across the island. */
    private static void up(Canvas c, Vec3 foot, float high, float alpha, int seed) {
        if (foot.distanceToSqr(c.camera()) > 110 * 110) return;
        EndBattleArt.updraft(c, foot, alpha, seed, high);
        if (!c.glow()) return;
        float time = c.time(), r = (float) SpireGeometry.LIFT_RADIUS;
        c.ring(foot.add(0, .06, 0), UP, r, .16F, 0, TWO_PI, TIES, alpha * (.55F + .2F * sin(time * .09F)));
        int rings = EndBattleArt.minimal() ? 2 : 4;
        for (int i = 0; i < rings; i++) {
            float k = frac(time * .009F + i / (float) rings);
            c.ring(foot.add(0, .1 + k * (high - 1), 0), UP, r * (1 - .28F * k), .10F, 0, TWO_PI, TIES, alpha * .75F * smooth(0, .08F, k) * (1 - smooth(.7F, 1, k)));
        }
    }

    /** From every crystal that stands, a thread to the Dragon with what mends it running along it: the linked two give the most. */
    private static void mending(Canvas c, EndView v, SpireView s, float alpha) {
        if (!(c.level.getEntity(v.dragon()) instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon)) return;
        long now = c.level.getGameTime();
        if (in != c.level || Math.abs(now - looked) >= 10) {
            in = c.level;
            looked = now;
            crystals = List.copyOf(c.level.getEntitiesOfClass(EndCrystal.class, new AABB(EndGeometry.center(v.floor()), EndGeometry.center(v.floor())).inflate(60, 70, 60)));
        }
        Vec3 chest = SealBody.point(SealBody.Point.CHEST);
        if (chest == null) chest = dragon.getPosition(c.partial()).add(0, 2, 0);
        float time = c.time();
        for (EndCrystal crystal : crystals) {
            if (crystal.isRemoved()) continue;
            boolean linked = false;
            for (Vec3 top : s.tops()) if (crystal.position().distanceToSqr(top) < 16) linked = true;
            Vec3 from = crystal.position().add(0, 1.4, 0), way = chest.subtract(from);
            float seed = positiveModulo(crystal.getId() * .137F, 1), big = linked ? 1.9F : 1;
            int n = 18;
            Vec3[] l = new Vec3[n]; float[] w = new float[n], a = new float[n];
            for (int i = 0; i < n; i++) {
                float k = i / (n - 1F), belly = sin(k * PI);
                l[i] = from.add(way.scale(k)).add(sin(time * .05F + k * 5 + seed * 6) * .5 * belly, -way.length() * .05 * belly, cos(time * .043F + k * 4 + seed * 6) * .5 * belly);
                // It goes toward the Dragon in long slow swells.
                float swell = sin((k * 2.2F - time * .028F + seed) * TWO_PI);
                w[i] = (.13F + .08F * Math.max(0, swell)) * big;
                a[i] = alpha * (.26F + .48F * Math.max(0, swell)) * (linked ? 1.2F : 1);
            }
            Radiance.plasma(c, l, w, a, GIVES, .22F, .35F, seed);
            int beads = EndBattleArt.minimal() ? 1 : linked ? 5 : 3;
            for (int b = 0; b < beads; b++) {
                float k = frac(time * .011F + seed + b / (float) beads);
                Vec3 at = along(l, k);
                Radiance.glow(c, at, (.38F + .22F * k) * big, GIVES, alpha * smooth(0, .06F, k) * (1 - smooth(.94F, 1, k)), .7F, .3F, seed + b * .3F);
            }
        }
    }
    private static Vec3 along(Vec3[] l, float k) {
        float at = clamp(k, 0, 1) * (l.length - 1);
        int i = Math.min(l.length - 2, (int) at);
        return l[i].lerp(l[i + 1], at - i);
    }

    /** The strand between the two linked crystals, over the middle of the island: whole while both stand, and a fuse once one has gone. */
    private static void tie(Canvas c, EndView v, SpireView s, float alpha) {
        // From the one that still stands (or the first) to the other.
        int from = s.state(0) == SpireGeometry.BROKEN ? 1 : 0;
        Vec3 a = SpireGeometry.heart(s.tops().get(from)).add(0, 1.4, 0), b = SpireGeometry.heart(s.tops().get(1 - from)).add(0, 1.4, 0);
        boolean burning = s.together() >= 0;
        float left = burning ? clamp((s.together() - v.clock() - EndClientState.since(c.partial())) / Math.max(1, s.window()), 0, 1) : 1, burnt = 1 - left;
        float[] tint = burning ? mix(TIES, LATE, .35F + .65F * burnt) : TIES;
        float time = c.time();
        int n = 40;
        for (int strand = 0; strand < 2; strand++) {
            Vec3[] l = new Vec3[n]; float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                float k = i / (n - 1F), belly = sin(k * PI), turn = k * 26 + strand * PI - time * .03F;
                l[i] = a.lerp(b, k).add(0, 7 * belly + sin(turn) * .32 * Math.min(1, belly * 3), 0).add(EndBattleArt.perpendicular(b.subtract(a)).scale(cos(turn) * .32 * Math.min(1, belly * 3)));
                w[i] = burning ? .24F : .12F;
                al[i] = alpha * (burning ? k < burnt ? .06F : .85F : .34F + .12F * sin(time * .06F + k * 9));
            }
            Radiance.plasma(c, l, w, al, tint, .2F, burning ? .7F : .4F, .2F + strand * .5F);
            if (burning && strand == 0) {
                Vec3 at = along(l, burnt);
                float beat = .8F + .2F * sin(time * (.5F + burnt));
                Radiance.glow(c, at, 2.4F * beat, tint, alpha, .9F, .4F, .3F);
                Radiance.lamp(c, at, 14, tint, alpha * beat, false, 0, .3F);
                if (!EndBattleArt.minimal()) InheritanceArt.sparks(c, at, new Vec3(0, -.4, 0), time % 12, 12, 8, .22F, tint, (int) (time / 12));
                // Where it is going: the broken crystal coming together again.
                Radiance.glow(c, b, .4F + 1.3F * burnt, tint, alpha * (.25F + .6F * burnt), .5F, .5F, .8F);
                Radiance.halo(c, b, UP, 2.6F - 1.8F * burnt, .09F, tint, alpha * (.3F + .5F * burnt), 0, .2F, .6F);
            }
        }
    }
    private static float[] mix(float[] a, float[] b, float k) { return new float[]{lerp(k, a[0], b[0]), lerp(k, a[1], b[1]), lerp(k, a[2], b[2])}; }

    // ------------------------------------------------------------------ what happens once

    static void draw(Canvas c, Active a, float t) {
        Vec3 at = a.origin();
        int seed = a.seed() * 7 + (int) (at.x * 31 + at.z * 17);
        switch (a.seed() & 7) {
            // The dome comes down on the floor it stood on, and its edge runs out over it.
            case SealSpires.FALLS -> {
                float r = (float) SpireGeometry.DOME, down = clamp(t / 13, 0, 1), k = down * down, fade = 1 - smooth(8, 15, t);
                if (fade > 0) DampenerArt.sheet(c, at, r * (1 + .05F * k), r * (1 - .97F * k), fade * (1 + 1.5F * k));
                Vec3 floor = at.add(0, -.9, 0);
                if (c.glow() && t > 9 && t < 26) c.ring(floor, UP, r + 3 * easeOut((t - 9) / 17), .3F * (1 - (t - 9) / 17), 0, TWO_PI, HUM, .7F * (1 - (t - 9) / 17));
                if (t > 9 && t < 22) Refraction.halo(c, floor.add(0, 1, 0), r + 5 * easeOut((t - 9) / 13), 1.4F, .9F * (1 - (t - 9) / 13), .3F, .1F, 1 - (t - 9) / 13);
                for (int i = 0; i < 6; i++) {
                    float turn = i * TWO_PI / 6;
                    InheritanceArt.chips(c, at.add(cos(turn) * r * .8, 3 - 2.6 * k, sin(turn) * r * .8), new Vec3(cos(turn) * .5, .5, sin(turn) * .5), t - 6, 22, 5, .3F, .16F, HUM, seed + i);
                    InheritanceArt.dust(c, floor.add(cos(turn) * r, 0, sin(turn) * r), .4F, 2.6F, t - 11, 20, 4, 1.1F, t > 11 ? .3F : 0, DUST, seed + i * 5);
                }
                Radiance.lamp(c, at.add(0, 2, 0), 16, HUM, .9F * (1 - smooth(4, 24, t)), false, 0, 0);
            }
            case SealSpires.BREAKS -> {
                InheritanceArt.chips(c, at, new Vec3(0, .5, 0), t, 34, EndBattleArt.minimal() ? 12 : 28, .8F, .34F, GLASS, seed);
                InheritanceArt.sparks(c, at, new Vec3(0, .5, 0), t, 24, 40, .9F, GIVES, seed + 1);
                for (int i = 0; i < 2; i++) { float own = t - i * 4; if (own > 0 && own < 16) Refraction.halo(c, at, 9 * easeOut(own / 16), 1.4F, 1.1F * (1 - own / 16), .4F, .2F, 1 - own / 16); }
                if (t < 22) {
                    float al = 1 - t / 22;
                    for (int i = 0; i < 6; i++) Radiance.rays(c, at, new Vec3(cos(i * 1.047F + .4F), .4 * sin(i * 2.3F) + .25, sin(i * 1.047F + .4F)).normalize(), .6F, 4 + 7 * easeOut(t / 22), .18F, GIVES, al * .8F, 3, .7F, i * .19F);
                    Radiance.lamp(c, at, 26, GIVES, al, true, 0, 0);
                }
            }
            // Everything that was thrown off it goes back.
            case SealSpires.FORMS -> {
                float back = clamp(t / 12, 0, 1), after = t - 12;
                if (t < 12) for (int i = 0; i < 3; i++) Refraction.halo(c, at, (1 - frac(back + i / 3F)) * 7, 1.1F, .8F * back, .3F, .2F, back);
                InheritanceArt.chips(c, at, new Vec3(0, .5, 0), 12 - t, 12, 18, .6F, .3F, GLASS, seed);
                Radiance.glow(c, at, 2.4F * (after < 0 ? back : 1 - smooth(0, 16, after)), LATE, after < 0 ? back : 1 - smooth(0, 16, after), .8F, .3F, .4F);
                if (after > 0 && after < 16) { Refraction.halo(c, at, 8 * easeOut(after / 16), 1.2F, 1 - after / 16, .3F, .2F, 1 - after / 16); InheritanceArt.sparks(c, at, new Vec3(0, .3, 0), after, 18, 24, .5F, LATE, seed + 2); }
                Radiance.lamp(c, at, 22, LATE, after < 0 ? back : 1 - smooth(0, 18, after), false, 0, 0);
            }
            // A shot stopped at the dome: the rings it leaves close and go out, as all of a dampener's do.
            case SealSpires.STOPS -> {
                Vec3 out = at.subtract(a.target()).lengthSqr() < 1e-4 ? UP : at.subtract(a.target()).normalize();
                if (c.glow()) for (int i = 0; i < 3; i++) {
                    float own = clamp((t - i * 2) / 12, 0, 1);
                    if (own > 0 && own < 1) c.ring(at, out, 1.7F * (1 - own) + .05F, .07F, 0, TWO_PI, HUM, .9F * (1 - own * own));
                }
                Radiance.glow(c, at, .7F * (1 - smooth(0, 9, t)), HUM, 1 - smooth(0, 9, t), .6F, .2F, .1F);
                InheritanceArt.chips(c, at, out, t, 12, 5, .3F, .08F, HUM, seed);
            }
            default -> {}
        }
    }
}
