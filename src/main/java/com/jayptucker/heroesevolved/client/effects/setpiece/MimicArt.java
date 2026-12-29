package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.MimicFigures.Line;
import com.jayptucker.heroesevolved.client.effects.setpiece.MimicFigures.Stood;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.effects.setpiece.ShadeOutline.Cast;
import com.jayptucker.heroesevolved.gifted.GuardGeometry;
import com.jayptucker.heroesevolved.mimicry.MetEveryone;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.mimicry.MimicGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicMotion;
import com.jayptucker.heroesevolved.mimicry.MimicSkills;
import com.jayptucker.heroesevolved.mimicry.MimicUltimates.EverythingAtOnce;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.MimicThread.*;
import static net.minecraft.util.Mth.*;

/**
 * Empathic Mimicry: everything it does is somebody else, so everything it draws is people. A glimpse of you, left standing where you did it, that steps
 * into them when they do it too. Whoever they remember, coming out of them one after another in their own colours, each doing the thing they're known for.
 * And the thread that ties all of them together, which is gold.
 *
 * <p>There are three things to draw with, and no others: a body's edge ({@link MimicFigures}), thread, and the marks thread and hands leave ({@link
 * MimicThread}). Gold's the empath's own; ivory is two people being the same; any other colour is somebody else's power. {@link MimicBody} has what they
 * wear all the time.
 */
final class MimicArt {
    private MimicArt() {}

    static void draw(Canvas c, Active a, float t) {
        if (c.solid() && a.piece() != Piece.MIMIC_LANDED) return;
        LivingEntity on = a.bound(c) instanceof LivingEntity l ? l : null;
        switch (a.piece()) {
            case MIMIC_GLIMPSE -> glimpse(c, a, t, on);
            case MIMIC_GONE -> gone(c, a, t);
            case MIMIC_KEPT -> kept(c, a, t, on);
            case MIMIC_STEPS_IN -> stepsIn(c, a, t, on);
            case MIMIC_ONE -> one(c, a, t, on);
            case MIMIC_TOGETHER -> together(c, a, t, on);
            case MIMIC_LANDS -> lands(c, a, t);
            case MIMIC_LANDED -> landed(c, a, t);
            case MIMIC_ROUND -> round(c, a, t, on);
            case MIMIC_KEEPS_UP -> keepsUp(c, a, t, on);
            case MIMIC_PALM -> palm(c, a, t);
            case MIMIC_RETURNS -> returns(c, a, t);
            case MIMIC_THREAD -> thread(c, a, t, on);
            case MIMIC_LENT -> lent(c, a, t);
            case MIMIC_KNOWS -> knows(c, a, t, on);
            case MIMIC_ABOUT -> about(c, a, t, on);
            case MIMIC_GUARD, MIMIC_GUARDED, MIMIC_GUARD_OVER -> guard(c, a, t, on);
            case MIMIC_EVERYONE -> everyone(c, a, t, on);
            case MIMIC_QUIET -> quiet(c, a, t, on);
            case MIMIC_SIMON -> simon(c, a, t, on);
            case MIMIC_REMEMBERS, MIMIC_CHORUS -> ring(c, a, t, on);
            case MIMIC_FEET -> feet(c, a, t);
            case MIMIC_SLAP -> slap(c, a, t);
            case MIMIC_RINGS -> rings(c, a, t, on);
            case MIMIC_WAKE -> wake(c, a, t, on);
            case MIMIC_ATTUNE -> attune(c, a, t, on);
            case MIMIC_IMPRINT -> imprint(c, a, t, on);
            case MIMIC_SHIFT -> shift(c, a, t, on);
            case MIMIC_VOICE -> voice(c, a, t);
            case MIMIC_LASH -> lash(c, a, t, on);
            case MIMIC_SURGE -> surge(c, a, t, on);
            case MIMIC_CALM -> calm(c, a, t, on);
            case MIMIC_ABSORB -> absorb(c, a, t, on);
            case MIMIC_SENSE -> sense(c, a, t, on);
            case MIMIC_OVERCHARGE -> overcharge(c, a, t, on);
            case MIMIC_ULT_ALL -> everything(c, a, t, on);
            case MIMIC_ULT_GIFT -> gift(c, a, t, on);
            default -> { }
        }
    }

    // ---- Where things are on somebody

    /** Over the heart, on whatever way the body's bent. */
    static Vec3 heart(Canvas c, Entity e) {
        if (e instanceof Player p) {
            BodyTrace.follow(p);
            BodyTrace.Limbs l = MimicFigures.own(p) ? null : BodyTrace.of(p);
            return l == null ? MimicGeometry.heart(p, c.partial) : l.chest.lerp(l.spine, -.18);
        }
        return e instanceof LivingEntity l ? MimicGeometry.chest(l, c.partial).add(ahead(c, l).scale(l.getBbWidth() * .4)) : e.getPosition(c.partial).add(0, e.getBbHeight() * .6, 0);
    }
    static Vec3 ahead(Canvas c, LivingEntity e) { float yaw = rotLerp(c.partial, e.yBodyRotO, e.yBodyRot) * DEG_TO_RAD; return new Vec3(-sin(yaw), 0, cos(yaw)); }
    static Vec3 chest(Canvas c, Entity e) { return e.getPosition(c.partial).add(0, e.getBbHeight() * .62, 0); }
    static Vec3 hand(Canvas c, LivingEntity e, boolean main) {
        BodyTrace.Limbs l = e instanceof Player && !MimicFigures.own(e) ? BodyTrace.of(e) : null;
        if (l != null) return l.hand[BodyAnchors.rightHanded(e) == main ? 0 : 1];
        return MimicGeometry.hand(e, c.partial, main, .8F);
    }
    private static Entity other(Canvas c, int id) { return id <= 0 || c.level == null ? null : c.level.getEntity(id); }
    private static int clock(Canvas c) { return (int) (c.level.getGameTime() % 24000); }
    private static double beat(Canvas c, double every) { return (c.now() % 24000) % every / every; }

    // ---- What's been seen

    /** Whether this one's been used, or put away, or has gone. */
    private static boolean over(Active a) {
        for (Piece by : new Piece[]{Piece.MIMIC_GONE, Piece.MIMIC_STEPS_IN, Piece.MIMIC_KEPT}) for (Active o : SetPieceClient.running(by)) if (o.seed() == a.seed() && o.start() >= a.start()) return true;
        return false;
    }
    /** Somebody, doing it. First it's round them; then they've gone on, and it hasn't. */
    private static void glimpse(Canvas c, Active a, float t, LivingEntity who) {
        float life = a.scale() * 20;
        if (t > life || over(a)) return;
        Stood s = MimicFigures.kept(a.seed());
        if (s == null) {
            if (who == null || MimicFigures.own(who)) return;
            Cast now = MimicFigures.live(who);
            if (now == null) return;
            if (t < 3) { MimicFigures.draw(c, now, who.getPosition(c.partial), 0, 1, new Line(GOLD, .9F * smooth(0, 2, t)).out(.02).fill(0)); return; }
            MimicFigures.keep(a.seed(), now, who.getPosition(c.partial));
            s = MimicFigures.kept(a.seed());
        }
        boolean bright = SetPieceClient.running(Piece.MIMIC_GLIMPSE).stream().filter(o -> !over(o)).max(Comparator.comparingLong(Active::start)).orElse(a).seed() == a.seed();
        // The one they'd do is the last one, and it breathes. The others are only just there.
        float left = clamp((life - t) / 14, 0, 1), breath = .5F + .5F * sin((float) (c.now() % 24000) * .22F);
        MimicFigures.draw(c, s.cast(), s.feet(), 0, 1, bright ? new Line(GOLD, left * (.82F + .18F * breath)).fill(.13 + .05 * breath).wide(1.1) : new Line(GOLD, left * .42F).fill(.05).wide(.8));
    }
    private static void gone(Canvas c, Active a, float t) {
        Stood s = MimicFigures.kept(a.seed());
        if (s != null) MimicFigures.draw(c, s.cast(), s.feet().add(0, .02 * t, 0), 0, 1 - .02 * t, new Line(GOLD, .5F * (1 - t / 6)).fill(0));
    }
    /** Small, over the heart, and kept. */
    private static void kept(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null || MimicFigures.own(on)) return;
        Stood s = MimicFigures.kept(a.seed());
        Cast cast = s != null ? s.cast() : MimicFigures.live(on);
        if (cast == null) return;
        Vec3 heart = heart(c, on).add(ahead(c, on).scale(.1));
        double k = smooth(0, 9, t), size = 1 - k * (1 - .24 / Math.max(.5, cast.top)), high = cast.top * size;
        Vec3 from = s != null ? s.feet() : on.getPosition(c.partial), to = heart.subtract(0, high * .5, 0);
        float f = fade(t, a.piece().ticks, 1, 7);
        MimicFigures.draw(c, cast, from.lerp(to, k), 360 * k, size, new Line(GOLD, f).fill(.3).wide(1 - .4 * k));
        if (t > 8) struck(c, heart, ahead(c, on), .3, GOLD, IVORY, (t - 8) / 9, 7, a.seed());
    }
    /** It crosses to them, and gets in. Anybody watching sees something gold close on them from outside, and them move. */
    private static void stepsIn(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 feet = on.getPosition(c.partial);
        Stood s = MimicFigures.kept(a.seed());
        if (s != null) {
            double k = smooth(-1, 6, t);
            // Two of it behind, for how fast it's going.
            for (int i = 0; i < 3; i++) {
                double at = Math.clamp(k - i * .13 * (1 - k), 0, 1);
                MimicFigures.draw(c, s.cast(), s.feet().lerp(feet, at), 0, 1, new Line(GOLD, (1 - smooth(4, 8, t)) * (i == 0 ? 1 : .34F / i)).fill(i == 0 ? .2 : 0));
            }
        }
        float shut = smooth(0, 5, t);
        MimicFigures.round(c, on, new Line(mix(GOLD, IVORY, shut * .6F), smooth(s != null ? 4 : 0, s != null ? 6 : 3, t) * (1 - smooth(8, 14, t))).out(s != null ? .03 : .03 + .55 * (1 - shut)).fill(.12 * shut));
    }

    // ---- Everybody they remember

    /** Somebody comes out of them, goes over there, and does it. */
    private static void one(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        int power = Math.max(0, Math.round(a.scale()) - 1), which = a.seed() & 15;
        someone(c, on, 1 + which, power, a.origin(), a.target(), other(c, a.seed() >>> 4), t, MimicGeometry.ALL_GETS_THERE, a.piece().ticks);
    }
    /** One of them, out of {@code of}: from {@code from} to {@code to} by {@code there}, does it at {@code foe}, and is gone by {@code life}. */
    private static void someone(Canvas c, LivingEntity of, int slot, int power, Vec3 from, Vec3 to, Entity foe, float t, float there, float life) {
        float[] col = tint(power);
        double k = 1 - Math.pow(1 - Math.clamp(t / there, 0, 1), 1.8);
        Vec3 at = from.lerp(to, k), look = foe != null ? foe.getPosition(c.partial).subtract(at) : to.subtract(from);
        Cast cast = MimicFigures.of(of, slot, power, 5 + t);
        if (cast == null) return;
        double turn = MimicFigures.facing(of, c.partial, look.horizontalDistanceSqr() < .04 ? ahead(c, of) : look);
        float a = 1 - smooth(life - 7, life, t);
        MimicFigures.draw(c, cast, at, turn, 1, new Line(col, a).fill(.24).wide(1.15));
        if (t < there + 1) for (int i = 1; i < 4; i++) {
            double back = Math.clamp(k - i * .14, 0, 1);
            MimicFigures.draw(c, cast, from.lerp(to, back), turn, 1, new Line(col, .3F / i * a).fill(0));
        }
        // Still tied to who they came out of.
        if (t < life - 4) cord(c, hang(heart(c, of), at.add(0, cast.top * .66, 0), .1 + .25 * (1 - k), .12 * (1 - smooth(there, there + 5, t)), t), .03, col, .75F * a);
        if (t > there - .5) {
            Vec3 hit = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .58, 0) : to.add(0, .1, 0), out = foe != null ? at.add(0, cast.top * .6, 0).subtract(hit) : UP;
            struck(c, foe != null ? hit.add(out.normalize().scale(foe.getBbWidth() * .45)) : hit, out, .85, col, IVORY, (t - there + .5) / 9, 9, slot * 31);
        }
    }
    /** All of them, stood round: while somebody's thinking who it was, and while everybody's fighting. */
    private static void ring(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        boolean chorus = a.piece() == Piece.MIMIC_CHORUS;
        if (chorus && SetPieceClient.superseded(a, Piece.MIMIC_CHORUS, c.level.getGameTime())) return;
        int[] who = chorus ? unpack(a.seed()) : carried(on);
        float f = chorus ? (SetPieceClient.goesOn(a) ? 1 : smooth(0, 5, t)) * (1 - smooth(a.piece().ticks - 3, a.piece().ticks, t)) : fade(t, a.piece().ticks, 6, 10);
        Vec3 feet = on.getPosition(c.partial), heart = heart(c, on);
        for (int i = 0; i < who.length; i++) {
            Vec3 at = MimicGeometry.ring(feet, i, who.length, c.now());
            boolean out = chorus && striking(on.getId(), i, a);
            Cast cast = MimicFigures.of(on, 24 + i, who[i], 9 + (float) Math.sin(c.now() % 24000 * .1 + i) * 1.5F);
            Vec3 way = chorus ? at.subtract(feet) : feet.subtract(at);
            if (cast == null || out) continue;
            // Whoever it was comes forward, last of all.
            float mine = chorus ? 1 : .55F + .45F * (i == 0 ? smooth(16, 21, t) : 1 - smooth(16, 21, t));
            MimicFigures.draw(c, cast, at, MimicFigures.facing(on, c.partial, way), .94, new Line(tint(who[i]), f * mine).fill(chorus ? .16 : .1));
            cord(c, hang(heart, at.add(0, cast.top * .62, 0), .16, 0, 0), .024, tint(who[i]), .6F * f * mine);
        }
    }
    /** Whether that one's away hitting somebody. */
    private static boolean striking(int of, int which, Active ring) {
        for (Active o : SetPieceClient.running(Piece.MIMIC_ONE)) if (o.entity() == of && Math.round(o.scale()) - 1 == unpack(ring.seed())[which] && o.age(0) < o.piece().ticks) return true;
        return false;
    }
    /** The powers packed in a Chorus's seed: five bits each, and how many from bit 27. */
    private static int[] unpack(int packed) {
        int[] out = new int[Math.min(5, packed >>> 27 & 7)];
        for (int i = 0; i < out.length; i++) out[i] = packed >>> i * 5 & 31;
        return out;
    }
    /** Whoever this one's told everybody they carry. */
    static int[] carried(LivingEntity e) {
        ClientReserves.Held h = ClientReserves.get(e.getId(), "empathic_mimicry");
        if (h == null) return new int[0];
        int[] out = new int[Math.min(MetEveryone.CARRIED, Math.round(h.amount))];
        for (int i = 0; i < out.length; i++) out[i] = MetEveryone.carried(h.flags, i);
        return out;
    }

    /** Everybody they ever met, from every side, all at once. */
    private static void everyone(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 feet = on.getPosition(c.partial);
        int[] known = carried(on);
        int many = 11;
        for (int i = 0; i < many; i++) {
            float late = t - i * .55F;
            if (late < 0 || late > 9) continue;
            int power = i < known.length ? known[i] : (int) (hash(on.getId(), i) * 27.9F);
            double angle = i * 2.4 + 1, k = smooth(0, 7, late) * smooth(0, 7, late);
            Vec3 from = feet.add(Math.cos(angle) * 4.6, 0, Math.sin(angle) * 4.6);
            Cast cast = MimicFigures.of(on, 40 + i, power, 4 + late);
            if (cast != null) MimicFigures.draw(c, cast, from.lerp(feet, k), MimicFigures.facing(on, c.partial, feet.subtract(from)), 1, new Line(tint(power), smooth(0, 2, late) * (1 - smooth(7.5F, 9, late))).fill(.18));
        }
        // And then it's all of them, and it doesn't quite fit.
        float in = smooth(5, 11, t), f = in * (1 - smooth(24, 34, t));
        for (int i = 0; i < 4; i++) MimicFigures.round(c, on, new Line(tint(i < known.length ? known[i] : (int) (hash(on.getId(), i) * 27.9F)), f * (1 - i * .18F)).out(.05 + i * .085 * (1 + .25 * sin(t * .9F + i * 2))).fill(0));
        if (t > 7) struck(c, chest(c, on), ahead(c, on), 1.1, GOLD, IVORY, (t - 7) / 16, 13, on.getId());
    }
    /** And then nobody. All of it's come off them, and it's lying there. */
    private static void quiet(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 heart = heart(c, on), feet = on.getPosition(c.partial);
        for (int i = 0; i < 6; i++) {
            float age = t - i * 1.6F, f = 1 - smooth(26, 40, age);
            if (age < 0 || f <= 0) continue;
            double ang = i * 1.05 + .4, fall = Math.min(1, age * age / 70);
            Vec3 end = feet.add(Math.cos(ang) * (.45 + .35 * fall), .04, Math.sin(ang) * (.45 + .35 * fall)), top = heart.lerp(feet.add(Math.cos(ang + .5) * .3, .04, Math.sin(ang + .5) * .3), fall);
            cord(c, hang(top, top.lerp(end, .4 + .6 * fall), .3 * (1 - fall), .16 * fall, 0), .03, mix(GOLD, GREY, smooth(0, 9, age)), f);
        }
        float life = a.scale() * 20, f = smooth(4, 14, t) * (1 - smooth(life - 12, life, t)), shrinks = smooth(4, 26, t);
        MimicFigures.round(c, on, new Line(GREY, .5F * f).out(.5 - .46 * shrinks).fill(0).wide(.8));
    }

    // ---- In step

    /** The same thing, on the same beat. */
    private static void together(Canvas c, Active a, float t, LivingEntity on) {
        Entity with = other(c, a.seed());
        float f = fade(t, a.piece().ticks, 1, 14);
        double much = Math.min(1, a.scale()), jumps = .02 + .16 * (1 - smooth(0, 6, t));
        if (on != null) MimicFigures.round(c, on, new Line(IVORY, (float) (f * much)).out(jumps).fill(.08));
        if (with instanceof LivingEntity l) MimicFigures.round(c, l, new Line(IVORY, (float) (f * much)).out(jumps).fill(.08));
        if (on == null || with == null) return;
        // Pulled tight, and it hums.
        Vec3[] line = hang(heart(c, with), heart(c, on), .02, .22 * Math.exp(-t * .16), t);
        cord(c, line, .042, mix(GOLD, IVORY, .5F), f);
        knot(c, line, .5 - .5 * smooth(0, 7, t), .06, IVORY, f); knot(c, line, .5 + .5 * smooth(0, 7, t), .06, IVORY, f);
    }
    /** One blow with two people in it: two hands, side by side. */
    private static void lands(Canvas c, Active a, float t) {
        Vec3 way = a.target().subtract(a.origin()).multiply(1, 0, 1), out = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize(), side = out.cross(UP);
        Entity on = a.bound(c);
        Vec3 at = (on != null ? on.getPosition(c.partial).add(0, on.getBbHeight() * .58, 0) : a.origin()).add(out.scale(on == null ? .4 : on.getBbWidth() * .52));
        float f = fade(t, a.piece().ticks, .5F, 9);
        double big = .3 + .08 * Math.min(3, a.scale()), apart = big * (.52 + .5 * (1 - smooth(0, 3, t)));
        print(c, at.add(side.scale(apart)), out, turn(out, 0).cross(out).add(side.scale(.18)), big, false, GOLD, f);
        print(c, at.subtract(side.scale(apart)), out, turn(out, 0).cross(out).subtract(side.scale(.18)), big, true, IVORY, f);
        struck(c, at, out, 1.1 + .2 * a.scale(), GOLD, IVORY, t / 12, 14, a.entity());
    }
    /** Down together: the ground gives under each of them, and where the two meet, it jumps. */
    private static void landed(Canvas c, Active a, float t) {
        Vec3 one = a.origin(), two = a.target();
        boolean both = one.distanceToSqr(two) > .3 && one.distanceToSqr(two) < 400;
        double reach = Math.max(1.5, a.scale()), k = smooth(0, 12, t), r = .4 + (reach - .4) * k;
        for (int w = 0; w < (both ? 2 : 1); w++) {
            Vec3 at = w == 0 ? one : two;
            int many = 14;
            for (int i = 0; i < many; i++) {
                double ang = Math.PI * 2 * (i + (w == 0 ? 0 : .5) + .3 * hash(w, i)) / many, far = .7 + (reach - .9) * (i % 3) / 2.4;
                float mine = t - (float) (far / reach) * 9;
                Vec3 spot = at.add(Math.cos(ang) * far, 0, Math.sin(ang) * far);
                double meets = both ? Math.max(0, 1 - Math.abs(spot.distanceTo(one) - spot.distanceTo(two)) / 1.4) : 0;
                if (c.solid()) hop(c, spot, mine, .26 + .3 * hash(w + 3, i) + .5 * meets, i);
            }
            if (c.solid()) continue;
            Vec3 flat = at.add(0, .05, 0);
            float f = 1 - smooth(7, 20, t);
            // A wave of it, as rope: round, and out.
            Vec3[] p = new Vec3[49];
            for (int i = 0; i < p.length; i++) { double ang = Math.PI * 2 * i / 48; p[i] = flat.add(Math.cos(ang) * r, .06 * Math.sin(ang * 9 + t), Math.sin(ang) * r); }
            cord(c, p, .06, w == 0 ? GOLD : IVORY, f);
            for (int side = 0; side < 2; side++) footprint(c, flat.add(new Vec3(side == 0 ? .16 : -.16, 0, 0)), new Vec3(0, 0, 1), .3, side == 1, w == 0 ? GOLD : IVORY, 1 - smooth(14, 26, t));
        }
    }
    /** A piece of whatever the ground is, up and back down. */
    private static void hop(Canvas c, Vec3 at, float t, double high, int seed) {
        if (t <= 0 || t >= 12) return;
        BlockPos pos = BlockPos.containing(at.x, at.y - .3, at.z);
        BlockState state = c.level.getBlockState(pos);
        if (state.isAir() || state.getRenderShape() != RenderShape.MODEL) return;
        double u = t / 12, up = 4 * u * (1 - u) * high;
        float s = .2F + .12F * hash(seed, 5);
        c.block(state, at.add(0, up - .02, 0), s, s, s, seed * 47 + t * 14, (float) (up * 60), 0);
    }
    /** Round the back of them, by way of everywhere in between. */
    private static void round(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 d = a.target().subtract(a.origin()), side = d.cross(UP);
        side = side.lengthSqr() < 1e-4 ? Vec3.ZERO : side.normalize().scale(Math.min(1.6, d.length() * .35));
        Cast cast = MimicFigures.live(on);
        if (cast == null) return;
        boolean mine = MimicFigures.own(on);
        for (int i = 0; i < 5; i++) {
            double u = i / 5.0;
            float f = fade(t - i * .9F, 9, .5F, 7);
            if (f <= 0) continue;
            MimicFigures.draw(c, cast, a.origin().add(d.scale(u)).add(side.scale(4 * u * (1 - u))), (u - 1) * 90 * Math.signum(side.lengthSqr()), 1, new Line(GOLD, f * (mine ? .4F : .7F) * Math.min(1, .5F + a.scale() * .5F)).fill(.05));
        }
    }
    /** Whoever they're running behind has hold of the other end, and doesn't know. */
    private static void keepsUp(Canvas c, Active a, float t, LivingEntity on) {
        Entity with = other(c, a.seed());
        if (on == null || with == null || SetPieceClient.superseded(a, Piece.MIMIC_KEEPS_UP, c.level.getGameTime())) return;
        float f = (SetPieceClient.goesOn(a) ? 1 : smooth(0, 5, t)) * (1 - smooth(a.piece().ticks - 5, a.piece().ticks, t));
        Vec3 from = chest(c, with), to = heart(c, on);
        Vec3[] line = hang(from, to, slack(from, to, 5) * .5, .05, c.now() % 24000 * .3);
        cord(c, line, .032, GOLD, .85F * f);
        for (int i = 0; i < 2; i++) knot(c, line, (beat(c, 16) + i * .5) % 1, .05, IVORY, f);
        if (a.scale() > 1.5 && with instanceof LivingEntity l) MimicFigures.round(c, l, new Line(GOLD, .35F * f).fill(0).out(.03));
    }

    // ---- Their own hand

    private static void palm(Canvas c, Active a, float t) {
        boolean hit = a.scale() >= .5F;
        double big = a.scale() > 1.5 ? .5 : hit ? .4 : .3;
        Vec3 d = a.target().subtract(a.origin()), way = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
        Entity on = other(c, a.seed());
        Vec3 to = on != null ? new Vec3(on.getX(), a.target().y, on.getZ()).lerp(on.getPosition(c.partial).with(net.minecraft.core.Direction.Axis.Y, a.target().y), 1).subtract(way.multiply(1, 0, 1).scale(on.getBbWidth() * .55)) : a.target();
        float f = fade(t, hit ? 16 : 8, .4F, hit ? 7 : 6);
        double k = a.scale() > 1.5 ? 1 : smooth(-.5F, 2.2F, t);
        Vec3 at = a.origin().lerp(to, k), up = way.cross(UP).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : UP;
        print(c, at, way.scale(-1), up, big * (.8 + .2 * k) * (hit ? 1 : 1 + t * .05), false, GOLD, f);
        if (hit && t > 1.5) struck(c, at, way.scale(-1), big * 2.1, GOLD, IVORY, (t - 1.5) / (a.scale() > 1.5 ? 11 : 8), a.scale() > 1.5 ? 13 : 8, a.seed());
    }
    /** What was stopped goes back: all the thread that stopped it, thrown. */
    private static void returns(Canvas c, Active a, float t) {
        Entity on = other(c, a.seed());
        Vec3 to = on != null ? on.getBoundingBox().getCenter() : a.target(), d = to.subtract(a.origin()), dir = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
        double k = smooth(-1, 4, t);
        Vec3 head = a.origin().add(d.scale(k));
        float f = 1 - smooth(8, 14, t);
        if (t < 6) for (int i = 0; i < 3; i++) {
            Vec3[] coil = wound(a.origin().add(d.scale(Math.max(0, k - .45))), head, .02, .26 - i * .05, 2.6, t * 1.1 + i * 2.1, 1);
            cord(c, coil, .034, i == 0 ? IVORY : GOLD, 0, f);
        }
        if (t > 3) struck(c, to.subtract(dir.scale(on == null ? .3 : on.getBbWidth() * .5)), dir.scale(-1), 1.25, GOLD, IVORY, (t - 3) / 11, 12, a.seed());
    }

    // ---- Feel

    /** From somebody to their chest. It goes slack when they're near. Every second, something comes down it. */
    private static void thread(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        for (Active o : SetPieceClient.running(Piece.MIMIC_THREAD)) if (o != a && o.entity() == a.entity() && o.seed() == a.seed() && o.start() > a.start() && o.age(0) >= 2) return;
        boolean first = SetPieceClient.running(Piece.MIMIC_THREAD).stream().noneMatch(o -> o != a && o.entity() == a.entity() && o.seed() == a.seed() && o.start() < a.start());
        Entity from = other(c, a.seed());
        float f = (first ? 1 : smooth(0, 2, t) * .5F + .5F) * (1 - smooth(a.piece().ticks - 7, a.piece().ticks, t));
        // (In All of Them it's a friend's, and goes into the foe.)
        Vec3 there = from == null ? a.origin() : heart(c, from), here = a.origin().distanceToSqr(a.target()) > 1e-4 && from == on ? a.target() : heart(c, on);
        Vec3 reach = first ? there.lerp(here, smooth(0, 5, t)) : here;
        Vec3[] line = hang(there, reach, slack(there, here, 6), first ? .16 * Math.exp(-t * .2) : 0, t);
        cord(c, line, .036, GOLD, f);
        double u = beat(c, 24) * 1.9;
        knot(c, line, u, .055, IVORY, f); knot(c, line, u - .16, .045, GOLD, f * .8F);
    }
    /** A power, going along one: whoever it belongs to, about as big as your hand. */
    private static void lent(Canvas c, Active a, float t) {
        LivingEntity p = a.bound(c) instanceof LivingEntity l ? l : null;
        Entity to = other(c, a.seed());
        float[] col = tint(Math.round(a.scale()));
        Vec3 end = to != null && to != p ? heart(c, to) : a.target();
        float f = fade(t, a.piece().ticks, 2, 12), k = smooth(1, 13, t);
        Vec3[] line = hang(a.origin(), end, .3, .1 * Math.exp(-t * .1), t);
        cord(c, line, .034, mix(GOLD, col, k), f);
        if (p != null) {
            Cast cast = MimicFigures.of(p, 60, Math.round(a.scale()), 10);
            Vec3 at = MimicThread.at(line, k);
            if (cast != null && t < 15) MimicFigures.draw(c, cast, at.subtract(0, .2, 0), t * 30, .4 / Math.max(.5, cast.top), new Line(col, f).fill(.35).wide(.8));
        }
        if (t > 12 && to instanceof LivingEntity l) MimicFigures.round(c, l, new Line(col, fade(t - 12, 22, 2, 14)).out(.04 + .2 * (1 - smooth(12, 18, t))).fill(.14));
    }
    /** They've already moved. You haven't thrown it yet. */
    private static void knows(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null || MimicFigures.own(on)) return;
        float life = a.scale() * 20, f = smooth(0, 4, t) * (1 - smooth(life - 8, life, t));
        if (f <= 0) return;
        Cast cast = MimicFigures.live(on);
        Vec3 going = on.getPosition(1).subtract(on.getPosition(0)).multiply(1, 0, 1), side = ahead(c, on).cross(UP);
        Vec3 off = going.scale(5).add(side.scale(.26 * sin((float) (c.now() % 24000) * .16F)));
        MimicFigures.draw(c, cast, on.getPosition(c.partial).add(off), 0, 1, new Line(GOLD, .75F * f).fill(.05));
    }
    /** What they're just about to do, and who to. */
    private static void about(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        float f = fade(t, a.piece().ticks, 2, 3);
        MimicFigures.round(c, on, new Line(GOLD, f).out(.05).fill(.1).wide(1.2));
        Vec3 from = chest(c, on), to = a.target(), d = to.subtract(from);
        double len = d.length();
        if (len < .8) return;
        Vec3 dir = d.normalize();
        // Arrow after arrow, on the way there.
        for (int i = 0; i < 7; i++) {
            double at = (i + beat(c, 8)) / 7;
            Vec3 tip = from.add(d.scale(at)), over = dir.cross(tip.subtract(c.camera()));
            if (over.lengthSqr() < 1e-6) continue;
            over = over.normalize().scale(.12);
            float mine = f * (float) Math.sin(Math.PI * at) * near(c, tip);
            Vec3 back = tip.subtract(dir.scale(.2));
            if (c.soft()) { c.ribbon(new Vec3[]{back.add(over), tip, back.subtract(over)}, .06F, HALO, mine * .4F, mine * .4F); c.ribbon(new Vec3[]{back.add(over), tip, back.subtract(over)}, .036F, GOLD, mine, mine); }
            else c.ribbon(new Vec3[]{back.add(over), tip, back.subtract(over)}, .05F, GOLD, mine * .35F, mine * .35F);
        }
    }

    // ---- Likewise

    /**
     * Whoever's it was, it's thread now: gold, and theirs, woven. In front (0), underfoot (1), further out in front (2) or all the way round (3). GUARDED
     * is it taking something; GUARD_OVER is it coming to bits.
     */
    private static void guard(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        boolean over = a.piece() == Piece.MIMIC_GUARD_OVER, hit = a.piece() == Piece.MIMIC_GUARDED;
        if (a.piece() == Piece.MIMIC_GUARD && (SetPieceClient.superseded(a, Piece.MIMIC_GUARD, c.level.getGameTime()) || SetPieceClient.superseded(a, Piece.MIMIC_GUARD_OVER, c.level.getGameTime()))) return;
        Active was = over || hit ? SetPieceClient.boundTo(Piece.MIMIC_GUARD, a.entity()) : a;
        float scale = was == null ? 1 : was.scale();
        boolean arms = scale < .5F;
        int where = a.seed() & 15;
        GuardGeometry.Kind kind = GuardGeometry.Kind.values()[Math.clamp((was == null ? 0 : was.seed()) >> 4, 0, GuardGeometry.Kind.values().length - 1)];
        float[] col = arms ? IVORY : tint(Math.max(0, Math.round(scale) - 1));
        if (over && a.scale() > .5F) { broken(c, a, t, on, where, col); return; }
        float made = over ? 1 : hit ? 1 : SetPieceClient.goesOn(a) ? 1 : smooth(0, 4, t);
        float f = over ? 1 - smooth(2, 13, t) : hit ? 1 - smooth(2, 12, t) : 1 - smooth(a.piece().ticks - 3, a.piece().ticks, t);
        double give = hit ? .22 * Math.sin(Math.min(1, t / 8) * Math.PI) : over ? -.02 * t : 0;
        Cloth cloth = cloth(c, on, where, arms, kind, give);
        double w = arms ? .017 : .024;
        int across = arms ? 6 : where == 3 ? 24 : 12, high = arms ? 6 : where == 1 ? 12 : 11;
        if (hit) weave(c, cloth, across, high, w * 1.4, IVORY, f * .8F, 1);
        else weave(c, cloth, across, high, w, col, f, over ? 1 - smooth(0, 14, t) : made);
    }
    private static Cloth cloth(Canvas c, LivingEntity on, int where, boolean arms, GuardGeometry.Kind kind, double give) {
        Vec3 feet = on.getPosition(c.partial), f = where == 2 || where == 0 ? on.getViewVector(c.partial).multiply(1, 0, 1).normalize() : ahead(c, on), s = f.cross(UP);
        double high = on.getBbHeight(), wide = on.getBbWidth();
        if (arms) return (u, v) -> { double b = (u - .5) * 1.5; return feet.add(f.scale(Math.cos(b) * (.62 - give))).add(s.scale(Math.sin(b) * .62)).add(0, high * (.5 + .42 * v), 0); };
        return switch (where) {
            case 1 -> (u, v) -> { double x = (u - .5) * 2, z = (v - .5) * 2, r = Math.max(Math.abs(x), Math.abs(z)), l = Math.hypot(x, z), k = l < 1e-6 ? 0 : r / l * 1.25; return feet.add(x * k, -.08 - give - .2 * (1 - r * r), z * k); };
            case 2 -> (u, v) -> { double b = (u - .5) * 1.7, r = 1.85 - give - .35 * Math.abs(b); return feet.add(f.scale(Math.cos(b) * r)).add(s.scale(Math.sin(b) * r)).add(0, .1 + high * .98 * v, 0); };
            case 3 -> (u, v) -> { double b = u * Math.PI * 2, up = (v - .08) * Math.PI * .98, r = (wide * .5 + .72 - give) * Math.sin(Math.clamp(up, .04, Math.PI)); return feet.add(f.scale(Math.cos(b) * r)).add(s.scale(Math.sin(b) * r)).add(0, high * .52 - Math.cos(up) * (high * .5 + .35), 0); };
            // Woven on a frame that leans back a little, for something thrown at your head.
            default -> (u, v) -> { double b = (u - .5) * (kind == GuardGeometry.Kind.WALL ? 1.5 : 1.8), r = 1.3 - give + .12 * v; return feet.add(f.scale(Math.cos(b) * r)).add(s.scale(Math.sin(b) * r)).add(0, .06 + high * 1.08 * v, 0); };
        };
    }
    /** All its ends at once. */
    private static void broken(Canvas c, Active a, float t, LivingEntity on, int where, float[] col) {
        Cloth cloth = cloth(c, on, where, false, GuardGeometry.Kind.WALL, 0);
        Vec3 middle = chest(c, on);
        float f = 1 - smooth(5, 16, t);
        for (int i = 0; i < 16; i++) {
            Vec3 at = cloth.at(hash(i, 1), hash(i, 2)), out = at.subtract(middle).normalize(), over = turn(out, hash(i, 3) * 6);
            double go = 1 - Math.exp(-t * .28);
            Vec3 now = at.add(out.scale(go * (.6 + hash(i, 4)))).subtract(0, .012 * t * t, 0), way = over.add(out.scale(.4)).normalize().scale(.3 + .25 * hash(i, 5));
            cord(c, hang(now.subtract(way), now.add(way), .1 + .02 * t, .1, t * .4 + i), .026, i % 2 == 0 ? GOLD : col, f);
        }
    }

    // ---- What they do to others

    /** Whoever has to copy them is wearing them. */
    private static void simon(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null || !(other(c, a.seed()) instanceof LivingEntity says)) return;
        float life = Math.min(a.piece().ticks, a.scale() * 20), f = smooth(0, 5, t) * (1 - smooth(life - 6, life, t));
        Cast cast = MimicFigures.live(says);
        if (cast == null || f <= 0) return;
        double size = Math.max(.6, on.getBbHeight() / cast.top), k = smooth(0, 6, t);
        Vec3 feet = on.getPosition(c.partial);
        double turn = rotLerp(c.partial, on.yBodyRotO, on.yBodyRot) - rotLerp(c.partial, says.yBodyRotO, says.yBodyRot);
        MimicFigures.draw(c, cast, says.getPosition(c.partial).lerp(feet, k), turn * k, 1 + (size - 1) * k, new Line(GOLD, f).fill(.14).wide(1.2));
        // By the wrists.
        for (int i = 0; i < 2; i++) {
            Vec3 from = hand(c, says, i == 0), to = feet.add(ahead(c, on).cross(UP).scale((i == 0 ? 1 : -1) * on.getBbWidth() * .7)).add(0, on.getBbHeight() * .72, 0);
            cord(c, hang(from, from.lerp(to, k), .18, .1 * Math.exp(-t * .15), t), .026, GOLD, .7F * f);
        }
    }
    /** Whatever it's got for feet, going from it to them. */
    private static void feet(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin()).multiply(1, 0, 1);
        double len = Math.max(1.4, d.length());
        Vec3 dir = d.lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : d.normalize(), side = dir.cross(UP);
        int way = Math.round(a.scale()), many = Math.clamp((int) (len / .55), 4, 14);
        for (int i = 0; i < many; i++) {
            double u = (i + .5) / many;
            float f = fade(t - (float) u * 12, 16, 1, 10);
            if (f > 0) paw(c, a.origin().add(dir.scale(u * len)).add(side.scale(i % 2 == 0 ? .17 : -.17)).add(0, .06, 0), dir, side, way, f);
        }
        if (t > 11 && a.bound(c) instanceof LivingEntity on) MimicFigures.round(c, on, new Line(GOLD, fade(t - 11, 18, 2, 12)).out(.03 + .2 * (1 - smooth(11, 16, t))));
    }
    /** A hoof, a flipper, a claw or a pad: on the ground, and gold. */
    private static void paw(Canvas c, Vec3 at, Vec3 dir, Vec3 side, int way, float f) {
        int toes = switch (way) { case 0 -> 2; case 1 -> 5; case 2 -> 4; case 3 -> 3; case 6 -> 0; default -> 4; };
        double pad = way == 6 ? .2 : way == 3 ? .035 : way == 0 ? .05 : .09, reach = way == 3 ? .17 : way == 1 ? .19 : .14;
        blot(c, at, dir, side, pad * 1.15, pad, f);
        for (int i = 0; i < toes; i++) {
            double ang = toes == 1 ? 0 : (i / (toes - 1.0) - .5) * (way == 0 ? .8 : way == 1 ? 1.5 : 1.9);
            Vec3 out = dir.scale(Math.cos(ang)).add(side.scale(Math.sin(ang)));
            blot(c, at.add(out.scale(reach)), out, out.cross(UP), way == 0 ? .12 : way == 3 ? .1 : way == 1 ? .1 : .05, way == 3 ? .018 : way == 0 ? .055 : .036, f);
        }
    }
    private static void footprint(Canvas c, Vec3 at, Vec3 dir, double size, boolean left, float[] col, float f) {
        Vec3 side = dir.cross(UP);
        blot(c, at.add(dir.scale(size * .28)), dir, side, size * .38, size * .22, f, col); blot(c, at.subtract(dir.scale(size * .38)), dir, side, size * .22, size * .17, f, col);
    }
    private static void blot(Canvas c, Vec3 at, Vec3 dir, Vec3 side, double long_, double wide, float f) { blot(c, at, dir, side, long_, wide, f, GOLD); }
    private static void blot(Canvas c, Vec3 at, Vec3 dir, Vec3 side, double long_, double wide, float f, float[] col) {
        if (f < .012F) return;
        f *= near(c, at);
        for (int layer = c.soft() ? 0 : 1; layer < 2; layer++) {
            double grow = layer == 0 ? .02 : 0;
            Vec3 was = null, mid = at.add(0, layer * .004, 0);
            for (int i = 0; i <= 10; i++) {
                double ang = Math.PI * 2 * i / 10;
                Vec3 p = mid.add(dir.scale(Math.cos(ang) * (long_ + grow))).add(side.scale(Math.sin(ang) * (wide + grow)));
                float a = c.soft() ? layer == 0 ? f * .32F : f * .9F : f * .25F;
                if (was != null) c.tri(mid, was, p, layer == 0 ? HALO : col, a, a, a);
                was = p;
            }
        }
    }
    /** Two hands, hard. */
    private static void slap(Canvas c, Active a, float t) {
        Vec3 d = a.target().subtract(a.origin()).multiply(1, 0, 1), way = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
        float f = fade(t, a.piece().ticks, .3F, 9);
        double apart = .03 + .35 * smooth(2, 12, t), big = .3 + .05 * Math.min(4, a.scale());
        print(c, a.origin().add(way.scale(apart)), way, UP, big, false, GOLD, f); print(c, a.origin().subtract(way.scale(apart)), way.scale(-1), UP, big, false, IVORY, f);
        struck(c, a.origin(), way, .7 + .22 * a.scale(), GOLD, IVORY, t / 11, 10 + 2 * Math.round(a.scale()), a.seed());
    }
    /** They're the bell. It goes out a long way. */
    private static void rings(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 feet = on.getPosition(c.partial), top = feet.add(0, on.getBbHeight() + .55, 0), side = ahead(c, on).cross(UP);
        double lean = MimicMotion.tolls(t) * .45;
        Vec3 down = side.scale(Math.sin(lean)).subtract(0, Math.cos(lean), 0), one = side.subtract(down.scale(side.dot(down))).normalize(), two = one.cross(down);
        float f = fade(t, 26, 2, 10);
        // A bell's side: narrow at the crown, straight, and out at the lip.
        double[][] shape = {{0, .06}, {.1, .34}, {.3, .5}, {.62, .58}, {.86, .74}, {1, .98}};
        double tall = on.getBbHeight() + .3;
        for (int r = 0; r < 10; r++) {
            Vec3[] p = new Vec3[shape.length];
            double ang = Math.PI * 2 * r / 10;
            for (int i = 0; i < p.length; i++) p[i] = top.add(down.scale(shape[i][0] * tall)).add(one.scale(Math.cos(ang) * shape[i][1])).add(two.scale(Math.sin(ang) * shape[i][1]));
            cord(c, p, .026, GOLD, f);
        }
        for (int i : new int[]{2, 4, 5}) cord(c, hoop(top.add(down.scale(shape[i][0] * tall)), one, two, shape[i][1], 32), i == 5 ? .05 : .026, i == 5 ? IVORY : GOLD, f);
        for (int i = 0; i < 3; i++) {
            float age = t - 3 - i * 5.5F;
            if (age > 0 && age < 18) cord(c, hoop(feet.add(0, .2 + .5 * i, 0), one, new Vec3(-one.z, 0, one.x), 1 + (a.scale() - 1) * smooth(0, 18, age), 64), .06, GOLD, .8F * (1 - age / 18));
        }
    }
    private static Vec3[] hoop(Vec3 at, Vec3 one, Vec3 two, double r, int n) {
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { double ang = Math.PI * 2 * i / n; p[i] = at.add(one.scale(Math.cos(ang) * r)).add(two.scale(Math.sin(ang) * r)); }
        return p;
    }

    // ---- Learning somebody, and being them

    /** Near enough for long enough: thread by thread, it's coming over. The scale is their power, and how far it's got. */
    private static void attune(Canvas c, Active a, float t, LivingEntity on) {
        int power = floor(a.scale());
        float done = a.scale() - power, f = fade(t, a.piece().ticks, 2, 2);
        float[] col = tint(power);
        Vec3 to = on == null ? a.target() : heart(c, on), from = a.origin();
        for (int i = 0; i < 3; i++) {
            float mine = clamp(done * 3 - i, 0, 1);
            if (mine <= 0) continue;
            Vec3 off = new Vec3(0, (i - 1) * .16, 0);
            Vec3[] line = hang(from.add(off), from.add(off).lerp(to, mine), .5 - .42 * done, .04, c.now() % 24000 * .2 + i * 2);
            cord(c, line, .028, mix(GOLD, col, .35F * i), f);
            knot(c, line, beat(c, 18), .05, col, f);
        }
    }
    /** Theirs as well, now. It comes down the thread with their colour on, and it's in. (Half a power more in the scale is the quiet way; 32 is a touch.) */
    private static void imprint(Canvas c, Active a, float t, LivingEntity on) {
        boolean touched = a.scale() >= 32;
        float scale = touched ? a.scale() - 32 : a.scale(), half = scale - floor(scale);
        boolean soft = half > .4F && half < .6F;
        float[] col = tint(floor(scale));
        Vec3 from = a.origin(), to = on == null ? a.target() : heart(c, on), way = to.subtract(from), out = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize();
        float k = smooth(0, 7, t), f = soft ? .6F : 1;
        Vec3[] line = hang(from, to, .08, .14 * Math.exp(-t * .2), t);
        cord(c, line, .034, mix(GOLD, col, k), f * (1 - smooth(9, 18, t)));
        Cast cast = on == null ? null : MimicFigures.of(on, 61, floor(scale), 10);
        if (cast != null && t < 10) {
            double size = 1 + (.26 / cast.top - 1) * k;
            MimicFigures.draw(c, cast, MimicThread.at(line, k).subtract(0, cast.top * size * (.62 - .12 * k), 0), MimicFigures.facing(on, c.partial, way) + 180 * k, size, new Line(col, f * (1 - smooth(8, 10, t))).fill(.2));
        }
        if (on != null) MimicFigures.round(c, on, new Line(col, f * fade(t - 7, 21, 2, 14)).out(.03 + .3 * smooth(7, 24, t)).fill(.16 * (1 - smooth(7, 16, t))));
        if (t > 7 && !soft) struck(c, to, out.scale(-1), .7, col, GOLD, (t - 7) / 12, 9, a.entity());
        if (touched) print(c, from.add(out.scale(.3)), out, UP, .3, false, GOLD, f * fade(t, 20, 1, 12));
    }
    /** One comes off them, and another goes on. */
    private static void shift(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        float[] col = tint(floor(a.scale()));
        MimicFigures.round(c, on, new Line(GOLD, 1 - smooth(3, 8, t)).out(.03 + .6 * smooth(1, 8, t)).fill(0));
        MimicFigures.round(c, on, new Line(col, smooth(2, 6, t) * (1 - smooth(11, 18, t))).out(.03 + .5 * (1 - smooth(2, MimicMotion.OTHER + 1, t))).fill(.2 * smooth(5, 8, t)).wide(1.2));
        if (t > 5) struck(c, heart(c, on), ahead(c, on), .6, col, GOLD, (t - 5) / 10, 8, a.entity());
    }

    // ---- The tree's

    /** From over the heart, out, and it cracks. */
    private static void lash(Canvas c, Active a, float t, LivingEntity on) {
        float[] col = tint(floor(a.scale()));
        Entity foe = other(c, a.seed());
        Vec3 from = on == null ? a.origin() : MimicFigures.own(on) ? a.origin() : hand(c, on, true), to = foe != null ? foe.getPosition(c.partial).add(0, foe.getBbHeight() * .55, 0) : a.target(), d = to.subtract(from), dir = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
        double go = smooth(-.5F, MimicGeometry.LASH_HIT, t), back = smooth(MimicGeometry.LASH_HIT + 2, 15, t);
        Vec3 side = turn(dir, 0), up = side.cross(dir);
        int n = 34;
        Vec3[] p = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, along = u * go, roll = along * Math.PI * 3.2 - t * 1.7, big = .5 * (1 - go * .75) * Math.sin(Math.PI * u) + back * .35 * u;
            p[i] = from.add(d.scale(along * (1 - .25 * back * u))).add(side.scale(Math.sin(roll) * big)).add(up.scale(Math.cos(roll) * big * .6)).subtract(0, back * 1.1 * u * u, 0);
        }
        cord(c, p, .045, mix(GOLD, col, .5F), 1 - smooth(7, 16, t));
        if (t > MimicGeometry.LASH_HIT - .5) struck(c, to.subtract(dir.scale(foe == null ? .2 : foe.getBbWidth() * .5)), dir.scale(-1), 1.05, col, IVORY, (t - MimicGeometry.LASH_HIT + .5) / 11, 12, a.seed());
    }
    /** Twice, and everybody near them feels it. */
    private static void surge(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        if (link(a)) {
            Vec3[] line = hang(a.origin(), heart(c, on), .12, .16 * Math.exp(-t * .12), t);
            float f = fade(t, a.piece().ticks, 2, 12);
            cord(c, line, .032, GOLD, f);
            for (float beat : new float[]{MimicMotion.BEAT_ONE, MimicMotion.BEAT_TWO}) knot(c, line, (t - beat) / 6, .06, IVORY, f);
            MimicFigures.round(c, on, new Line(GOLD, f * Math.min(1, MimicMotion.heartbeat(t - 5) + .35F)).out(.03 + .1 * MimicMotion.heartbeat(t - 5)));
            return;
        }
        for (float beat : new float[]{MimicMotion.BEAT_ONE, MimicMotion.BEAT_TWO}) {
            float age = t - beat;
            if (age < 0 || age > 15) continue;
            for (int i = 0; i < 2; i++) MimicFigures.round(c, on, new Line(i == 0 ? GOLD : IVORY, 1 - smooth(4, 15, age)).out(.04 + (1.1 - i * .3) * smooth(0, 13, age)).fill(0).wide(1.3 - i * .4));
            cord(c, hoop(on.getPosition(c.partial).add(0, .06, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), .5 + (a.scale() - .5) * smooth(0, 15, age), 64), .06, GOLD, .75F * (1 - age / 15));
        }
    }
    /** Whatever was on them comes undone, a thread at a time, and it's quiet all round. */
    private static void calm(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        if (link(a)) {
            float[] col = rgb(a.seed() & 0xFFFFFF);
            Vec3 to = heart(c, on);
            for (int i = 0; i < 2; i++) {
                float age = t - i * 3, f = fade(age, 22, 2, 8);
                if (f <= 0) continue;
                Vec3[] line = wound(a.origin().add(0, -.3 + .5 * i, 0), to, .42 * (1 - smooth(2, 20, age)), .03, 2.2, i * 3 + age * .12, 1 - .7 * smooth(6, 22, age));
                cord(c, line, .034, mix(col, GOLD, smooth(4, 18, age)), f);
            }
            return;
        }
        float f = fade(t, a.piece().ticks, 4, 14), k = smooth(0, 20, t);
        Vec3 feet = on.getPosition(c.partial);
        for (int i = 0; i < 3; i++) cord(c, hoop(feet.add(0, .06 + (1.25 - i * .3) * (1 - k), 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), .6 + (a.scale() - .6) * k * (1 - i * .27), 56), .045, i == 1 ? IVORY : GOLD, .7F * f * (1 - i * .2F));
        MimicFigures.round(c, on, new Line(GOLD, .6F * f).out(.05).fill(.06));
    }
    /** Out of them, and into this one: whatever it was, by the yard. */
    private static void absorb(Canvas c, Active a, float t, LivingEntity on) {
        Vec3 to = on == null ? a.target() : t < MimicMotion.HOLDING ? hand(c, on, true) : heart(c, on), from = a.origin();
        float[] col = a.seed() < 0 ? GOLD : rgb(a.seed() & 0xFFFFFF);
        float which = a.scale() - 1; double go = smooth(0, MimicMotion.REACHED, t), gone = smooth(MimicMotion.HOLDING + which, MimicMotion.PULLED + 7 + which, t);
        float f = 1 - smooth(22, 30, t);
        for (int i = 0; i < 2; i++) {
            Vec3[] line = wound(to, to.lerp(from, go), .05, .3, 1.8, which * 1.6 + i * Math.PI - t * .3, 1 - gone);
            cord(c, line, .04, i == 0 ? col : mix(col, HALO, .3F), f);
        }
        if (on != null && gone > .4) MimicFigures.round(c, on, new Line(col, f * (float) (gone - .4)).out(.04).fill(.12));
    }
    /** It goes out over the ground. Whoever's got something in them lights up when it gets to them. */
    private static void sense(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        float life = a.piece().ticks;
        if (!link(a)) {
            Vec3 feet = on.getPosition(c.partial);
            for (int i = 0; i < 2; i++) {
                float age = t - 2 - i * 5;
                if (age > 0 && age < 24) cord(c, hoop(feet.add(0, .08, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), .5 + a.scale() * smooth(0, 24, age), 72), .07, i == 0 ? GOLD : IVORY, .8F * (1 - age / 24));
            }
            return;
        }
        float[] col = tint(a.seed() & 0xFFFF);
        float reached = (float) Math.min(20, 2 + 24 * Math.sqrt(on.distanceToSqr(a.origin())) / MimicSkills.LINK), f = fade(t - reached, life - reached, 2, 12);
        if (f <= 0) return;
        MimicFigures.round(c, on, new Line(col, f).out(.05).fill(.16).wide(1.4));
        // And a thread straight up off them, for when there's a hill in the way.
        Vec3 top = on.getPosition(c.partial).add(0, on.getBbHeight() + .1, 0);
        cord(c, hang(top, top.add(0, 4 * smooth(reached, reached + 8, t), 0), 0, .06, t), .04, col, f, 0);
    }
    private static boolean link(Active a) { return a.seed() >= 0 && (a.seed() & MimicSkills.LINK) != 0; }
    /** Wound on, both arms, elbow to wrist, and pulled tight. */
    private static void overcharge(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null || MimicFigures.own(on)) return;
        float[] col = tint(floor(a.scale()));
        double much = smooth(0, 9, t);
        float f = 1 - smooth(13, 20, t);
        for (int i = 0; i < 2; i++) {
            BodyTrace.Limbs l = BodyTrace.of(on);
            Vec3[] arm = l == null ? BodyMotion.arm(on, c.partial, i == 0) : new Vec3[]{l.shoulder[i], l.hand[i]};
            for (int s = 0; s < 2; s++) cord(c, wound(arm[0].lerp(arm[1], .15), arm[1], .2 - .05 * smooth(8, 11, t), .17 - .05 * smooth(8, 11, t), 4.5, s * Math.PI + t * .1, much), .03, s == 0 ? col : GOLD, f);
            if (t > 9) struck(c, arm[1], arm[1].subtract(arm[0]), .45, col, IVORY, (t - 9) / 9, 7, i);
        }
        if (t > 9) MimicFigures.round(c, on, new Line(col, .8F * fade(t - 9, 11, 1, 8)).out(.03 + .2 * smooth(9, 18, t)));
    }

    // ---- The Supers

    /** Half of it, back. */
    private static void voice(Canvas c, Active a, float t) {
        float[] col = tint(floor(a.scale()));
        Vec3 d = a.target().subtract(a.origin()), dir = d.lengthSqr() < 1e-4 ? UP : d.normalize();
        double k = smooth(-1, 3, t);
        cord(c, wound(a.origin(), a.origin().add(d.scale(k)), .04, .16, 1.5, t, 1), .04, col, 1 - smooth(5, 12, t));
        if (t > 2) struck(c, a.target(), dir.scale(-1), .8, col, GOLD, (t - 2) / 9, 9, a.seed());
    }
    /**
     * Everything at Once: whoever they remember, one after another, out of them and at it, and none of them leaves; then all of their threads in one
     * hand, laid into one rope, and put through it.
     */
    private static void everything(Canvas c, Active a, float t, LivingEntity on) {
        if (UltArt.cut(c, a) || on == null) return;
        Entity foe = UltArt.foe(c, a);
        Active v = SetPieceClient.boundTo(Piece.MIMIC_ULT_VOICES, a.entity());
        int[] who = v == null ? carried(on) : unpack(v.seed());
        if (who.length == 0) who = new int[]{MimicColors.index("empathic_mimicry")};
        float high = Math.max(.8F, a.scale());
        Vec3 base = foe != null ? foe.getPosition(c.partial) : a.target(), target = base.add(0, high * .55, 0), feet = on.getPosition(c.partial), heart = heart(c, on);
        int first = EverythingAtOnce.FIRST, every = EverythingAtOnce.EVERY, braid = EverythingAtOnce.BRAID, lance = EverythingAtOnce.LANCE;
        // It's held where it is.
        float held = UltArt.window(t, 0, lance + 2, 4, 2);
        for (int i = 0; i < 3; i++) cord(c, wound(base.add(0, high * (.2 + .25 * i), 0), base.add(0, high * (.34 + .25 * i), 0), .5, .5, 1.6, i * 2 + t * .02, smooth(i * 2, 6 + i * 2, t)), .04, GOLD, held);
        Vec3 out = feet.subtract(base).multiply(1, 0, 1);
        out = out.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : out.normalize();
        for (int i = 0; i < who.length; i++) {
            float age = t - (first + i * every) + MimicGeometry.ALL_GETS_THERE;
            if (age < 0) continue;
            double turn = (i - (who.length - 1) / 2.0) * 1.05 + .5;
            Vec3 stands = base.add(out.yRot((float) turn).scale(1.7 + high * .2));
            Vec3 way = base.subtract(stands);
            float gone = 1 - smooth(lance + 1, lance + 9, t);
            Cast cast = MimicFigures.of(on, 70 + i, who[i], 5 + age);
            double k = 1 - Math.pow(1 - Math.clamp(age / MimicGeometry.ALL_GETS_THERE, 0, 1), 1.8);
            Vec3 at = feet.lerp(stands, k).add(0, .0, 0);
            float[] col = tint(who[i]);
            if (cast != null) {
                MimicFigures.draw(c, cast, at, MimicFigures.facing(on, c.partial, way), 1, new Line(col, gone).fill(.24).wide(1.2));
                if (age < 6) for (int g = 1; g < 4; g++) MimicFigures.draw(c, cast, feet.lerp(stands, Math.max(0, k - g * .15)), MimicFigures.facing(on, c.partial, way), 1, new Line(col, .3F / g).fill(0));
            }
            struck(c, target.subtract(way.normalize().scale(foe == null ? .3 : foe.getBbWidth() * .5)), way.scale(-1), .9 + high * .2, col, IVORY, (age - MimicGeometry.ALL_GETS_THERE) / 11, 11, i * 17);
            // Theirs to the empath: slack until it's called in.
            float tight = smooth(braid, braid + 5, t);
            if (t < lance) cord(c, hang(heart, at.add(0, 1.15, 0), .55 * (1 - tight), .1 * tight, t), .036, col, gone);
        }
        // All of it, over one shoulder, and laid together.
        if (t > braid && t < lance + 16) {
            Vec3 fist = hand(c, on, true), dir = target.subtract(fist).normalize();
            boolean thrown = t >= lance;
            double go = thrown ? smooth(lance - .5F, lance + 2.5F, t) : 0, make = smooth(braid, lance - 2, t);
            Vec3 tail = thrown ? fist : fist.subtract(dir.scale(1.4 * make)).add(0, -.5 * make, 0), head = thrown ? fist.lerp(target.add(dir.scale(3.4)), go) : fist.add(dir.scale(.3));
            float f = 1 - smooth(lance + 6, lance + 16, t);
            for (int i = 0; i < who.length + 1; i++) {
                float[] col = i == who.length ? IVORY : tint(who[i]);
                cord(c, wound(tail, head, .26 - .15 * make, thrown ? .05 : .16, thrown ? 6 : 2.4, i * Math.PI * 2 / (who.length + 1) + t * .5, 1), .06, col, f);
            }
        }
        if (t >= lance + 1) {
            float age = t - lance - 1;
            Vec3 back = heart.subtract(target).normalize();
            for (int i = 0; i < who.length; i++) struck(c, target, back, 1.5 + .6 * i, tint(who[i]), i % 2 == 0 ? GOLD : IVORY, (age - i * .8F) / 16, 14, i * 7);
        }
    }
    /** Somebody they remember goes to a friend, and gets in. */
    private static void gift(Canvas c, Active a, float t, LivingEntity friend) {
        if (friend == null || !(other(c, a.seed()) instanceof LivingEntity from)) return;
        int power = floor(a.scale());
        float[] col = tint(power);
        double k = smooth(0, 10, t);
        Vec3 start = from.getPosition(c.partial), end = friend.getPosition(c.partial), at = start.lerp(end, k);
        Cast cast = MimicFigures.of(from, 80 + power, power, 10);
        if (cast != null && t < 12) MimicFigures.draw(c, cast, at, MimicFigures.facing(from, c.partial, end.subtract(start)), 1, new Line(col, 1 - smooth(9, 12, t)).fill(.24));
        cord(c, hang(heart(c, from), at.add(0, 1.15, 0), .25, .05, t), .034, col, fade(t, 30, 1, 14));
        MimicFigures.round(c, friend, new Line(col, fade(t - 9, 30, 2, 18)).out(.04 + .2 * (1 - smooth(9, 14, t))).fill(.18 * (1 - smooth(14, 30, t))));
    }

    // ---- The first time

    /** When each of whoever's passing gets in: on the beats the body takes them up ({@link MimicMotion}). */
    private static final float[] PASS = {7, 15, 23, 31};
    /** Whoever's near, one after another, and they can't stop it; then everybody; then it all goes back out. */
    private static void wake(Canvas c, Active a, float t, LivingEntity on) {
        if (on == null) return;
        Vec3 feet = on.getPosition(c.partial), ahead = ahead(c, on), side = ahead.cross(UP);
        List<LivingEntity> near = c.level.getEntitiesOfClass(LivingEntity.class, on.getBoundingBox().inflate(14), e -> e != on && e.isAlive() && e.getBbHeight() < 3.2);
        float whole = MimicMotion.AWAKENED + MimicMotion.LATE;
        for (int i = 0; i < 9; i++) {
            float in = i < PASS.length ? PASS[i] : 34 + (i - PASS.length) * 2.6F, late = t - in + 7;
            if (late < 0 || late > 12) continue;
            LivingEntity from = near.isEmpty() ? null : near.get(i % near.size());
            double ang = i * 2.15 + .7, k = smooth(1, 7, late);
            Vec3 start = from != null ? from.getPosition(c.partial) : feet.add(ahead.scale(Math.cos(ang) * 4.2)).add(side.scale(Math.sin(ang) * 4.2));
            Cast cast = from != null ? MimicFigures.live(from) : MimicFigures.of(on, 90 + i, (i * 5 + 1) % 28, 10);
            float f = smooth(0, 3, late) * (1 - smooth(7, 10, late));
            MimicFigures.draw(c, cast, start.lerp(feet, k * k), from != null ? 0 : MimicFigures.facing(on, c.partial, feet.subtract(start)), 1, new Line(i % 3 == 1 ? IVORY : GOLD, f).fill(.14));
            // And it's them.
            MimicFigures.round(c, on, new Line(GOLD, fade(late - 7, 5, .5F, 4)).out(.03 + .12 * smooth(7, 12, late)));
        }
        if (t > 30 && t < whole) for (int i = 0; i < 3; i++) MimicFigures.round(c, on, new Line(i == 1 ? IVORY : GOLD, smooth(30, whole, t) * .8F).out(.04 + i * .07 + .05 * sin(t * (1.1F + i * .3F))).fill(0));
        if (t < whole) return;
        float age = t - whole;
        for (int i = 0; i < 10; i++) {
            double ang = Math.PI * 2 * i / 10 + .2, far = .3 + 7 * (1 - Math.exp(-age * .13));
            Vec3 way = ahead.scale(Math.cos(ang)).add(side.scale(Math.sin(ang)));
            Cast cast = MimicFigures.of(on, 100 + i, (i * 3 + 1) % 28, 10);
            float f = 1 - smooth(8, 24, age);
            MimicFigures.draw(c, cast, feet.add(way.scale(far)), MimicFigures.facing(on, c.partial, way), 1, new Line(tint((i * 3 + 1) % 28), f).fill(.12));
            cord(c, hang(heart(c, on), feet.add(way.scale(far)).add(0, 1.1, 0), .3, .1 * Math.exp(-age * .1), t), .03, GOLD, f);
        }
        struck(c, chest(c, on), ahead, 1.8, GOLD, IVORY, age / 14, 16, 3);
        // One of them stays: it's hanging there, over the heart. That's the first.
    }
}
