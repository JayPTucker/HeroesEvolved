package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.TimeFires;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SingularityService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * The two places Space-Time leaves a mark on that aren't somebody. A Singularity ({@link SingularityService}): time runs down it. A
 * clock's hours come off their rim and wind in on two arms, gold and quick out at the edge, slower and closer together the nearer they
 * get, violet when they have all but stopped, and gone into a black that nothing comes out of. And a blast bent time has hold of
 * ({@link TimeFires}): real fire, either hanging where it was with a stopped clock round it, or rolling outward at the pace of the place.
 */
final class TimeWellArt {
    private static final float[] VOID = rgb(0x05030C), EMBER = rgb(0xFFB050), FLAME = rgb(0xFF6A1F), WHITE = rgb(0xFFF6E4), SMOKE = rgb(0x4A4038), DUST = rgb(0x9A8A70);
    /** How far out the hours stand before they fall. */
    private static final float RIM = 5.2F;
    private static final int ARMS = 2, STEPS = 40;
    private static final float TURNS = 1.35F;

    private TimeWellArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (a.piece() == Piece.TIME_WELL) well(c, a, t);
        else shut(c, a, t);
    }

    static void drawLive(Canvas c) {
        for (TimeFires.Fire fire : TimeFires.all()) {
            if (fire.center.distanceToSqr(c.camera()) > 160 * 160) continue;
            if (fire.held) hanging(c, fire); else rolling(c, fire);
        }
    }

    // ---- The well

    private static float core(float t) {
        float in = unit(t / SingularityService.FORMING), out = 1 - .6F * smooth(SingularityService.LIFETIME - 8, SingularityService.LIFETIME, t);
        return (.12F + .88F * out(in)) * out;
    }

    private static void well(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, Piece.TIME_WELL_SHUT, 0)) return;
        float g = core(t), f = smooth(0, 5, t), ball = .85F * g;
        Vec3 at = a.origin(), n = norm(a.target().subtract(at), UP), see = norm(c.camera().subtract(at), UP), u = side(n), v = n.cross(u);
        float run = t * .012F;
        if (c.solid()) { ball(c, at, ball, VOID); torn(c, a, t, g); }
        else {
            // The light goes out of the air round it: a wide dark, day and night.
            if (c.soft()) { c.glow(at, ball * 4.4F, VOID, .5F * f); c.glow(at, ball * 2.2F, DUSK, .6F * f); }
            else { c.glow(at, ball * 2.6F, DEEP, .4F * f); c.ring(at, see, ball * 1.12F, .3F * g, 0, TWO_PI, DEEP, .55F * f); }
            c.ring(at, see, ball * 1.06F, c.soft() ? .2F * g : .09F * g, 0, TWO_PI, c.soft() ? DUSK : ICE, (c.soft() ? .7F : .95F) * f);
        }
        // Its hours: the rim they stood on, and the two arms they come in on.
        marks(c, at, n, RIM * g, .3F, .1F, -run * .5F, true, f * .9F);
        for (int arm = 0; arm < ARMS; arm++) {
            Vec3[] pts = new Vec3[STEPS + 1];
            float[] wide = new float[STEPS + 1], thin = new float[STEPS + 1], al = new float[STEPS + 1], under = new float[STEPS + 1];
            for (int i = 0; i <= STEPS; i++) {
                float k = i / (float) STEPS;
                pts[i] = arm(at, u, v, k, arm, run, ball, g);
                wide[i] = (.34F - .2F * k) * g; thin[i] = wide[i] * .3F;
                al[i] = f * smooth(0, .25F, k) * (.35F + .65F * k); under[i] = unit(al[i] * .55F * day(c));
            }
            if (c.soft()) c.ribbon(pts, wide, DUSK, under);
            else if (c.glow()) for (int half = 0; half < 2; half++) {
                // Gold until it is most of the way in, then violet.
                int from = half == 0 ? 0 : STEPS / 2, count = STEPS / 2 + 1;
                Vec3[] p = java.util.Arrays.copyOfRange(pts, from, from + count);
                c.ribbon(p, java.util.Arrays.copyOfRange(wide, from, from + count), half == 0 ? AMBER : DEEP, scaled(al, from, count, .4F));
                c.ribbon(p, java.util.Arrays.copyOfRange(thin, from, from + count), half == 0 ? GOLD : ICE, scaled(al, from, count, .8F));
            }
            int hours = minimal() ? 6 : 14;
            for (int i = 0; i < hours; i++) {
                // Quick to leave, slow to arrive: they crowd together the nearer they get, and never quite stop.
                float q = frac(t * .011F + i / (float) hours + arm * .5F / hours), k = 1 - (1 - q) * (1 - q);
                Vec3 p = arm(at, u, v, k, arm, run, ball, g), out = norm(p.subtract(at), UP);
                float there = f * unit(q * 8) * unit((1 - q) * 9), size = (2.6F - 1.5F * k) * Math.max(.4F, g);
                float[] col = mix(GOLD, VIOLET, smooth(.35F, .8F, k));
                if (c.solid()) { if (there > .05F) { bar(c, p, out, there, i % 3 == 0, size, false, col); } }
                else if (c.glow()) c.glow(p, .22F * size, mix(AMBER, DEEP, smooth(.35F, .8F, k)), .55F * there);
            }
        }
        // Where it hangs, the ground under it is in the dark.
        if (c.soft()) { Vec3 floor = ground(c, at, 9); if (floor != null) c.disc(floor.add(0, .05, 0), UP, 3.6F * g, VOID, .55F * f * day(c) / 1.9F, 0); }
    }

    private static float[] scaled(float[] al, int from, int count, float by) {
        float[] out = new float[count];
        for (int i = 0; i < count; i++) out[i] = al[from + i] * by;
        return out;
    }

    /** A point on one of the arms: {@code k} 0 at the rim, 1 where it goes into the black. */
    private static Vec3 arm(Vec3 at, Vec3 u, Vec3 v, float k, int arm, float run, float ball, float g) {
        float r = lerp(1 - (1 - k) * (1 - k) * .55F - .45F * (1 - k), RIM * g, ball * 1.05F), ang = arm * PI + run * TWO_PI + TURNS * TWO_PI * k * (.6F + .4F * k);
        return at.add(u.scale(cos(ang) * r)).add(v.scale(sin(ang) * r));
    }

    /** Pieces of the ground under it, come loose and gone up into it: each its own block, smaller the further in it is. */
    private static void torn(Canvas c, Active a, float t, float g) {
        if (minimal() || t < 4) return;
        Vec3 at = a.origin();
        for (int i = 0; i < 14; i++) {
            float life = 30 + 14 * hash(a.seed(), i), since = t - 4 - life * hash(a.seed(), i + 40), q = since / life;
            if (since < 0) continue;
            int go = (int) q, key = i + 97 * go;
            float k = q - go, ang = TWO_PI * hash(a.seed(), key + 1), r = 1.4F + 3.8F * hash(a.seed(), key + 2);
            Vec3 from = ground(c, at.add(cos(ang) * r, 0, sin(ang) * r), 9);
            if (from == null || t - since + go * life > SingularityService.LIFETIME) continue;
            BlockState ground = c.level.getBlockState(BlockPos.containing(from).below());
            float in = k * k * (1.5F - .5F * k), turn = 2.4F * in, s = (.13F + .13F * hash(a.seed(), key + 3)) * (1 - .8F * in) * Math.min(1, k * 7) * (.3F + .7F * g);
            Vec3 p = from.lerp(at, in), off = p.subtract(at).multiply(1, 0, 1);
            p = new Vec3(at.x + off.x * cos(turn) - off.z * sin(turn), p.y + .5 * sin(PI * in), at.z + off.x * sin(turn) + off.z * cos(turn));
            c.block(ground, p, s, s, s, ang + since * .16F * (1 - .7F * in), since * .11F * (1 - .7F * in), i);
        }
    }

    /** The top of what is under {@code at}, no more than {@code deep} blocks down; null if there is nothing there. */
    private static Vec3 ground(Canvas c, Vec3 at, int deep) {
        if (c.level == null) return null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(floor(at.x), floor(at.y) + 1, floor(at.z));
        for (int i = 0; i <= deep; i++, p.move(0, -1, 0)) {
            BlockState s = c.level.getBlockState(p);
            if (s.isCollisionShapeFullBlock(c.level, p)) return new Vec3(at.x, p.getY() + 1, at.z);
        }
        return null;
    }

    /** It lets go: the black shuts to a point, and every hour that went in comes out at once. Scale how far it throws; under 1, it only goes out. */
    private static void shut(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), n = norm(a.target().subtract(at), UP), see = norm(c.camera().subtract(at), UP);
        boolean fizzle = a.scale() < 1;
        float reach = fizzle ? 2 : a.scale(), age = t - 4;
        if (age < 0) {
            float k = in(t / 4);
            if (c.solid()) ball(c, at, .4F * (1 - k), VOID);
            loop(c, at, see, 3 * (1 - k) + .05F, .12F, false, 1);
            marks(c, at, n, RIM * (1 - k) + .1F, .3F, .1F, .6F * k, true, 1);
            return;
        }
        float f = 1 - smooth(8, 20, age), k = out(age / 9);
        if (c.glow() && age < 7) { c.glow(at, (fizzle ? 1.2F : 3.4F) * (1 - age / 7), PALE, 1 - age / 7); c.glow(at, (fizzle ? 2 : 6) * (1 - age / 7), DEEP, .5F * (1 - age / 7)); }
        if (fizzle) { tick(c, at, see, age, true, 1.6F, .8F); return; }
        // Flat out along the way it leaned, as wide as it throws, and across the ground under it.
        loop(c, at, n, reach * k, .5F * (1 - .7F * k), true, f * (1 - smooth(4, 13, age)));
        marks(c, at, n, reach * k * .92F, .7F, .16F, .1F * k, true, f * (1 - smooth(6, 15, age)));
        Vec3 floor = ground(c, at, 7);
        if (floor != null) {
            Vec3 on = floor.add(0, .07, 0);
            TimeShapes.face(c, on, UP, reach * .55F * k, HOUR + age * .02F, MINUTE + age * .12F, true, f * .9F);
            if (c.soft() && age < 18) for (int i = 0; i < (minimal() ? 6 : 14); i++) {
                float g = i * TWO_PI / 14, s = (.35F + .5F * hash(a.seed(), i)) * (1 + .06F * age);
                c.cloud(on.add(cos(g) * reach * k * .95, .25, sin(g) * reach * k * .95), s, s * .6F, s, i, g + age * .03F, .24F * (1 - age / 18), Shades.smoke(c, DUST, 0));
            }
        }
        int many = minimal() ? 10 : 26;
        for (int i = 0; i < many; i++) {
            float g = i * 2.39996F, y = 1 - 2 * (i + .5F) / many, w = sqrt(1 - y * y), speed = .55F + .5F * hash(a.seed(), i + 60);
            Vec3 dir = new Vec3(cos(g) * w, y * .7 + .25, sin(g) * w), p = at.add(dir.scale(reach * .62 * out(age / 12) * speed)).add(0, -.006 * age * age, 0);
            Vec3 out = dir.scale(cos(age * speed)).add(side(dir).scale(sin(age * speed)));
            if (f > .05F) bar(c, p, norm(out, UP), f, i % 3 == 0, 2.2F, age < 4);
        }
    }

    /** A plain ball, solid, all one colour: only its outline tells you it is round. */
    private static void ball(Canvas c, Vec3 at, float r, float[] col) {
        if (r <= .02F) return;
        int across = 20, up = 12;
        for (int i = 0; i < across; i++) for (int j = 0; j < up; j++) {
            float a0 = i * TWO_PI / across, a1 = (i + 1) * TWO_PI / across, b0 = j * PI / up, b1 = (j + 1) * PI / up;
            quad(c, on(at, r, a0, b0), on(at, r, a0, b1), on(at, r, a1, b1), on(at, r, a1, b0), col, 1, 1, 1, 1);
        }
    }
    private static Vec3 on(Vec3 at, float r, float a, float b) { return at.add(cos(a) * sin(b) * r, cos(b) * r, sin(a) * sin(b) * r); }

    // ---- Fire that time has hold of

    /** A blast with its time stopped: the whole fireball, in the air, not one billow of it moving, and the clock that stopped it. */
    private static void hanging(Canvas c, TimeFires.Fire fire) {
        Vec3 at = fire.center;
        float r = (float) fire.heart();
        int billows = minimal() ? 9 : 20;
        if (c.soft()) {
            c.cloud(at, r * .7F, r * .7F, r * .7F, 3, 0, 1, Shades.fire(1));
            for (int i = 0; i < billows; i++) {
                Vec3 dir = round(i, billows);
                float s = r * (.38F + .2F * hash(fire.seed, i)), out = r * (.62F + .16F * hash(fire.seed, i + 30));
                boolean smoke = i % 4 == 3;
                c.cloud(at.add(dir.scale(out)), s, s, s, i, i * 1.7F, .94F, smoke ? Shades.smoke(c, SMOKE, .5F) : Shades.fire(.62F + .3F * hash(fire.seed, i + 60)));
            }
        } else if (c.glow()) {
            c.glow(at, r * 3, FLAME, .4F); c.glow(at, r * 1.7F, EMBER, .45F);
            tongues(c, fire, r * .8F, r * 1.55F, r * .2F, 1);
        } else debris(c, fire, r * 1.45F, 0);
        // What holds it is violet, and has stopped.
        loop(c, at, UP, r * 1.95F, .1F, false, 1);
        marks(c, at, UP, r * 2.05F, .13F * r, .035F * r + .04F, 0, false, 1);
        TimeShapes.face(c, at.add(0, r * 1.95, 0), toward(c, at), Math.min(1.1F, r * .5F), HOUR, MINUTE, false, 1);
    }

    /** One going off where time is slowed: a wall of fire rolling outward, its middle already smoke. */
    private static void rolling(Canvas c, TimeFires.Fire fire) {
        Vec3 at = fire.center;
        float front = Math.max(.4F, (float) fire.front(c.partial)), spent = unit(front / (float) fire.reach), f = sqrt(1 - spent);
        if (f <= .02F) return;
        int billows = minimal() ? 12 : 34;
        float run = (float) (c.now() % 24000);
        if (c.soft()) {
            for (int i = 0; i < billows; i++) {
                Vec3 dir = round(i, billows);
                float s = (.5F + front * .24F) * (.75F + .5F * hash(fire.seed, i)), heat = (.95F - .6F * spent) * (.75F + .4F * hash(fire.seed, i + 60));
                c.cloud(at.add(dir.scale(front - s * .55F)), s, s * .92F, s, i, i * 1.7F + run * .006F, .9F * f, heat > .42F ? Shades.fire(heat) : Shades.smoke(c, SMOKE, heat));
            }
            for (int i = 0; i < 6; i++) {
                Vec3 dir = round(i, 6);
                float s = .5F + front * .2F;
                c.cloud(at.add(dir.scale(front * .35)), s, s, s, i + 40, i + run * .004F, .5F * f * smooth(.1F, .35F, spent), Shades.smoke(c, SMOKE, .2F * (1 - spent)));
            }
        } else if (c.glow()) {
            c.glow(at, front * 1.7F + 1, FLAME, .34F * f); c.glow(at, (float) fire.heart() * 1.5F * (1 - spent), WHITE, .7F * f);
            tongues(c, fire, front * .85F, front + .7F + .12F * front, .16F + front * .05F, f);
        } else debris(c, fire, front * 1.04F, run * .02F);
        // The clock it is late by goes out along the ground with it.
        Vec3 floor = ground(c, at, 4);
        if (floor != null) { loop(c, floor.add(0, .08, 0), UP, front, .12F, true, f); marks(c, floor.add(0, .08, 0), UP, front * 1.02F, .3F, .07F, 0, true, f); }
    }

    /** Licks of flame off a fireball, each a tapered curl. */
    private static void tongues(Canvas c, TimeFires.Fire fire, float from, float to, float wide, float alpha) {
        int many = minimal() ? 8 : 22;
        for (int i = 0; i < many; i++) {
            Vec3 dir = round(i, many), over = side(dir).scale((hash(fire.seed, i + 80) - .5) * .9).add(0, .3 * hash(fire.seed, i + 100), 0);
            float far = from + (to - from) * (.5F + .5F * hash(fire.seed, i + 120));
            Vec3[] pts = new Vec3[5];
            float[] w = new float[5], thin = new float[5], al = new float[5];
            for (int j = 0; j < 5; j++) {
                float k = j / 4F;
                pts[j] = fire.center.add(dir.scale(lerp(k, from, far))).add(over.scale((far - from) * k * k));
                w[j] = wide * (1 - k) * (1 - k * .3F) + .01F; thin[j] = w[j] * .45F; al[j] = alpha * (1 - .35F * k);
            }
            c.ribbon(pts, w, FLAME, al); c.ribbon(pts, thin, EMBER, al);
        }
    }

    /** What it was throwing, still being thrown. */
    private static void debris(Canvas c, TimeFires.Fire fire, float far, float turn) {
        Vec3 floor = ground(c, fire.center, 4);
        if (floor == null) return;
        BlockState ground = c.level.getBlockState(BlockPos.containing(floor).below());
        for (int i = 0; i < (minimal() ? 5 : 14); i++) {
            float g = TWO_PI * hash(fire.seed, i + 140), up = .15F + .9F * hash(fire.seed, i + 160), s = .09F + .13F * hash(fire.seed, i + 180), r = far * (.75F + .45F * hash(fire.seed, i + 200));
            c.block(ground, fire.center.add(cos(g) * cos(up) * r, sin(up) * r, sin(g) * cos(up) * r), s, s, s, g + turn, up * 2 + turn * .7F, i);
        }
    }

    /** Points spread evenly over a ball. */
    private static Vec3 round(int i, int n) {
        float y = 1 - 2 * (i + .5F) / n, w = sqrt(1 - y * y), g = i * 2.39996F;
        return new Vec3(cos(g) * w, y, sin(g) * w);
    }
}
