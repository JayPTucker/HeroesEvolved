package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.endgame.*;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import com.jayptucker.heroesevolved.entity.client.SealBody.Point;
import com.jayptucker.heroesevolved.motion.Beats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.InheritanceArt.*;
import static net.minecraft.util.Mth.*;

/**
 * The Living Seal (the End's Dragon; endgame/SealFight), everything it does to the island. One idea: it is too big for the
 * place it is chained in. Where a blow will land the ground splits and its light comes up out of the crack, further open the
 * nearer it is ({@link Radiance#rift}); when it lands, the same ground is thrown up, and the crack cools. Its fire leaves the
 * jaws the player sees ({@link SealBody}), its chains are links of iron from the altars to the plates they hold, and nothing
 * is a sign or a ring laid on the floor.
 *
 * <p>A warning carries on into its own blow, so the server sends one piece for both, and both run on the Dragon's clock.</p>
 */
final class SealArt {
    static final float[] SEAL = rgb(0xA78AF2), ROOM = rgb(0xA6F3E8), FRACTURE = rgb(0xF0F2DC), EMBER = rgb(0xFF5A32),
            VOID = rgb(0x1B1030), BREATH = rgb(0xD35BFF), GOLD = rgb(0xFFD58A), WHITE = {1, 1, 1};
    /** The light in it: violet while the chains hold it, hotter with each phase, and fire at the last. */
    private static final float[][] LIGHT = {rgb(0xB04CFF), rgb(0xE244E4), rgb(0xFF6426)};
    private static final float[] FLAME = rgb(0xFFB347);
    private static final float[] SMOKE = rgb(0x2A1B3A), DUST = rgb(0xB9B48A), IRON = rgb(0x565064), WIND = rgb(0xD9D3C2);
    private static final BlockState STONE = Blocks.END_STONE.defaultBlockState(), WEEPING = Blocks.CRYING_OBSIDIAN.defaultBlockState(), OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState();
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SealArt() {}

    static float[] light() { return LIGHT[clamp(EndClientState.view().phase(), 1, 3) - 1]; }

    /** The other colour in its fire. */
    private static float[] breath() { return EndClientState.view().phase() >= 3 ? FLAME : BREATH; }

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case END_SEAL_WARNING -> warning(c, a, t);
            case END_SEAL_KEY -> key(c, a, t);
            case END_SEAL_CRACK -> crack(c, a, t);
            case END_SEAL_SHATTER -> shatter(c, a, t);
            case END_SEAL_SPARED -> spared(c, a, t);
            case END_SEAL_SWEEP -> sweep(c, a, t);
            case END_SEAL_UNDER -> under(c, a, t);
            case END_SEAL_CURTAIN -> curtain(c, a, t);
            case END_SEAL_FISSURE -> fissure(c, a, t);
            case END_SHACKLE -> shackle(c, a, t);
            case END_SHACKLE_ENDS -> shackleEnds(c, a, t);
            default -> {}
        }
    }

    /** Whether {@code a}, a warning of the Dragon's, never comes now that it has been broken off at this tick: what has already left it still lands. */
    static boolean calledOff(Active a, Entity dragon) {
        if (a.piece() == com.jayptucker.heroesevolved.styles.Piece.END_SEAL_SWEEP || a.piece() == com.jayptucker.heroesevolved.styles.Piece.END_SEAL_CURTAIN) return true;
        if (a.piece() != com.jayptucker.heroesevolved.styles.Piece.END_SEAL_WARNING || SealFight.seedRole(a.seed()) == 1) return false;
        int fill = SealFight.seedFill(a.seed());
        float t = a.age(0);
        Move move = SealFight.seedMove(a.seed());
        if (move == null || t >= fill) return false;
        return switch (move) {
            case STARFALL -> t < fill - SealGeometry.UNMAKING_FALLS;
            case MAELSTROM -> a.scale() < 5 || t < fill - SealGeometry.MAEL_CIRCLE - SealGeometry.MAEL_BURST;
            case UNDERTOW -> dragon == null || dragon.getY() > a.origin().y - 4;
            default -> true;
        };
    }

    // =====================================================================================================
    // Helpers
    // =====================================================================================================

    private static Vec3 ground(Canvas c, Vec3 at) { return EndBattleArt.ground(c, at); }
    private static Vec3 flat(Vec3 v) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }
    private static int salt(Vec3 at) { return (int) (at.x * 31 + at.z * 17); }
    private static Vec3 point(Canvas c, Active a, Point p, Vec3 or) { Vec3 at = SealBody.point(p); return at != null ? at : or; }
    private static boolean few() { return EndBattleArt.minimal(); }

    /** Grit lifting off a place about to go: {@code k} from none to all of it. */
    private static void lift(Canvas c, Vec3 at, double r, float k, int n) {
        if (k <= 0 || !c.soft() || few()) return;
        var shade = Shades.smoke(c, DUST, 0);
        for (int i = 0; i < n; i++) {
            float ang = (float) at.x, h = hash(salt(at), i);
            double d = r * Math.sqrt((i + .5) / n);
            Vec3 p = ground(c, at.add(cos(ang + i * 2.399F) * d, 0, sin(ang + i * 2.399F) * d)).add(0, .15 + k * (.4 + h), 0);
            float s = (.25F + .35F * h) * k + .08F;
            c.cloud(p, s, s * .7F, s, i, ang + i, .24F * k, shade);
        }
    }
    /** Dust running over the ground: {@code k} 0 to 1 along from {@code r0} to {@code r1} blocks from {@code at}, in a slice {@code half} either side of {@code way}. */
    private static void blown(Canvas c, Vec3 at, Vec3 way, float half, double r0, double r1, float k, int n, float size, float alpha, int seed) {
        if (!c.soft() || k <= 0 || k >= 1) return;
        if (few()) n /= 2;
        var shade = Shades.smoke(c, DUST, 0);
        float fade = alpha * smooth(0, .12F, k) * (1 - smooth(.5F, 1, k));
        for (int i = 0; i < n; i++) {
            float h = hash(seed, i * 3), ang = ((i + h) / n * 2 - 1) * half;
            double r = lerp(k, r0, r1) * (.82 + .3 * hash(seed, i * 3 + 1));
            float s = size * (.6F + .9F * k) * (.6F + .7F * hash(seed, i * 3 + 2));
            Vec3 p = ground(c, at.add(way.yRot(ang).scale(r)));
            c.cloud(p.add(0, s * .5, 0), s, s * .65F, s, i, ang + k * 3, fade, shade);
        }
    }

    /** Where along its way a flame that left the jaws {@code s} ticks into the breath is going. */
    private interface Aim { Vec3 at(float s, int id); }

    /**
     * Its fire: billows that leave the jaws where they were when each one left, fly {@code reach} blocks, roll along the
     * ground and close over in their own smoke. {@code live} is how long it breathes, {@code speed} blocks a tick.
     */
    private static void fire(Canvas c, Vec3 mouth, Aim aim, float reach, float t, float live, float speed, float from, float grow, float every, float[] tint) {
        if (!c.soft()) return;
        if (few()) every *= 2;
        float fly = reach / speed;
        var smoke = Shades.smoke(c, SMOKE, 0);
        for (float s = Math.max(0, (float) Math.ceil((t - fly - 8) / every) * every); s < Math.min(t, live); s += every) {
            float own = t - s;
            int id = Math.round(s / every);
            Vec3 way = aim.at(s, id), start = SealBody.was(Point.MOUTH, own);
            if (start == null) start = mouth;
            double gone = Math.min(own * speed, reach + (own - fly) * .3F);
            float k = (float) (gone / reach), size = from + grow * k, late = smooth(fly * .8F, fly + 8, own);
            Vec3 p = start.add(way.scale(gone));
            double floor = ground(c, p).y + size * .5;
            if (p.y < floor) p = new Vec3(p.x, floor, p.z);
            p = p.add((hash(id, 1) - .5) * size * .8, (hash(id, 2) - .3) * size * .4, (hash(id, 3) - .5) * size * .8);
            float burning = 1 - smooth(.6F, 1.05F, k), al = 1 - late;
            if (burning > 0) {
                Vec3 back = p.subtract(way.scale(size * 1.7)), front = p.add(way.scale(size)).add(0, (hash(id, 4) - .3) * size * .5, 0);
                Radiance.plasma(c, new Vec3[] {back, p, front}, new float[] {size * .5F, size * 1.05F, size * .5F}, new float[] {0, .55F * burning * al, 0},
                        id % 3 == 0 ? breath() : tint, .55F, .9F - .7F * k, id * .137F);
            }
            if (k > .45F && id % 2 == 0) c.cloud(p.add(0, size * .4, 0), size * .9F, size * .65F, size * .9F, id, id * 1.3F + own * .1F, .34F * smooth(.45F, .95F, k) * al, smoke);
        }
        if (t < live + 2) {
            float on = smooth(0, 2, t) * (1 - smooth(live - 1, live + 2, t));
            Radiance.glow(c, mouth, 1.5F, tint, on, .9F, .4F, .1F);
            Radiance.lamp(c, mouth.add(aim.at(t, 0).scale(reach * .5)), reach * 1.1F, tint, .9F * on, true, 0, .4F);
        }
    }

    /** Points every {@code step} along {@code line}. */
    private static Vec3[] even(Vec3[] line, double step) {
        List<Vec3> out = new ArrayList<>();
        out.add(line[0]);
        double left = step;
        for (int i = 1; i < line.length; i++) {
            Vec3 at = line[i - 1];
            double run = line[i].distanceTo(at);
            while (run >= left && out.size() < 160) { at = at.lerp(line[i], left / run); out.add(at); run = line[i].distanceTo(at); left = step; }
            left -= run;
        }
        return out.toArray(Vec3[]::new);
    }
    /** One link of iron, {@code size} long, lying along {@code d}: two bars and two ends, on its side or its edge. */
    private static void link(Canvas c, Vec3 at, Vec3 d, float size, boolean edge, float[] col) {
        float yaw = (float) Math.atan2(d.z, d.x), roll = (float) Math.asin(clamp(d.y, -1, 1)), bar = size * .1F, half = size * .5F, wide = size * .3F;
        if (at.distanceToSqr(c.camera()) > 60 * 60) { c.box(at, half, edge ? wide : bar, edge ? bar : wide, yaw, 0, roll, col, 1); return; }
        Vec3 side = new Vec3(-sin(yaw), 0, cos(yaw)), over = side.cross(d).normalize(), out = edge ? over : side;
        for (int s = -1; s <= 1; s += 2) {
            c.box(at.add(out.scale(s * wide)), half, bar, bar, yaw, 0, roll, col, 1);
            c.box(at.add(d.scale(s * (half - bar))), bar, edge ? wide : bar, edge ? bar : wide, yaw, 0, roll, col, 1);
        }
    }
    /** A chain along {@code line}, with light running through it: {@code lit} how much, {@code run} how far along the pulse is (below 0 for none). */
    private static void chain(Canvas c, Vec3[] line, float size, float lit, float run, float[] tint) {
        Vec3[] at = even(line, size * .74);
        int n = at.length;
        if (n < 2) return;
        if (c.solid()) for (int i = 0; i < n - 1; i++) link(c, at[i].lerp(at[i + 1], .5), at[i + 1].subtract(at[i]).normalize(), size, (i & 1) == 0, IRON);
        else if (lit > .01F) {
            float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                float k = i / (float) (n - 1), pulse = run < 0 ? 0 : 1 - Math.min(1, Math.abs(k - run) * 6);
                w[i] = size * (.22F + .3F * pulse); al[i] = lit * (.45F + .55F * pulse);
            }
            Radiance.plasma(c, at, w, al, tint, .15F, .4F, size + n * .01F);
        }
    }
    // =====================================================================================================
    // Its shackles (endgame/SealShackles)
    // =====================================================================================================

    private static final float SHACKLE_SIZE = .42F;

    /** Links shut round somebody's middle, at {@code at}: {@code on} from lying open on the ground to closed. */
    private static void cuff(Canvas c, Vec3 at, float on, float lit, float turn, float[] tint) {
        Vec3[] line = new Vec3[15];
        double r = 1.3 - .82 * on;
        for (int i = 0; i < line.length; i++) { float ang = turn + i / 14F * TWO_PI; line[i] = at.add(cos(ang) * r, -.95 * (1 - on) + .06 * sin(ang * 2), sin(ang) * r); }
        chain(c, line, SHACKLE_SIZE * .8F, lit, -1, tint);
    }

    /**
     * A chain between two of them: it comes up out of the ground round each, runs out from both, and shuts with a jolt. Then it
     * hangs between them, tighter the further apart they get and red hot just before it breaks; and its light beats faster as it
     * is about to shut on them.
     */
    private static void shackle(Canvas c, Active a, float t) {
        Entity one = a.bound(c), two = c.level.getEntity(a.seed());
        if (one == null || two == null) return;
        Vec3 from = one.getPosition(c.partial()).add(0, .95, 0), to = two.getPosition(c.partial()).add(0, .95, 0), way = to.subtract(from);
        float up = SealGeometry.SHACKLE, own = t - up, left = SealGeometry.SHACKLE_HOLDS - own;
        float[] tint = light();
        if (own < 0) {
            float on = Beats.ease(Beats.Ease.DRIVE, clamp((t - 4) / 12, 0, 1)), out = Beats.ease(Beats.Ease.DRIVE, clamp((t - 10) / (up - 10), 0, 1)) * .5F;
            for (Vec3 at : new Vec3[] {from, to}) {
                cuff(c, at, on, .4F + .6F * on, t * .12F, tint);
                Radiance.rift(c, ground(c, at), 1.5F, .6F, clamp(t / 14, 0, 1), tint, 1 - smooth(up - 6, up, t), salt(at) * .01F);
            }
            if (out > .02F) {
                chain(c, hang(c, from, from.lerp(to, out), .8, .5), SHACKLE_SIZE, .8F, 1, tint);
                chain(c, hang(c, to, to.lerp(from, out), .8, .5), SHACKLE_SIZE, .8F, 1, tint);
            }
            return;
        }
        float tight = clamp((float) (way.length() / SealGeometry.SHACKLE_SNAPS), 0, 1), strain = smooth(.6F, 1, tight), soon = smooth(50, 0, left);
        float beat = .5F + .5F * sin(own * (.18F + .5F * soon)), jolt = own < 6 ? 1 - own / 6 : 0;
        float[] hot = mix(tint, FLAME, strain);
        chain(c, hang(c, from, to, 1.7 * (1 - tight) + .05, .15 + .5 * strain * sin(t * 3) * .3), SHACKLE_SIZE, .3F + .35F * Math.max(strain, soon * beat) + .35F * jolt, soon > 0 ? positiveModulo(own * .06F, 1) : -1, hot);
        cuff(c, from, 1, .35F + .5F * Math.max(jolt, soon * beat), t * .02F, hot);
        cuff(c, to, 1, .35F + .5F * Math.max(jolt, soon * beat), -t * .02F, hot);
        if (jolt > 0) for (Vec3 at : new Vec3[] {from, to}) sparks(c, at, UP, own, 10, 10, .3F, tint, salt(at));
    }

    /** 1: it parts in the middle, and both halves whip back and drop. 2: it is hauled in from both ends to the middle, which goes off. */
    private static void shackleEnds(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target(), mid = from.lerp(to, .5);
        float[] tint = light();
        if (a.scale() < 1.5F) {
            float back = Beats.ease(Beats.Ease.DRIVE, clamp(t / 9, 0, 1)), sink = smooth(16, 29, t);
            for (int s = 0; s < 2; s++) {
                Vec3 end = s == 0 ? from : to, floor = ground(c, end.lerp(mid, .35)).add(0, .2 - .8 * sink, 0), tip = mid.lerp(floor, back).add(0, 2.2 * back * (1 - back), 0), root = end.lerp(ground(c, end).add(0, .2 - .8 * sink, 0), Beats.ease(Beats.Ease.DRIVE, clamp((t - 2) / 8, 0, 1)));
                chain(c, hang(c, root, tip, .6 * back, .4 * (1 - back)), SHACKLE_SIZE, .9F * (1 - smooth(0, 14, t)), -1, FLAME);
            }
            sparks(c, mid, UP, t, 14, 26, .5F, FLAME, 5);
            if (t < 7) Radiance.glow(c, mid, .5F + t * .08F, FLAME, 1 - t / 7, .9F, .5F, .2F);
            return;
        }
        float in = Beats.ease(Beats.Ease.DRIVE, clamp(t / 5, 0, 1));
        if (in < 1) { chain(c, hang(c, from.lerp(mid, in), to.lerp(mid, in), .1, 0), SHACKLE_SIZE, 1, -1, HOT); return; }
        float own = t - 5;
        Vec3 floor = ground(c, mid);
        Radiance.rift(c, floor, 2.6F, 0, 1 + own / 18, tint, 1 - smooth(12, 24, own), .4F);
        if (own < 9) Radiance.glow(c, mid, 1.1F + .1F * own, tint, 1 - own / 9, .9F, .7F, .6F);
        c.ring(floor.add(0, .12, 0), UP, .4F + 3.4F * easeOut(clamp(own / 12, 0, 1)), .3F * (1 - clamp(own / 12, 0, 1)), 0, TWO_PI, HOT, 1 - smooth(4, 12, own));
        sparks(c, mid, UP, own, 16, 34, .55F, tint, 11);
    }

    /** How far off the ground the middle of a link is when its chain lies there. */
    private static final float LIES = .4F;
    /** From {@code from} to {@code to}, hanging {@code sag} deep; what would be under the ground lies on it, a point every block so that it goes over each step. */
    private static Vec3[] hang(Canvas c, Vec3 from, Vec3 to, double sag, double sway) {
        Vec3 side = EndBattleArt.perpendicular(to.subtract(from));
        Vec3[] line = new Vec3[Math.clamp((int) Math.ceil(from.distanceTo(to)), 24, 90) + 1];
        for (int i = 0; i < line.length; i++) {
            float k = i / (line.length - 1F), belly = 4 * k * (1 - k);
            Vec3 p = from.lerp(to, k).add(0, -sag * belly, 0).add(side.scale(sway * belly * sin(c.time() * .11F + k * 4)));
            // (Over the edge of a step, not through it.)
            Vec3 on = flat(to.subtract(from)).scale(.45);
            double floor = Math.max(ground(c, p).y, Math.max(ground(c, p.add(on)).y, ground(c, p.subtract(on)).y)) + LIES;
            line[i] = p.y < floor && floor < from.y + 4 && k > .02F ? new Vec3(p.x, floor, p.z) : p;
        }
        return line;
    }

    // =====================================================================================================
    // Marks, and the blows they turn into
    // =====================================================================================================

    private static void warning(Canvas c, Active a, float t) {
        Move move = SealFight.seedMove(a.seed());
        if (move == null || t < 0) return;
        boolean now = SealFight.seedRole(a.seed()) == 1;
        int fill = now ? 0 : Math.max(1, SealFight.seedFill(a.seed()));
        float after = t - fill, p = clamp(t / Math.max(1, fill), 0, 1);
        if (after > 44) return;
        float alpha = now ? 1 : smooth(0, 3, t);
        // The crack: open by the time it lands, and cold again a second and a half later.
        float full = after < 0 ? p : 1 + after / 30, cool = 1 - smooth(20, 32, after), near = smooth(fill - 10, fill, t) * (after < 0 ? 1 : 0);
        float[] tint = light();
        Vec3 o = a.origin(), to = a.target(), way = flat(to.subtract(o));
        int seed = salt(o);
        float s = positiveModulo(seed * .137F, 1);
        switch (move) {
            case RIFTDIVE -> {
                Vec3 mid = o.lerp(to, .5);
                Radiance.rift(c, o, to, SealGeometry.DIVE_RADIUS * .8F, full, tint, alpha * cool * .8F, s);
                Radiance.rift(c, mid, SealGeometry.DIVE_IMPACT, 0, full, tint, alpha * cool, s + .3F);
                lift(c, mid, SealGeometry.DIVE_IMPACT * .8, near, 9);
                // It goes through the lane in eight ticks, the spot in the middle of them: the ground stands up behind it.
                float run = after + 4, length = (float) o.distanceTo(to);
                if (run > 0) {
                    slabs(c, o, way, length, SealGeometry.DIVE_RADIUS * .55F, length / 8, run, 34, .62F, seed);
                    for (int i = 0; i < 6; i++) dust(c, ground(c, o.lerp(to, (i + .5) / 6)), .6F, 4.2F, run - i * 1.3F, 22, 6, 1.5F, run > i * 1.3F ? .42F : 0, DUST, seed + i);
                    if (run < 16) Refraction.streak(c, o.add(0, 2, 0), o.lerp(to, Math.min(1, run / 8)).add(0, 2, 0), .4F, 3.4F, .9F * (1 - run / 16), .3F, .2F, 1 - run / 16);
                }
            }
            // Along the top of a pillar: only the lane it sweeps splits, and the wind of it goes over after.
            case SWOOP -> {
                Radiance.rift(c, o, to, SpireGeometry.SWOOP_RADIUS * .85F, full, tint, alpha * cool, s);
                float run = after + 6, length = (float) o.distanceTo(to);
                if (run > 0) {
                    slabs(c, o, way, length, SpireGeometry.SWOOP_RADIUS * .5F, length / 9, run, 26, .34F, seed);
                    for (int i = 0; i < 5; i++) dust(c, o.lerp(to, (i + .5) / 5), .5F, 3.2F, run - i * 1.5F, 20, 5, 1.2F, run > i * 1.5F ? .38F : 0, DUST, seed + i);
                    if (run < 16) Refraction.streak(c, o.add(0, 2.6, 0), o.lerp(to, Math.min(1, run / 9)).add(0, 2.6, 0), .4F, 3, .9F * (1 - run / 16), .3F, .2F, 1 - run / 16);
                }
            }
            case BREATH -> {
                float gone = clamp(after / SealGeometry.RUN_TICKS, 0, 1);
                Radiance.rift(c, o, to, SealGeometry.RUN_RADIUS * .85F, after < 0 ? p : 1 + Math.max(0, gone - .5F), tint, alpha * (1 - smooth(.8F, 1.2F, after / SealGeometry.RUN_TICKS)), s);
                if (after > 0) {
                    Vec3 mouth = point(c, a, Point.MOUTH, o.add(0, SealGeometry.RUN_ALT, 0));
                    Vec3 down = way.scale(.62).add(0, -.78, 0).normalize();
                    fire(c, mouth, (x, id) -> down.add((hash(id, 5) - .5) * .3, 0, (hash(id, 6) - .5) * .3), (float) SealGeometry.RUN_ALT * 1.3F, after, SealGeometry.RUN_TICKS - 2, 1.5F, .5F, 2.1F, .4F, tint);
                }
            }
            case STARFALL -> {
                Radiance.rift(c, to, a.scale(), 0, full, tint, alpha * cool, s);
                lift(c, to, a.scale() * .8, near, 6);
                // A splinter of its own hide works loose over its back, turns its point to the mark, and is gone.
                float leaves = fill - SealGeometry.SHARD_FLIGHT, k = Beats.ease(Beats.Ease.SMOOTH, clamp(t / Math.max(1, leaves), 0, 1));
                if (t < leaves && leaves > 8) {
                    Vec3 back = point(c, a, Point.BACK, o), out = flat(to.subtract(back)), hang = back.add(out.scale(3.4)).add(0, 3 + hash(salt(to), 1) * 2.2, 0), at = back.lerp(hang, k);
                    Vec3 tip = out.scale(1 - k).add(to.subtract(at).normalize().scale(k)).normalize();
                    splinter(c, at, tip, .5F + .5F * k, k, tint);
                }
            }
            case HARPOON -> harpoon(c, a, t, now, fill, p, tint);
            case DESCENT -> {
                Radiance.rift(c, o, SealGeometry.LAND_RADIUS, 0, full, tint, alpha * cool, s);
                // The wind off its wings gets there first.
                blown(c, o, new Vec3(1, 0, 0), PI, 1.5, SealGeometry.LAND_RADIUS * 1.5, (t % 9) / 9 * (t > fill - 18 && after < 0 ? 1 : 0), 14, .7F, .3F * alpha, seed + (int) (t / 9));
                lift(c, o, SealGeometry.LAND_RADIUS * .8, near, 12);
            }
            case BITE -> {
                Radiance.rift(c, o, to, SealGeometry.BITE_RADIUS, full, tint, alpha * cool, s);
                if (after < 0) return;
                Vec3 end = ground(c, to.subtract(way.scale(2.6)));
                gouges(c, end.subtract(way.scale(1.2)), way, 3.4, 1, 4, after, 28, tint);
                slabs(c, ground(c, to.subtract(way.scale(6.5))), way, 6, SealGeometry.BITE_RADIUS * .72F, 4, after, 26, .5F, seed);
                rocks(c, end, way, after, 26, 12, 2.2F, .46F, .34F, seed, STONE);
                dust(c, end, .6F, 3.6F, after, 20, 11, 1.1F, .5F, DUST, seed);
                sparks(c, end.add(0, .5, 0), way.add(0, 1.2, 0), after, 12, 26, .7F, tint, seed);
            }
            case RUSH -> {
                Radiance.rift(c, o, to, SealGeometry.RUSH_RADIUS, full, tint, alpha * cool, s);
                if (after < 0) { lift(c, o.add(way.scale(3)), 3, near, 7); return; }
                float length = (float) o.distanceTo(to), pace = length / SealGeometry.RUSH_TICKS;
                slabs(c, o, way, length, SealGeometry.RUSH_RADIUS * .82F, pace, after, 34, .7F, seed);
                for (int i = 0; i < 8; i++) {
                    float own = after - (i + .3F) / 8 * SealGeometry.RUSH_TICKS;
                    if (own > 0) dust(c, ground(c, o.lerp(to, (i + .3) / 8)), .8F, 4.4F, own, 24, 6, 1.6F, .46F, DUST, seed + i);
                }
                float skid = after - SealGeometry.RUSH_TICKS;
                if (skid > 0) {
                    Vec3 end = ground(c, to);
                    rocks(c, end, way, skid, 28, 16, 3.2F, .5F, .42F, seed + 9, STONE);
                    dust(c, end.add(way.scale(1.5)), 1, 5.4F, skid, 24, 14, 1.7F, .52F, DUST, seed + 9);
                }
            }
            case TAIL -> {
                Radiance.rift(c, o, way, SealGeometry.TAIL_HALF, SealGeometry.TAIL_RADIUS, 0, full, tint, alpha * cool, s);
                if (after < -4) return;
                // What the blade at the end of it leaves in the air, and what it takes off the ground on its way round.
                lash(c, tint, 11, clamp(1 - after / 9, 0, 1));
                float open = clamp((after + 3) / 6, 0, 1);
                if (c.soft() && after < 20) {
                    var shade = Shades.smoke(c, DUST, 0);
                    int n = few() ? 10 : 24;
                    float fade = .46F * (1 - smooth(6, 20, after));
                    for (int i = 0; i < n; i++) {
                        float u = i / (float) n;
                        if (u > open) continue;
                        double r = SealGeometry.TAIL_RADIUS * (.72 + .24 * hash(seed, i)) + Math.max(0, after) * .05;
                        float size = .9F + .07F * Math.max(0, after) + .5F * hash(seed, i + 40);
                        Vec3 at = ground(c, o.add(way.yRot((u * 2 - 1) * SealGeometry.TAIL_HALF).scale(r)));
                        c.cloud(at.add(0, size * .4, 0), size, size * .6F, size, i, u * 6, fade, shade);
                    }
                }
                if (after > 0) for (int i = 0; i < 3; i++) {
                    Vec3 out = way.yRot((i - 1) * SealGeometry.TAIL_HALF * .7F);
                    rocks(c, ground(c, o.add(out.scale(SealGeometry.TAIL_RADIUS * .7))), out, after, 28, 7, 2.6F, .42F, .34F, seed + i, STONE);
                }
            }
            case SCORCH -> {
                Radiance.rift(c, o, way, SealGeometry.SCORCH_HALF, SealGeometry.SCORCH_RADIUS, 2, full, tint, alpha * cool, s);
                Vec3 mouth = point(c, a, Point.MOUTH, o.add(way.scale(4)).add(0, 3, 0));
                if (after < 0) { Radiance.glow(c, mouth, .5F + 1.3F * p, tint, p, .8F, .4F, s); return; }
                fire(c, mouth, (x, id) -> {
                    Vec3 end = o.add(way.yRot((hash(id, 5) * 2 - 1) * SealGeometry.SCORCH_HALF * .92F).scale(SealGeometry.SCORCH_RADIUS)).add(0, .6, 0);
                    return end.subtract(mouth).normalize();
                }, SealGeometry.SCORCH_RADIUS * .8F, after, 11, 2, .6F, 2.4F, .2F, tint);
            }
            case BUFFET -> {
                Radiance.rift(c, o, 5.4F, 3.4F, full, tint, alpha * cool, s);
                // It draws the air in under its wings, then puts it down all at once (the shock is a piece of its own).
                if (after < 0) for (int i = 0; i < 2; i++) blown(c, o, new Vec3(1, 0, 0), PI, 15, 3, positiveModulo(t / 12 + i * .5F, 1), 18, .7F, .36F * alpha, seed + i);
                else {
                    dust(c, o, 2, 8, after, 22, 20, 1.7F, .5F, DUST, seed);
                    for (Point tip : new Point[] {Point.LEFT_TIP, Point.RIGHT_TIP}) if (after < 10) {
                        Vec3 at = point(c, a, tip, o);
                        Refraction.streak(c, at.add(0, 7, 0), at, 1, 3, .8F * (1 - after / 10), .3F, .2F, 1 - after / 10);
                    }
                }
            }
            case ROAR -> {
                Radiance.rift(c, o, a.scale(), 3, full, tint, alpha * cool * .8F, s);
                Vec3 mouth = point(c, a, Point.MOUTH, o.add(0, 5, 0));
                if (after < 0) {
                    // It breathes in: everything loose on the ground goes towards it.
                    for (int i = 0; i < 2; i++) blown(c, o, new Vec3(1, 0, 0), PI, a.scale(), 4, positiveModulo(t / 14 + i * .5F, 1), 22, .8F, .4F * alpha, seed + i);
                    Radiance.glow(c, mouth, .4F + 1.1F * p, tint, p * .8F, .7F, .4F, s);
                } else {
                    for (int i = 0; i < 3; i++) {
                        float own = after - i * 4;
                        if (own > 0 && own < 14) { float k = own / 14; Refraction.halo(c, mouth, a.scale() * 1.1F * easeOut(k), 1.4F + 2 * k, 1.1F * (1 - k), .4F, .15F, 1 - k); }
                    }
                    blown(c, o, new Vec3(1, 0, 0), PI, 3, a.scale() * 1.15, after / 20, 34, 1.7F, .55F, seed);
                    ring(c, o, a.scale() * .6F, after - 2, 26, .8F, seed);
                    ring(c, o, a.scale() * .92F, after - 5, 26, .95F, seed + 1);
                }
            }
            case GALE -> {
                Radiance.rift(c, o, way, SealGeometry.GALE_HALF, SealGeometry.GALE_RADIUS, 4, after < 0 ? p * .8F : .8F + after / 30, tint, alpha * .5F * (1 - smooth(SealGeometry.GALE_TICKS, SealGeometry.GALE_TICKS + 10, after)), s);
                if (after < 0) {
                    for (int i = 0; i < 2; i++) blown(c, o, way, SealGeometry.GALE_HALF, SealGeometry.GALE_RADIUS * .8, 4, positiveModulo(t / 13 + i * .5F, 1), 14, .8F, .34F * alpha, seed + i);
                    return;
                }
                for (int beat = 0; beat < 3; beat++) {
                    float own = after - beat * SealGeometry.GALE_BEAT;
                    if (own <= 0 || own >= 18) continue;
                    float k = own / 18;
                    blown(c, o, way, SealGeometry.GALE_HALF, 4, SealGeometry.GALE_RADIUS * 1.15, k, 30, 1.7F, .55F, seed + beat);
                    // The front of it, in the air, and what it carries.
                    double r = 4 + SealGeometry.GALE_RADIUS * easeOut(k);
                    for (int i = -2; i <= 2; i++) {
                        Vec3 out = way.yRot(i * SealGeometry.GALE_HALF * .42F), at = ground(c, o.add(out.scale(r))).add(0, 2, 0);
                        Refraction.streak(c, at.subtract(out.scale(4)), at, .6F, 2.6F, .9F * (1 - k), .3F, .16F, 1 - k);
                        if (c.solid() && !few()) for (int j = 0; j < 3; j++) {
                            float h = hash(seed + beat * 9 + j, i + 2);
                            Vec3 bit = at.add(out.yRot((h - .5F) * .3F).scale(h * 3 - 2)).add(0, h * 2 - 1.4, 0);
                            float size = (.09F + .14F * h) * (1 - k);
                            c.block(STONE, bit, size, size * .7F, size, h * 6 + own * .3F, own * .5F * h, own * .2F);
                        }
                    }
                }
            }
            case SNATCH -> {
                Radiance.rift(c, o, to, SealGeometry.SNATCH_RADIUS * .8F, full, tint, alpha * cool, s);
                Vec3 spot = ground(c, to.subtract(way.scale(2)));
                lift(c, spot, 2, near, 5);
                if (after < -5) return;
                // Its talons go into the ground just short of the spot, and come out of it past it.
                float run = after + 5;
                gouges(c, ground(c, spot.subtract(way.scale(4.5))), way, 7, 1.3, 3, run, 30, tint);
                slabs(c, ground(c, spot.subtract(way.scale(5))), way, 8, 1.7F, 2, run, 28, .42F, seed);
                for (int i = 0; i < 4; i++) dust(c, ground(c, spot.add(way.scale(i * 2.4 - 5))), .4F, 2.6F, run - i, 18, 5, 1, run > i ? .42F : 0, DUST, seed + i);
                sparks(c, spot.add(0, .4, 0), way.add(0, .8, 0), run - 3, 12, 18, .6F, tint, seed);
            }
            case MAELSTROM -> {
                Radiance.rift(c, o, a.scale(), a.scale() > 5 ? 1.5F : 0, full, tint, alpha * cool, s);
                if (a.scale() > 5) lift(c, o, a.scale() * .85, near, 16);
            }
            case TAKEOFF -> {
                Radiance.rift(c, o, a.scale(), 0, full, tint, alpha * cool * .85F, s);
                if (after < 0) { blown(c, o, new Vec3(1, 0, 0), PI, a.scale() * 1.2, 3, positiveModulo(t / 10, 1), 16, .8F, .34F * alpha, seed); return; }
                for (int i = 0; i < 2; i++) blown(c, o, new Vec3(1, 0, 0), PI, 2, a.scale() * 1.6, (after - i * 7) / 20, 28, 1.7F, .5F, seed + i);
                rocks(c, o, Vec3.ZERO, after, 28, 14, a.scale() * .7F, .42F, .34F, seed, STONE);
            }
            case LEAP -> {
                Radiance.rift(c, o, SealGeometry.LEAP_RADIUS, 0, full, tint, alpha * cool, s);
                lift(c, o, SealGeometry.LEAP_RADIUS * .85, near, 10);
            }
            case UNDERTOW -> undertow(c, a, t, fill, full, alpha * cool, near, tint, s, seed);
            default -> Radiance.rift(c, o, a.scale(), 0, full, tint, alpha * cool, s);
        }
    }
    /** A ring of the ground heaved up and let down again, {@code r} out. */
    private static void ring(Canvas c, Vec3 at, float r, float t, float life, float size, int seed) {
        if (!c.solid() || t <= 0 || t >= life) return;
        float up = Beats.ease(Beats.Ease.SNAP, clamp(t / 3, 0, 1)), down = smooth(life * .5F, life, t);
        int n = Math.min(few() ? 24 : 60, (int) (r * TWO_PI / (size * 2)));
        for (int i = 0; i < n; i++) {
            float h = hash(seed, i), a = TWO_PI * (i + .5F * h) / n, s = size * (.6F + .6F * h);
            Vec3 p = ground(c, at.add(cos(a) * r * (.96 + .08 * h), 0, sin(a) * r * (.96 + .08 * h))).add(0, s * (up * .8 - .5) * (1 - down) - s * down, 0);
            c.block(STONE, p, s * .55F, s * .5F, s, a, 0, (.4F + .5F * h) * up * (1 - .5F * down));
        }
    }
    /** What the blade of its tail left in the air over the last {@code ticks}. */
    private static void lash(Canvas c, float[] tint, float ticks, float alpha) {
        if (alpha <= 0 || c.solid()) return;
        List<SealBody.Frame> seen = SealBody.trail(ticks);
        if (seen.size() < 3) return;
        int n = Math.min(22, seen.size()), last = seen.size() - 1;
        Vec3[] line = new Vec3[n];
        float[] w = new float[n], al = new float[n];
        for (int i = 0; i < n; i++) {
            float k = i / (float) (n - 1);
            line[i] = seen.get(Math.round(k * last)).at()[Point.TAIL_TIP.ordinal()];
            w[i] = .15F + 1.1F * k; al[i] = alpha * k * .85F;
        }
        Radiance.plasma(c, line, w, al, tint, .12F, .7F, .3F);
        Refraction.streak(c, line[n / 2], line[n - 1], .4F, 2.4F, .9F * alpha, .3F, .2F, alpha);
    }
    /** A splinter of its hide, point first along {@code way}, red hot at the root. */
    static void splinter(Canvas c, Vec3 at, Vec3 way, float size, float hot, float[] tint) {
        if (c.solid()) {
            c.shard(at.subtract(way.scale(.9 * size)), at.add(way.scale(1.5 * size)), .34F * size, 4, .6F, rgb(0x241A30), 1);
            c.shard(at.subtract(way.scale(1.1 * size)), at.add(way.scale(.5 * size)), .42F * size, 5, 1.7F, rgb(0x33263F), 1);
        }
        Radiance.plasma(c, new Vec3[] {at.subtract(way.scale(1.5 * size)), at, at.add(way.scale(1.7 * size))}, new float[] {.1F * size, .5F * size, .06F * size}, new float[] {0, hot, hot * .6F}, tint, .2F, .8F, .3F);
    }

    /** A length of its own chain, spat at someone too high up to reach any other way, and whoever it catches hauled down by it. */
    private static void harpoon(Canvas c, Active a, float t, boolean now, int fill, float p, float[] tint) {
        Vec3 from = point(c, a, Point.MOUTH, a.origin()), to = a.target(), d = to.subtract(from).normalize();
        if (!now) {
            if (t > fill) return;
            // It gathers the chain into its mouth, link by link, and looks at you.
            Radiance.glow(c, from, .4F + .8F * p, tint, p, .7F, .4F, .2F);
            Radiance.plasma(c, new Vec3[] {from, from.lerp(to, .5), to}, new float[] {.05F + .1F * p, .05F + .06F * p, .04F}, new float[] {.8F * p, .5F * p, .25F * p}, tint, .1F, .5F, .4F);
            Refraction.streak(c, from, to, .2F, .5F * p, .5F * p, .3F, .2F, p);
            if (c.solid()) for (int i = 0; i < 7; i++) {
                float ang = i * TWO_PI / 7 + t * .25F, k = clamp(p * 1.6F - i * .08F, 0, 1), r = 1.9F * (1 - k) + .35F;
                link(c, from.add(cos(ang) * r, -1.6 * (1 - k), sin(ang) * r), new Vec3(-sin(ang), .2, cos(ang)).normalize(), .7F, (i & 1) == 0, IRON);
            }
            return;
        }
        if (t > 18) return;
        float out = Beats.ease(Beats.Ease.DRIVE, clamp(t / 2, 0, 1)) * (1 - Beats.ease(Beats.Ease.SMOOTH, clamp((t - 5) / 12, 0, 1)));
        if (out < .03F) return;
        Vec3 end = from.lerp(to, out);
        chain(c, hang(c, from, end, t < 5 ? 0 : 1.2, t < 5 ? 0 : .3), .85F, 1, positiveModulo(t * .2F, 1), tint);
        if (c.solid()) for (int s = -1; s <= 1; s++) c.shard(end, end.add(d.scale(-.9)).add(EndBattleArt.perpendicular(d).scale(s * .55)).add(0, s == 0 ? .5 : -.2, 0), .16F, 4, 0, IRON, 1);
        if (t < 10) sparks(c, to, d.scale(-1), t - 1, 9, 24, .6F, tint, 7);
    }

    // =====================================================================================================
    // Undertow
    // =====================================================================================================

    private static void undertow(Canvas c, Active a, float t, int fill, float full, float alpha, float near, float[] tint, float s, int seed) {
        Vec3 o = a.origin();
        float after = t - fill;
        if (a.scale() == SealGeometry.FISSURE_HALF) {
            Radiance.rift(c, o, a.target(), SealGeometry.FISSURE_HALF, full, tint, alpha, s);
            return;
        }
        Radiance.rift(c, o, a.scale(), 0, full, tint, alpha, s);
        boolean out = a.scale() > SealGeometry.UNDER_ENTRY;
        if (after < 0) {
            // Something enormous is under it: the ground itself comes up in the middle, and light between the pieces of it.
            float k = Beats.ease(Beats.Ease.DRIVE, clamp((t - fill * .35F) / (fill * .65F), 0, 1));
            if (out) { heave(c, o, a.scale() * .8F, k, t, seed); Radiance.lamp(c, o.add(0, 2.5, 0), 17, tint, k, true, 0, s); }
            else lift(c, o, a.scale() * .8, near, 9);
            return;
        }
        // In or out of it, the ground goes up like water.
        rocks(c, o, Vec3.ZERO, after, 44, out ? 30 : 18, a.scale() * .7F, out ? 1.05F : .7F, out ? .7F : .5F, seed, STONE);
        rocks(c, o, Vec3.ZERO, after, 34, out ? 18 : 8, a.scale() * .35F, out ? 1.5F : .9F, .4F, seed + 5, OBSIDIAN);
        dust(c, o, 1, a.scale() * 1.7F, after, 34, 24, 2.6F, .5F, DUST, seed);
        if (after < 14) Radiance.column(c, o, o.add(0, out ? 22 : 9, 0), a.scale() * .6F, a.scale() * .3F, .8F * (1 - after / 14), 0, tint, .9F, s);
    }
    /** The ground over it, standing up: a dome of its own blocks, {@code k} of the way out. */
    private static void heave(Canvas c, Vec3 at, float r, float k, float t, int seed) {
        if (!c.solid() || k <= 0) return;
        int n = few() ? 26 : 58;
        for (int i = 0; i < n; i++) {
            float u = Mth_sqrt((i + .5F) / n), ang = i * 2.399F, h = hash(seed, i), s = .55F + .4F * h;
            Vec3 p = ground(c, at.add(cos(ang) * r * u, 0, sin(ang) * r * u));
            float up = k * (1 - u * u) * 2.3F + k * .12F * sin(t * 1.7F + i * 2);
            c.block(STONE, p.add(0, up - s * .55, 0), s, s * .75F, s, ang, .35F * u * k * (h - .3F), -.5F * u * k);
        }
    }
    private static float Mth_sqrt(float v) { return (float) Math.sqrt(v); }

    /** It is down there: what its light does to the ground it has gone under, and the hump that moves over it. */
    private static void under(Canvas c, Active a, float t) {
        float[] tint = light();
        Vec3 at = a.target();
        int seed = salt(at);
        Radiance.rift(c, at, 2.3F, 0, 1 + t / 46, tint, smooth(0, 3, t) * (1 - smooth(34, 46, t)), positiveModulo(seed * .137F, 1));
        slabs(c, ground(c, at.subtract(a.facing().scale(.8))), a.facing(), 1.8, 1.1F, 3, t, 34, .42F, seed);
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.END_SEAL_UNDER, c.level.getGameTime())) return;
        Entity body = a.bound(c);
        if (body == null || t > 6) return;
        Vec3 over = ground(c, body.getPosition(c.partial()).multiply(1, 0, 1).add(0, at.y, 0));
        heave(c, over, 2.9F, .55F, c.time(), 3);
        dust(c, over, .6F, 3.4F, positiveModulo(c.time(), 14), 14, 9, 1.1F, .34F, DUST, 5);
        Radiance.lamp(c, over.add(0, 1.6, 0), 11, tint, .85F, true, 0, .3F);
    }
    /** One of the lanes that open after it has come up: they go off one length after another, fire out of the crack. */
    private static void fissure(Canvas c, Active a, float t) {
        float[] tint = light();
        Vec3 o = a.origin(), to = a.target(), way = a.facing();
        float length = (float) o.distanceTo(to), life = 46;
        int seed = salt(o);
        if (t > life) return;
        Radiance.rift(c, o, to, a.scale() * 1.1F, 1 + t / life, tint, 1 - smooth(life - 12, life, t), positiveModulo(seed * .137F, 1));
        slabs(c, o, way, length, a.scale() * .8F, 5, t, 36, .6F, seed);
        int n = Math.max(3, (int) (length / 1.8));
        for (int i = 0; i < n; i++) {
            float own = t - i * 1.8F / 5;
            if (own <= 0 || own > 18) continue;
            Vec3 at = ground(c, o.lerp(to, (i + .5) / n)).add((hash(seed, i) - .5) * .8, 0, (hash(seed, i + 30) - .5) * .8);
            float k = own / 18, high = (3.2F + 2.4F * hash(seed, i + 60)) * Beats.ease(Beats.Ease.SNAP, Math.min(1, own / 5)), al = 1 - k;
            Radiance.plasma(c, new Vec3[] {at, at.add(0, high * .5, 0), at.add((hash(seed, i + 90) - .5) * 1.2, high, 0)}, new float[] {1.1F, .85F, .2F}, new float[] {al, al * .8F, 0}, i % 3 == 0 ? breath() : tint, .5F, .8F * al, i * .17F);
            if (i % 3 == 0) { rocks(c, at, Vec3.ZERO, own, 26, 5, 1.2F, .55F, .3F, seed + i, STONE); dust(c, at, .3F, 2.2F, own, 20, 4, 1, .4F, DUST, seed + i); }
        }
        if (t < 14) Radiance.lamp(c, o.lerp(to, .5).add(0, 2, 0), length * .8F, tint, 1 - t / 14, true, 0, .2F);
    }

    // =====================================================================================================
    // Chain Sweep
    // =====================================================================================================

    /** The altar whose chain is in its mouth now, and when that was last so. */
    private static int torn = -1;
    private static double tornAt = -1000;

    /**
     * The chain it swings. While it winds up, it takes the chain in its jaws and leans back until the altar's end tears out;
     * then the whole of it goes round, along the ground, and a moment later all the way back at the height of a head. The
     * ground it will go over opens a slice at a time, each just as the chain gets there.
     */
    private static void sweep(Canvas c, Active a, float t) {
        int windup = Math.max(1, a.seed() & 1023), altar = a.seed() >> 10 & 3, way = a.scale() < 1.5F ? 1 : -1;
        Vec3 body = a.origin(), knot = a.target();
        float after = t - windup;
        if (after > SealGeometry.SWEEP_ALL + 8) return;
        torn = altar; tornAt = c.now();
        float[] tint = light();
        double start = Math.atan2(knot.z - body.z, knot.x - body.x);
        Vec3 mouth = point(c, a, Point.MOUTH, body.add(Math.cos(start) * 5, 1.5, Math.sin(start) * 5));
        // Eight slices, from where it starts; each is fully open as the chain goes over it, and only ever for the low one.
        float r = (float) SealGeometry.SWEEP_REACH, half = PI / 8, opens = smooth(0, 5, t);
        for (int i = 0; i < 8; i++) {
            float turned = (i + .5F) / 8, passes = SealGeometry.SWEEP_TURN * turned + SealGeometry.SWEEP_LAG * .6F, own = after - passes;
            if (own > 16) continue;
            float full = own < 0 ? clamp(t / (windup + passes), 0, 1) : 1 + own / 16;
            double ang = start + way * turned * Math.PI * 2;
            Radiance.rift(c, body, new Vec3(Math.cos(ang), 0, Math.sin(ang)), half, r, (float) SealGeometry.SWEEP_HOLE, full, tint, opens * (own < 0 ? .85F : 1 - own / 16), .11F * i + .05F);
        }
        if (after < 0) {
            // Still made fast at the altar: it pulls it taut, and then out.
            float bite = Beats.ease(Beats.Ease.SMOOTH, clamp(t / (windup * .4F), 0, 1)), rips = windup * .78F;
            Vec3 held = SealBody.point(Point.values()[altar]), end = held == null ? mouth : held.lerp(mouth, bite);
            if (t < rips) {
                float strain = clamp((t - windup * .4F) / (windup * .38F), 0, 1);
                chain(c, hang(c, knot, end, 3 * (1 - bite) + .15, strain * .12 * sin(t * 5)), CHAIN_SIZE, .5F + .5F * strain, strain, tint);
            } else {
                // The torn end comes in over the ground to it.
                float k = Beats.ease(Beats.Ease.DRIVE, (t - rips) / Math.max(1, windup - rips));
                Vec3 far = body.add(new Vec3(Math.cos(start), 0, Math.sin(start)).scale(r)), tail = knot.lerp(ground(c, far).add(0, .4, 0), k).add(0, 3 * k * (1 - k) * 4, 0);
                chain(c, hang(c, tail, end, 1.5 * k, .4), CHAIN_SIZE, 1, -1, tint);
                sparks(c, knot, UP.add(flat(body.subtract(knot))), t - rips, 14, 34, .7F, tint, 9);
                chips(c, knot, flat(body.subtract(knot)).add(0, .6, 0), t - rips, 24, 14, .5F, .3F, IRON, 4);
            }
            return;
        }
        // Along its length each part is a little behind the part before it.
        float up = SealGeometry.raised(after), drop = smooth(SealGeometry.SWEEP_ALL, SealGeometry.SWEEP_ALL + 8, after);
        int n = 22;
        Vec3[] line = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double d = lerp(i / (double) (n - 1), 3.2, r), ang = SealGeometry.chain(start, way, after, d);
            Vec3 p = ground(c, body.add(Math.cos(ang) * d, 0, Math.sin(ang) * d));
            float wave = sin((float) d * .9F - after * 1.1F) * .16F;
            Vec3 low = p.add(0, .38 + wave, 0), high = p.add(0, (SealGeometry.SWEEP_HIGH + SealGeometry.SWEEP_TOP) / 2 + wave * .7, 0);
            line[i] = low.lerp(high, up * (1 - drop));
            // Out of its jaws and down to its height within a few blocks.
            if (d < 7) line[i] = mouth.lerp(line[i], smooth(3.2F, 7, (float) d));
        }
        line[0] = mouth;
        chain(c, line, CHAIN_SIZE, (.75F + .25F * up) * (1 - drop), -1, up > .5F ? HOT : tint);
        boolean goes = after < SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_LAG || after > SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_PAUSE;
        if (!goes || drop > 0) return;
        int back = after > SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_PAUSE ? -way : way;
        // What it leaves in the air, and what the low one takes off the ground.
        for (int i = 0; i < 4; i++) {
            double d = r * (.4 + .2 * i);
            Vec3[] arc = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) {
                double was = SealGeometry.chain(start, way, after - j * .55, d);
                Vec3 p = ground(c, body.add(Math.cos(was) * d, 0, Math.sin(was) * d));
                arc[j] = p.add(0, lerp(up, .4F, (SealGeometry.SWEEP_HIGH + SealGeometry.SWEEP_TOP) / 2), 0);
                w[j] = .5F * (1 - j / 9F); al[j] = .55F * (1 - j / 9F);
            }
            Radiance.plasma(c, arc, w, al, up > .5F ? HOT : tint, .1F, .5F, i * .2F);
        }
        Refraction.streak(c, line[8], line[n - 1], .5F, 1.5F, .7F, .3F, .2F, .8F);
        if (up > .1F) return;
        for (int i = 0; i < 7; i++) {
            float ago = i * 1.6F;
            if (after < ago) break;
            for (int j = 0; j < 3; j++) {
                double d = r * (.45 + .25 * j), was = SealGeometry.chain(start, way, after - ago, d);
                Vec3 p = ground(c, body.add(Math.cos(was) * d, 0, Math.sin(was) * d));
                dust(c, p, .2F, 1.6F, ago + .5F, 13, 2, 1, .4F, DUST, i + j * 9);
            }
        }
        double tip = SealGeometry.chain(start, way, after, r * .95);
        Vec3 end = ground(c, body.add(Math.cos(tip) * r * .95, .2, Math.sin(tip) * r * .95));
        sparks(c, end, new Vec3(-Math.sin(tip) * back, .5, Math.cos(tip) * back), positiveModulo(after, 5), 5, 12, .6F, tint, (int) (after / 5));
    }
    private static final float CHAIN_SIZE = 1.15F;

    // =====================================================================================================
    // The Unmaking
    // =====================================================================================================

    /**
     * A curtain of its fire from its jaws to the ground, turning once round the island. While it draws breath the line it will
     * start on opens, and then the next few round, the way it is going to turn: the ground says which way to run.
     */
    private static void curtain(Canvas c, Active a, float t) {
        int windup = Math.max(1, a.seed()), way = a.scale() < 1.5F ? 1 : -1;
        Vec3 centre = EndClientState.view().center(), aim = a.target().subtract(centre);
        double start = Math.atan2(aim.z, aim.x);
        float after = t - windup, live = SealGeometry.UNMAKING_TURN;
        if (after > live + 26) return;
        float[] tint = light();
        Vec3 mouth = point(c, a, Point.MOUTH, a.origin());
        float reach = (float) SealGeometry.UNMAKING_REACH;
        if (after < 0) {
            float p = t / windup;
            for (int i = 0; i < 4; i++) {
                float own = clamp((p - i * .16F) / .52F, 0, 1);
                if (own > 0) lane(c, centre, start + way * i * .3, own * (i == 0 ? 1 : .75F), (i == 0 ? 1 : .8F - .18F * i) * smooth(0, .15F, own), tint);
            }
            // The light goes up to it off the whole island.
            int n = few() ? 7 : 16;
            for (int i = 0; i < n; i++) {
                float ang = i * TWO_PI / n + .2F * sin(i * 3), k = positiveModulo(t / 26 + hash(i, 4), 1), al = smooth(0, .25F, k) * (1 - smooth(.8F, 1, k)) * smooth(.1F, .5F, p);
                double d = 12 + 30 * hash(i, 2);
                Vec3 foot = ground(c, centre.add(cos(ang) * d, 0, sin(ang) * d)), mid = foot.lerp(mouth, .5).add(0, -4, 0);
                Vec3[] path = new Vec3[7];
                float[] w = new float[7], al2 = new float[7];
                for (int j = 0; j < 7; j++) {
                    float u = clamp(k * 1.3F - .3F + j * .05F, 0, 1);
                    path[j] = foot.lerp(mid, u).lerp(mid.lerp(mouth, u), u);
                    w[j] = .08F + .35F * (j / 6F) * (1 - u * .6F); al2[j] = al * j / 6F;
                }
                Radiance.plasma(c, path, w, al2, tint, .25F, .6F, i * .13F);
            }
            Radiance.glow(c, mouth, .8F + 3.4F * p * p, tint, p, .85F, .5F, .3F);
            // It can hardly hold it: tongues of it come out past the teeth, longer and longer.
            Vec3 ahead = new Vec3(Math.cos(start), 0, Math.sin(start));
            for (int i = 0; i < 9; i++) {
                float k = positiveModulo(t / 15 + hash(i, 21), 1), long_ = (1.5F + 5 * p) * (.6F + .6F * hash(i, 22));
                Vec3 tongue = ahead.add((hash(i, 23) - .5) * 1.3, (hash(i, 24) - .25) * 1.1, (hash(i, 25) - .5) * 1.3).normalize(), from = mouth.add(tongue.scale(long_ * k * .5)), to = mouth.add(tongue.scale(long_ * k)).add(0, k * k * 1.2, 0);
                Radiance.plasma(c, new Vec3[] {from, from.lerp(to, .5), to}, new float[] {.3F + .4F * p, .45F + .5F * p, .12F}, new float[] {0, p * (1 - k), 0}, i % 3 == 0 ? breath() : tint, .55F, .9F - .4F * k, i * .21F);
            }
            Radiance.lamp(c, mouth, 60, tint, .7F * p, false, 0, 0);
            return;
        }
        double at = start + way * Math.PI * 2 * SealGeometry.unmade(after);
        // Where it has been: cracks, cooling.
        for (int i = 1; i <= 5; i++) {
            double was = start + way * Math.PI * 2 * SealGeometry.unmade(Math.max(0, after - i * 5));
            if (after > i * 5 - 4) lane(c, centre, was, 1 + i * .19F, (1 - i * .17F) * (1 - smooth(live + 4, live + 26, after)), tint);
        }
        if (after > live + 4) return;
        float on = smooth(0, 5, after) * (1 - smooth(live - 2, live + 4, after));
        lane(c, centre, at, 1, on, tint);
        Vec3 out = new Vec3(Math.cos(at), 0, Math.sin(at)), side = new Vec3(-out.z, 0, out.x);
        int n = few() ? 17 : 30;
        var smoke = Shades.smoke(c, SMOKE, 0);
        double most = 3;
        for (int i = 0; i < n; i++) {
            float u = (i + .5F) / n;
            Vec3 foot = ground(c, centre.add(out.scale(reach * u)));
            // Whatever stands in its way keeps what is behind it: that stream ends on it.
            Vec3 end = struck(c, mouth, foot);
            boolean met = end.distanceToSqr(foot) > 2;
            Vec3 lean = side.scale(-way * (.6 + 1.6 * u));
            float flick = .85F + .15F * sin(c.time() * 1.3F + i * 2.1F), wide = lerp(u, .9F, 2.3F);
            Vec3[] line = new Vec3[7];
            float[] w = new float[7], al = new float[7];
            for (int j = 0; j < 7; j++) {
                float k = j / 6F;
                line[j] = mouth.lerp(end, k).add(lean.scale(sin(k * PI) * .8)).add(side.scale(sin(c.time() * .8F + i + k * 5) * .25 * k));
                w[j] = lerp(k, .35F, wide); al[j] = on * flick * (met ? .5F : .62F);
            }
            Radiance.plasma(c, line, w, al, i % 4 == 0 ? breath() : tint, .4F, .85F - .3F * u, i * .173F);
            if (met) { if (i % 2 == 0) sparks(c, end, mouth.subtract(end), positiveModulo(c.time() + i * 3, 8), 8, 8, .7F, tint, i); continue; }
            most = Math.max(most, reach * u);
            // Where it meets the ground it boils over, both ways.
            if (c.soft()) for (int b = 0; b < (few() ? 1 : 2); b++) {
                float k = positiveModulo(c.time() * .06F + hash(i, b + 3), 1), size = 1 + 1.9F * k;
                Vec3 p = foot.add(side.scale((b == 0 ? 1 : -1) * k * 3.2)).add(0, size * .5, 0);
                Radiance.plasma(c, new Vec3[] {p.add(0, -size * .6, 0), p, p.add(0, size, 0)}, new float[] {size * .7F, size * .8F, size * .2F}, new float[] {0, .5F * on * (1 - k), 0}, tint, .6F, .7F * (1 - k), i * .11F + b * .4F);
                if (i % 2 == b) c.cloud(p.add(0, size * .7, 0), size, size * .7F, size, i, k * 2 + i, .26F * on * k * (1 - k) * 3, smoke);
            }
        }
        Radiance.glow(c, mouth, 3.4F, tint, on, .95F, .5F, .3F);
        for (int i = 0; i < 4; i++) Radiance.lamp(c, ground(c, centre.add(out.scale(6 + i * 16))).add(0, 3.5, 0), 20, tint, on, i < 2, 0, i * .3F);
        for (int i = 0; i < 5; i++) {
            Vec3 foot = centre.add(out.scale(5 + i * 9));
            rocks(c, ground(c, foot), side.scale(way), positiveModulo(after + i * 4, 18), 18, 4, 1.4F, .45F, .26F, i + (int) ((after + i * 4) / 18) * 7, STONE);
        }
    }
    /** The line of the curtain on the ground, in lengths that follow the rise and fall of the island. */
    private static void lane(Canvas c, Vec3 centre, double angle, float full, float alpha, float[] tint) {
        if (alpha <= 0) return;
        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        for (int i = 0; i < 5; i++) {
            Vec3 from = centre.add(out.scale(i * 11)), to = centre.add(out.scale((i + 1) * 11));
            from = ground(c, from); to = ground(c, to);
            if (from.y < centre.y - 14 || to.y < centre.y - 14) return;
            Radiance.rift(c, from, to, 1.5F, clamp(full, 0, 2), tint, alpha, i * .21F + .1F);
        }
    }
    /** Where the way from {@code from} to {@code to} meets something solid. */
    private static Vec3 struck(Canvas c, Vec3 from, Vec3 to) {
        var viewer = net.minecraft.client.Minecraft.getInstance().player;
        if (viewer == null) return to;
        var hit = c.level.clip(new ClipContext(from, to.add(0, .3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    // =====================================================================================================
    // Locks and windows
    // =====================================================================================================

    /** An aimed power reaching a knot or dragging the Dragon down, and Riftbrand's drinking thread. */
    private static void key(Canvas c, Active a, float t) {
        float fade = 1 - smooth(6, 18, t), in = Beats.ease(Beats.Ease.DRIVE, clamp(t / 3, 0, 1));
        boolean strong = (a.seed() & (1 << 5)) != 0, drinks = a.scale() <= 1.5F && a.seed() == 0;
        float[] col = drinks ? light() : strong ? GOLD : ROOM;
        Vec3 from = a.origin(), to = a.target(), side = EndBattleArt.perpendicular(to.subtract(from));
        Vec3[] path = new Vec3[17];
        float[] w = new float[17], al = new float[17];
        for (int i = 0; i < 17; i++) {
            float k = i / 16F;
            path[i] = from.lerp(to, k * in).add(side.scale(sin(k * PI) * sin(k * 7 + c.time() * .3F) * .3)).add(0, sin(k * PI) * .4, 0);
            w[i] = (strong ? .3F : .2F) * (.6F + .4F * k); al[i] = fade * (.4F + .6F * k);
        }
        Radiance.plasma(c, path, w, al, col, .3F, .7F, .2F);
        if (t > 3 && !drinks) { sparks(c, to, from.subtract(to), t - 3, 11, strong ? 26 : 16, .5F, col, 3); Radiance.lamp(c, to, 9, col, fade, false, 0, 0); }
    }
    /** A knot, or its stance, cracking: iron comes off it. */
    private static void crack(Canvas c, Active a, float t) {
        float size = a.scale() >= 2 ? 1.6F : 1;
        int n = 8 + Math.clamp(a.seed(), 0, 16);
        Vec3 at = a.origin(), out = a.scale() >= 2 ? flat(at.subtract(EndClientState.view().center())).scale(-1).add(0, .7, 0) : UP;
        float[] col = a.scale() >= 3 ? EMBER : light();
        chips(c, at, out, t, 16, n, .45F * size, .2F * size, IRON, salt(at));
        sparks(c, at, out, t, 13, n + 10, .5F * size, col, salt(at));
        if (t < 7) { Refraction.halo(c, at, size * 1.8F * easeOut(t / 7), .7F, 1 - t / 7, .3F, .2F, 1 - t / 7); Radiance.lamp(c, at, 10, col, 1 - t / 7, false, 0, 0); }
    }
    /** All of it at once: the last of its plates in phase one (1), a feeding knot turned on it (2), its open heart struck to the quick (3). */
    private static void shatter(Canvas c, Active a, float t) {
        float[] col = a.scale() >= 3 ? GOLD : light();
        Vec3 at = point(c, a, a.scale() >= 3 ? Point.HEART : Point.CHEST, a.origin());
        float k = t / 46;
        chips(c, at, UP.scale(.4), t, 40, few() ? 16 : 36, 1, .42F, a.scale() >= 3 ? rgb(0x4A2E55) : IRON, 11);
        sparks(c, at, UP.scale(.3), t, 26, 60, 1.2F, col, 12);
        for (int i = 0; i < 2; i++) { float own = t - i * 5; if (own > 0 && own < 18) Refraction.halo(c, at, 13 * easeOut(own / 18), 1.6F, 1.2F * (1 - own / 18), .4F, .2F, 1 - own / 18); }
        if (t < 24) {
            float al = 1 - t / 24;
            for (int i = 0; i < 6; i++) {
                Vec3 out = new Vec3(cos(i * 1.047F + .4F), .5 * sin(i * 2.3F) + .15, sin(i * 1.047F + .4F)).normalize();
                Radiance.rays(c, at, out, 1, 7 + 9 * easeOut(k * 2), .16F, col, al * .8F, 3, .7F, i * .19F);
            }
            Radiance.lamp(c, at, 34, col, al, true, 0, 0);
        }
    }
    /** Someone the curtain went over and didn't touch: it goes round them. */
    private static void spared(Canvas c, Active a, float t) {
        Entity who = a.bound(c);
        Vec3 at = who == null ? a.origin() : who.getPosition(c.partial()).add(0, 1, 0);
        float fade = 1 - smooth(6, 20, t);
        Vec3 way = a.facing(), side = new Vec3(-way.z, 0, way.x);
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            float high = (i / 2 - 1) * .8F;
            Vec3[] path = new Vec3[9];
            float[] w = new float[9], al = new float[9];
            for (int j = 0; j < 9; j++) {
                float k = j / 8F * 2 - 1;
                path[j] = at.add(way.scale(k * 3)).add(side.scale(s * (.95 + .5 * (1 - k * k) + t * .03))).add(0, high, 0);
                w[j] = .3F * (1 - k * k) + .05F; al[j] = fade * (1 - k * k);
            }
            Radiance.plasma(c, path, w, al, light(), .3F, .7F, i * .15F);
        }
        if (t < 9) Refraction.halo(c, at, 1.3F + t * .1F, .4F, 1 - t / 9, .4F, .3F, 1 - t / 9);
    }

    // =====================================================================================================
    // The chains, the knots, the heart
    // =====================================================================================================

    /** The local player's awakened power, for the glints only they see. */
    private static net.minecraft.resources.ResourceLocation localPower() {
        var snap = com.jayptucker.heroesevolved.network.ClientPowerState.getSnapshot();
        if (snap == null) return null;
        return snap.abilities().stream().filter(x -> x.unlocked()).map(x -> x.abilityId()).findFirst().orElse(null);
    }

    /**
     * Drawn with the field every few ticks: the chain from each knot to the plates it holds, the knots at the altars and what
     * a feeding one pours into it, the pull of a bring-down on its wings, its open heart, and a shine on whatever the local
     * player's power answers.
     */
    static void body(Canvas c, EnderDragon dragon, EndView v, float alpha) {
        SealView s = v.seal();
        float time = c.time(), sinceTorn = (float) (c.now() - tornAt);
        float[] tint = light();
        Vec3 chest = SealGeometry.chest(dragon);
        var power = localPower();
        int phase = v.phase();
        for (int i = 0; i < s.knots().size() && i < 4; i++) {
            Vec3 at = s.at().get(i).add(0, .6, 0), holds = SealBody.point(Point.values()[i]);
            float since = SealBody.since(i);
            if (i == torn && sinceTorn < 1.5F) continue;
            if (s.knots().get(i) == SealView.WARDING && holds != null) {
                // Made fast again: it comes out of the altar and closes on the plate.
                float out = Beats.ease(Beats.Ease.DRIVE, clamp(Math.min(since, i == torn ? sinceTorn : 1000) / 14, 0, 1));
                Vec3 end = at.lerp(holds, out);
                double far = at.distanceTo(end), sag = clamp(8.5 - far * .13, .8, 7) * out;
                chain(c, hang(c, at, end, sag, .25), CHAIN_SIZE, .55F * alpha, positiveModulo(time * .012F + i * .25F, 1), tint);
                if (out > .97F && since < 24) sparks(c, holds, at.subtract(holds), since - 14, 10, 24, .5F, tint, i);
            } else if (since < 46 && SealBody.letGo(i) != null) let(c, at, SealBody.letGo(i), since, i, tint);
        }
        if (phase >= 3) heart(c, s, point(c, null, Point.HEART, chest), power, alpha, time, tint);
        if (s.drag() > .01F) {
            // A bring-down's hold on it: lines from the ground to its wings and its neck, more of them the nearer it is to coming down.
            Point[] on = {Point.LEFT_TIP, Point.RIGHT_TIP, Point.COLLAR, Point.RUMP};
            for (int i = 0; i < 4; i++) {
                float pull = clamp(s.drag() * 4 - i * .7F, 0, 1);
                if (pull <= 0) continue;
                Vec3 to = point(c, null, on[i], chest), foot = ground(c, to.lerp(chest, .35));
                Vec3[] line = hang(c, foot, to, -.6, .35 * (1 - pull));
                float[] w = new float[line.length], al = new float[line.length];
                for (int j = 0; j < line.length; j++) { w[j] = .22F; al[j] = alpha * pull * (.5F + .4F * sin(time * .5F - j * .5F)); }
                Radiance.plasma(c, line, w, al, ROOM, .2F, .6F, i * .3F);
                Radiance.rift(c, foot, 1.3F, 0, .8F, ROOM, alpha * pull * .7F, i * .2F);
            }
        }
        if (s.has(SealView.AIRBORNE) && phase <= 2 && power != null) {
            BossLocks.Key key = BossLocks.key(power, BossLocks.Lock.OUT_OF_REACH);
            if (key != null) spine(c, key, alpha, time);
        }
        for (int i = 0; i < s.knots().size(); i++) knot(c, s, i, dragon, power, alpha, time, tint);
    }
    /** A chain whose altar has let it go: it whips back off the Dragon, falls, lies there, and sinks. */
    private static void let(Canvas c, Vec3 at, Vec3 end, float t, int i, float[] tint) {
        float k = Beats.ease(Beats.Ease.DRIVE, clamp(t / 16, 0, 1)), sink = smooth(32, 46, t);
        Vec3 under = ground(c, at.lerp(end, .45)), falls = new Vec3(under.x, Math.min(under.y, at.y - .4) + .3, under.z), tip = end.lerp(falls, k).add(0, 6 * k * (1 - k), 0);
        Vec3[] line = hang(c, at, tip, 5 * k + 1, (1 - k) * 2);
        for (int j = 0; j < line.length; j++) line[j] = line[j].add(0, -1.1 * sink, 0);
        chain(c, line, CHAIN_SIZE, .9F * (1 - smooth(0, 20, t)), -1, tint);
        sparks(c, end, at.subtract(end), t, 14, 30, .7F, tint, i + 20);
    }
    /** What the last of its plates was over: a star, boiling, too bright for the ribs round it. */
    private static void heart(Canvas c, SealView s, Vec3 at, net.minecraft.resources.ResourceLocation power, float alpha, float time, float[] tint) {
        float beat = positiveModulo(time / 21, 1), thump = (float) (Math.exp(-beat * 7) + .7 * Math.exp(-positiveModulo(beat - .24F, 1) * 9)), r = .85F + .2F * thump;
        Radiance.star(c, at, r * .82F, alpha, .55F + .4F * thump, .5F, .4F);
        Radiance.glow(c, at, 2.3F + .5F * thump, tint, alpha * (.5F + .4F * thump), .75F, .8F, .2F);
        // It streams out between the ribs: to either side, down, and forward past the neck.
        Vec3 collar = point(c, null, Point.COLLAR, at.add(0, 0, 1)), ahead = flat(collar.subtract(at)), side = new Vec3(-ahead.z, 0, ahead.x);
        for (int i = 0; i < 5; i++) {
            Vec3 out = i == 4 ? new Vec3(0, -1, 0).add(ahead.scale(.35)).normalize() : side.scale(i % 2 == 0 ? 1 : -1).add(ahead.scale(i < 2 ? .55 : -.35)).add(0, i < 2 ? -.25 : .1, 0).normalize();
            Radiance.rays(c, at, out, .75F, 3.4F + 1.6F * thump + .5F * sin(time * .13F + i * 2), .30F, i == 4 ? GOLD : tint, alpha * (.35F + .5F * thump), 5, .75F, i * .23F);
        }
        Radiance.lamp(c, at.add(0, -2, 0), 16, tint, alpha * (.45F + .5F * thump), true, 0, .3F);
        BossLocks.Key key = power == null ? null : BossLocks.key(power, BossLocks.Lock.WEAK_POINT);
        if (key != null) shine(c, at, 1.25F, key, alpha, time);
    }
    /** An altar's hold on it: links of iron locked through each other round a crystal that burns, one gone for every quarter of it broken. */
    private static void knot(Canvas c, SealView s, int i, EnderDragon dragon, net.minecraft.resources.ResourceLocation power, float alpha, float time, float[] tint) {
        int state = s.knots().get(i);
        if (state == SealView.NONE) return;
        Vec3 at = s.at().get(i).add(0, .6, 0);
        float health = s.health().get(i), beat = state == SealView.FEEDING ? .5F + .5F * sin(time * .55F) : .5F + .5F * sin(time * .09F + i);
        int links = state == SealView.DORMANT ? 1 : clamp(ceil(health * 4), 1, 4);
        if (c.solid()) {
            boolean out = state == SealView.DORMANT;
            // The crystal: long points up and down, shorter ones round it, white at the heart of its colour while it is lit.
            float[] face = out ? rgb(0x2E2440) : mix(state == SealView.FEEDING ? EMBER : tint, WHITE, .35F + .3F * beat);
            for (int k = 0; k < 9; k++) {
                float ang = k * 2.399F + time * .012F, high = k < 2 ? 0 : .55F * sin(k * 2.1F), length = (k < 2 ? 1.25F : .62F + .22F * hash(i, k)) * (out ? .7F : 1 + .07F * beat);
                Vec3 d = k < 2 ? new Vec3(.10 * cos(ang), k == 0 ? 1 : -1, .10 * sin(ang)).normalize() : new Vec3(cos(ang), high, sin(ang)).normalize();
                c.shard(at.subtract(d.scale(.12)), at.add(d.scale(length)), k < 2 ? .36F : .24F, 5, k, face, 1);
            }
            for (int k = 0; k < links; k++) {
                float ang = k * QUARTER * 2 + (out ? 0 : time * (state == SealView.FEEDING ? .05F : .012F)) + i;
                Vec3 d = out ? new Vec3(.35, -.9, .2).normalize() : new Vec3(cos(ang), k % 2 == 0 ? .55 : -.55, sin(ang)).normalize();
                link(c, out ? at.add(0, -.7, 0) : at, d, 2.7F, k % 2 == 0, IRON);
            }
        }
        if (state == SealView.DORMANT) return;
        float[] lit = state == SealView.FEEDING ? EMBER : tint;
        Radiance.glow(c, at, 1.7F + .4F * beat, lit, alpha * (.75F + .25F * beat), .9F, .7F, i * .2F);
        // It fights the links: light strikes from the crystal to the iron and back.
        for (int k = 0; k < (few() ? 2 : 4); k++) {
            float life = positiveModulo(time / 11 + k * .27F + i * .4F, 1), turn = (int) (time / 11 + k * .27F + i * .4F) * 2.7F + k * 1.9F;
            Vec3 to = at.add(cos(turn) * 1.25, 1.1 * sin(turn * 1.7F), sin(turn) * 1.25), mid = at.lerp(to, .5).add(cos(turn * 3) * .25, .3 * sin(turn * 5), sin(turn * 3) * .25);
            Radiance.plasma(c, new Vec3[] {at, mid, to}, new float[] {.16F, .12F, .05F}, new float[] {alpha, alpha, 0}, lit, .5F, .9F * (1 - life), k * .3F);
        }
        Radiance.lamp(c, at.add(0, .4, 0), state == SealView.FEEDING ? 13 : 8, state == SealView.FEEDING ? EMBER : tint, alpha * (.4F + .3F * beat), true, 0, i * .2F);
        if (state == SealView.FEEDING) {
            // It drinks: the altar pours itself into its chest, and it runs up the stream.
            Vec3 to = point(c, null, Point.CHEST, SealGeometry.chest(dragon));
            int n = 18;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], al = new float[n + 1], thin = new float[n + 1];
            for (int k = 0; k <= n; k++) {
                float u = k / (float) n, gulp = 1 - Math.min(1, Math.abs(positiveModulo(time * .07F, 1) - u) * 5);
                line[k] = at.lerp(to, u).add(0, sin(u * PI) * 4.5, 0).add(sin(time * .2F + u * 9) * .3 * sin(u * PI), 0, cos(time * .17F + u * 8) * .3 * sin(u * PI));
                w[k] = .55F + .75F * gulp; al[k] = alpha * (.5F + .5F * gulp); thin[k] = .22F + .2F * gulp;
            }
            Radiance.column(c, line, w, al, EMBER, .9F, i * .2F);
            Radiance.plasma(c, line, thin, al, EMBER, .3F, .9F, i * .2F + .1F);
        }
        BossLocks.Lock lock = state == SealView.WARDING ? BossLocks.Lock.SHIELD : BossLocks.Lock.ROOM_WEAPON;
        BossLocks.Key key = power == null ? null : BossLocks.key(power, lock);
        if (key != null) shine(c, at, 1.55F, key, alpha, time);
    }
    private static final float QUARTER = PI / 4;
    /**
     * What only a player whose power answers this sees: gold strands that creep over it, five for a strong answer and three
     * thin pale ones for a weaker one. Never a ring round it (the first one read as a target drawn on the screen).
     */
    private static void shine(Canvas c, Vec3 at, float r, BossLocks.Key key, float alpha, float time) {
        float[] col = key.strong() ? GOLD : ROOM;
        for (int i = 0; i < (key.strong() ? 5 : 3); i++) {
            float turn = i * 2.399F + time * .021F * (i % 2 == 0 ? 1 : -1), tip = 1.1F * sin(i * 1.7F + .4F), from = time * (.05F + .012F * i) + i * 1.3F;
            Vec3 u = new Vec3(cos(turn), 0, sin(turn)), v = new Vec3(-sin(turn) * sin(tip), cos(tip), cos(turn) * sin(tip));
            Vec3[] line = new Vec3[11];
            float[] w = new float[11], al = new float[11];
            for (int k = 0; k < 11; k++) {
                float a = from + k * .13F, out = r * (1 + .05F * sin(a * 7 + time * .2F));
                line[k] = at.add(u.scale(cos(a) * out)).add(v.scale(sin(a) * out));
                w[k] = r * .10F * (.25F + .75F * k / 10F); al[k] = alpha * (key.strong() ? 1 : .7F) * smooth(0, 7, k) * (1 - smooth(9, 10, k) * .5F);
            }
            Radiance.plasma(c, line, w, al, col, .35F, .85F, i * .21F);
            if (key.strong()) Radiance.glow(c, line[10], .22F * r, col, alpha * .8F, 1, .4F, i * .3F);
        }
    }
    /** The same for the whole Dragon, while their power could bring it down out of the air: gold running up its back, from its tail to its crown. */
    private static void spine(Canvas c, BossLocks.Key key, float alpha, float time) {
        Point[] along = {Point.TAIL_TIP, Point.RUMP, Point.BACK, Point.COLLAR, Point.CROWN};
        Vec3[] at = new Vec3[along.length];
        for (int i = 0; i < at.length; i++) if ((at[i] = SealBody.point(along[i])) == null) return;
        float head = positiveModulo(time / 34, 1.5F);
        int n = 33;
        Vec3[] line = new Vec3[n];
        float[] w = new float[n], al = new float[n];
        for (int k = 0; k < n; k++) {
            float u = k / (n - 1F) * (at.length - 1), f = u - (int) u;
            int i = Math.min(at.length - 2, (int) u);
            if (i == at.length - 2 && u >= at.length - 1) f = 1;
            line[k] = at[i].lerp(at[i + 1], f * f * (3 - 2 * f)).add(0, .55 + .25 * sin(time * .3F + k), 0);
            float behind = head - k / (n - 1F), lit = behind < 0 ? 0 : (float) Math.exp(-behind * 7);
            w[k] = .30F + .35F * lit; al[k] = alpha * (key.strong() ? .95F : .55F) * lit;
        }
        Radiance.plasma(c, line, w, al, key.strong() ? GOLD : ROOM, .45F, .8F, .4F);
    }
}
