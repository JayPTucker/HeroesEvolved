package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.Key;
import com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.Pose;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combo.Comet;
import com.jayptucker.heroesevolved.telekinesis.KineticGeometry;
import com.jayptucker.heroesevolved.telekinesis.KineticUltimates.Cradle;
import com.jayptucker.heroesevolved.telekinesis.KineticUltimates.StopEverything;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.FarHandShape.track;
import static com.jayptucker.heroesevolved.client.effects.setpiece.KineticArt.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.across;
import static com.jayptucker.heroesevolved.telekinesis.KineticUltimates.WreckingHand.*;
import static net.minecraft.util.Mth.*;

/** Telekinesis's three Ultimates, and its half of Comet: the same two hands ({@link FarHandShape}), and very big. */
final class KineticUltArt {
    private KineticUltArt() {}

    /** A chunk of torn-up ground: a lit stone block, turning, with grass still on it. */
    private static void lump(Canvas c, Vec3 at, float size, float spin, float alpha, int seed) {
        if (alpha < .01F || !c.solid()) return;
        c.box(at, size * .55F, size * .42F, size * .5F, spin, spin * .7F + seed, seed * .3F, STONE, 1);
        c.box(at.add(0, size * .32, 0), size * .5F, size * .12F, size * .45F, spin, spin * .7F + seed, seed * .3F, mix(STONE, DUST, .5F), 1);
    }

    /**
     * Wrecking Hand ({@code KineticUltimates.WreckingHand}): one of them's got the foe, and the other tears up the ground, six pieces of it (a dent and
     * grit where each came from). The first swings them into four of those. Then the other scoops the lot in round them, both of them shut on it like
     * somebody making a snowball, and it goes into the ground.
     */
    static void wreck(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity foe = UltArt.foe(c, a);
        Vec3 base = a.target(), dir = flat(base.subtract(a.origin())), side = across(dir);
        float h = Math.max(.8F, a.scale()), clock = clock(c);
        int seed = a.seed() * 3 + 1;
        Vec3 feet = foe != null ? foe.getPosition(c.partial) : base.add(0, HEIGHT, 0), mid = feet.add(0, h * .5, 0), hold = base.add(0, HEIGHT, 0);
        float w = foe != null ? foe.getBbWidth() : .6F, size = Math.max(1.5F, KineticGeometry.handScale(w, h) * 1.15F), here = UltArt.window(t, 0, LANDED + 6, 2, 5);
        // The one that's got them. It leans the way it's swinging, and it shakes them a bit while it's waiting.
        float swung = t < SWING || t >= SWING + SLAMS * EVERY ? 0 : sin((t - SWING) % EVERY / EVERY * PI) * (((int) (t - SWING) / EVERY) % 2 == 0 ? 1 : -1);
        if (t < CRUSH) {
            Vec3 shake = side.scale(t > GRIP + 6 && t < SWING ? .05 * sin(clock * 2.2F) : 0);
            FarHandShape.draw(c, FarHandShape.round(mid.add(shake), side, dir.add(UP.scale(.5 * swung)), w, h, .12 + .5 * smooth(1, GRIP, t)).size(size), 1, here, smooth(2, GRIP, t), 2);
        }
        // The other one: down to each place in the ring, hooks its fingers in, and up.
        if (t >= TEAR - 6 && t < SWING - 2) {
            float in = UltArt.window(t, TEAR - 6, SWING - 2, 4, 4), at = Mth.clamp((t - TEAR) / 2, 0, 5.99F), pull = frac(at);
            Vec3 there = ground(base, (int) at).lerp(ground(base, Math.min(5, (int) at + 1)), pull);
            FarHandShape.draw(c, new Pose(there.add(0, .9 + .9 * sin(pull * PI), 0), UP.reverse(), flat(there.subtract(base)).reverse().add(0, -.6, 0), .2F + .5F * sin(pull * PI), 1.7F), -1, in, .7F, 2);
        }
        float present = UltArt.window(t, TEAR, SPIKE + 1, 1, 1);
        for (int i = 0; i < 6; i++) {
            float out = TEAR + i * 2;
            if (t < out) continue;
            Vec3 from = ground(base, i);
            lump(c, from.lerp(chunk(base, i, t), smooth(out, out + 10, t)), 1.1F, clock * .05F + i, present, seed + i);
            if (t < out + 10) { dent(c, from.add(0, .05, 0), UP, 1.2F, smooth(out, out + 10, t), 1); grit(c, from.add(0, .1, 0), UP, 1.2F, t - out, 1, seed + i * 7); }
        }
        for (int n = 0; n < SLAMS; n++) {
            float hitAt = SWING + n * EVERY + 6, age = t - hitAt;
            if (age < -6 || age > 12) continue;
            Vec3 to = chunk(base, target(n), hitAt);
            if (age < 0) streaks(c, mid, to.subtract(mid), 2.4F, w + .5F, .9F, seed + n);
            else { dent(c, to, mid.subtract(to), 1.6F, smooth(0, 10, age), 1); grit(c, to, feet.subtract(to), 1.4F, age, 1, seed + n * 11); }
        }
        // Both of them, shut round the lot; then over the top of it, and down.
        if (t >= CRUSH - 6 && t < LANDED + 6) {
            float shut = smooth(CRUSH, CRUSH + 7, t), down = smooth(SPIKE - 3, SPIKE, t), gone = 1 - smooth(LANDED, LANDED + 6, t);
            Vec3 ball = t < CRUSH ? hold : mid;
            for (int s = t < CRUSH ? -1 : -1; s <= 1; s += 2) {
                if (s > 0 && t < CRUSH) continue;
                Vec3 out = side.scale(s), cupped = ball.add(out.scale(Mth.lerp(shut, 3.6, 1.25) + .05 * sin(clock * 2.4F) * shut));
                Pose cup = new Pose(cupped, out.reverse(), dir.scale(.4).add(UP), .15F + .4F * shut, 2.3F), over = new Pose(ball.add(out.scale(.7)).add(0, 1.6, 0), UP.reverse().subtract(out.scale(.25)), dir, .12F, 2.3F);
                FarHandShape.draw(c, track(t, new Key(0, 1, cup), new Key(SPIKE, 3, over)), s, here * smooth(CRUSH - 6, CRUSH - 1, t) * gone, .8F * shut * (1 - down), 2);
            }
        }
        if (t >= SPIKE && t < LANDED + 2) streaks(c, mid, UP.reverse(), 4, 1.4F, 1, seed);
        if (t < LANDED) return;
        float age = t - LANDED, f = fade(age, a.piece().ticks - LANDED, 0, 14);
        dent(c, base.add(0, .06, 0), UP, 6, smooth(0, 16, age), f);
        if (c.glow()) c.glow(base.add(0, .7, 0), 4 * (1 - smooth(0, 5, age)), CORE, .9F);
        for (int i = 0; i < 6; i++) {
            float ang = i * TWO_PI / 6 + hash(seed, i);
            Vec3 out = new Vec3(cos(ang), .7, sin(ang)), at = base.add(out.scale(age * .35)).add(0, -.02 * age * age + .5, 0);
            if (age < 16) lump(c, at, .5F, age * .3F + i, f, seed + 20 + i);
            grit(c, base.add(0, .3, 0), out, 2, age, f, seed + 30 + i);
        }
    }
    private static Vec3 ground(Vec3 base, int i) { return base.add(Math.cos(i * Math.PI / 3) * CHUNK_RADIUS, 0, Math.sin(i * Math.PI / 3) * CHUNK_RADIUS); }

    /** In and out of a second-long piece that's sent again every second, the last of them for good. */
    private static float again(Active a, float t, int last) {
        return Mth.clamp(t / 2 + (a.seed() > 0 ? .5F : 0), 0, 1) * (a.seed() >= last ? 1 - smooth(10, 22, t) : Mth.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
    }

    /**
     * Stop Everything, one second (re-sent each second; the second in the seed): a hand as tall as they are up on either side of them, palm out, and a
     * ring where shots stop.
     */
    static void stop(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a) || !(a.bound(c) instanceof Player p)) return;
        float f = again(a, t, StopEverything.TICKS / 20 - 1), clock = clock(c), grow = a.seed() == 0 ? smooth(0, 8, t) : 1;
        Vec3 look = KineticGeometry.ahead(p.getViewYRot(c.partial)), side = across(look), at = p.getPosition(c.partial);
        for (int s = -1; s <= 1; s += 2) {
            // Wide of the view, so they can still see what it is they've stopped.
            Vec3 out = look.scale(.55).add(side.scale(s)).normalize();
            FarHandShape.draw(c, new Pose(at.add(look.scale(1.5)).add(side.scale(s * 2.4)).add(0, 1.5 + .05 * sin(clock * .12F + s), 0), look.scale(1.3).add(out), UP.add(side.scale(s * .14)), .03F, 2 * grow), -s, f * .9F, 0, 2);
        }
        if (c.solid()) return;
        Vec3 mid = at.add(0, .1, 0);
        float r = a.scale() * grow;
        // Where it stops, there's a skin on the air, and hands on it, pushing.
        int all = Math.max(8, Math.round(r * 2.2F));
        for (int i = 0; i < all; i++) {
            float ang = i * TWO_PI / all + hash(all, i) * .3F, own = .5F + .5F * sin(clock * .09F + i * 2.4F);
            Vec3 out = new Vec3(cos(ang), 0, sin(ang));
            FarHandShape.print(c, mid.add(out.scale(r)).add(0, .55 + 1.25 * hash(all, i + 40), 0), out.reverse(), UP.add(new Vec3(-out.z, 0, out.x).scale(hash(all, i + 80) - .5)), (i & 1) == 0 ? 1 : -1, .62, f * own * .8F);
        }
        Radiance.hoop(c, mid.add(0, 1, 0), UP, r, 1.1F, clock * .01F, clock * .01F + TWO_PI, BLUSH, .22F * f, .5F, .5F, .3F);
    }

    /** A shot held still in the air by Stop Everything (bound to it), between a finger and a thumb. */
    static void held(Canvas c, Active a, float t) {
        Entity shot = a.bound(c);
        if (shot == null || shot.getDeltaMovement().lengthSqr() > .01 && t > 4) return;
        shotIn(c, shot, Mth.clamp(t / 3, 0, 1) * fade(t, a.piece().ticks, 0, 10));
    }

    /**
     * Cradle, one second (re-sent each second; the second in the seed): two great hands with their little fingers together under everybody, and the rest
     * of them round, and the tips of them nearly meeting over the top. They're wherever the telekinetic is.
     */
    static void cradle(Canvas c, Active a, float t) {
        Entity who = a.bound(c);
        float f = again(a, t, Cradle.TICKS / 20 - 1), close = a.seed() == 0 ? smooth(0, 16, t) : 1, clock = clock(c), r = a.scale();
        Vec3 centre = who == null ? a.origin() : who.getPosition(c.partial);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 side = new Vec3(s, 0, 0), in = side.scale(-1);
            double out = r * Mth.lerp(close, 1.7, 1.02) + .04 * Math.sin(clock * .1 + s);
            FarHandShape.draw(c, new Pose(centre.add(side.scale(out)).add(0, r * .42, 0), in.add(0, .1, 0), new Vec3(-s * .18, 1, 0), .1F + .2F * close, r * .95F), s, f * .85F, .25F * close, 1);
        }
        if (c.soft()) c.shell(centre.add(0, .2, 0), r, r * .95F, r, HALF_PI, ORCHID, f * .05F * close, .3F, PLAIN, 0);
        if (c.soft()) c.disc(centre.add(0, .05, 0), UP, r, SHADOW, 0, f * .2F * close);
    }
    /** Cradle's answer to somebody reaching in (origin the foe, target the middle of the cradle): a finger, and out they go. */
    static void cradleSwat(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), away = flat(at.subtract(a.target()));
        flicked(c, null, at.subtract(away.scale(.4)), away, across(away), 1.4F, t - 1.5F, fade(t, a.piece().ticks, 1, 5));
        if (t > 1.5F) dent(c, at, away.reverse(), 1, smooth(1.5F, a.piece().ticks, t), fade(t, a.piece().ticks, 1, 5));
    }

    /**
     * Comet ({@code combo/Comet}), the telekinetic's half: a hand shuts round the foe and carries it up and squeezes while it hangs; then lets go, gets
     * behind it, and drives it down along its arc. For a boss (scale past {@code Comet.UNHELD}) it's the ball of fire over its head that's carried, on an
     * open hand. Origin where the foe stood, target the landing.
     */
    static void comet(Canvas c, Active a, float t) {
        Player p = a.bound(c) instanceof Player pl ? pl : null;
        Entity body = c.level.getEntity(a.seed());
        boolean unheld = a.scale() >= Comet.UNHELD;
        float h = Math.max(.6F, a.scale() - (unheld ? Comet.UNHELD : 0)), width = body != null ? PowerCombos.width(body) : .6F;
        float life = a.piece().ticks, f = fade(t, life, 1, 10), size = Math.max(1, KineticGeometry.handScale(width, h));
        int seed = a.seed() * 7 + 19;
        Vec3 from = unheld ? a.origin().add(0, h, 0) : a.origin(), to = unheld ? a.origin().add(0, h * .5, 0) : a.target();
        float tt = Math.min(t, Comet.LAND);
        Vec3 at = Comet.at(from, to, tt), mid = unheld ? at : at.add(0, h * .5, 0), out = p == null ? new Vec3(0, 0, 1) : flat(mid.subtract(p.position())), side = across(out);
        if (p != null && t < Comet.THROW + 2) {
            Vec3 hand = hand(c, p, .62);
            float hold = f * (1 - smooth(Comet.THROW, Comet.THROW + 2, t));
            ripple(c, hand, mid, frac(clock(c) * .08F), hold * .8F);
            stroke(c, new Vec3[]{hand, hand.lerp(mid, .5).add(0, .4, 0), mid}, .05F, hold * .5F, hold * .2F);
        }
        float grip = smooth(0, 4, t) * (1 - smooth(Comet.THROW - 3, Comet.THROW - 1, t));
        if (grip > 0) FarHandShape.draw(c, unheld ? new Pose(mid.subtract(0, .95, 0), UP, out, .3F, 1.3F) : FarHandShape.round(mid, side, out, width, h, .1 + .5 * grip).size(size), 1, f * grip, unheld ? .2F : .4F + .5F * smooth(Comet.LIFTED, Comet.THROW, t), 1);
        if (t >= Comet.THROW - 3 && t < Comet.LAND + 2) {
            float k = smooth(Comet.THROW - 3, Comet.THROW, t), gone = 1 - smooth(Comet.LAND, Comet.LAND + 2, t);
            Vec3 way = Comet.at(from, to, Math.min(Comet.LAND, tt + 2)).add(0, unheld ? 0 : h * .5, 0).subtract(mid), on = way.lengthSqr() < 1e-4 ? UP.reverse() : way.normalize();
            FarHandShape.draw(c, FarHandShape.flat(mid.subtract(on.scale(.35 + width * .5)), on, 1.2F + width * .6F), 1, f * k * gone, 0, 1);
            if (t >= Comet.THROW) streaks(c, mid, way, 2.4F, .4F + width * .3F, f * gone, seed + (int) t);
        }
        if (t >= Comet.LAND) {
            float age = t - Comet.LAND, g = fade(age, life - Comet.LAND, 0, 10);
            Vec3 ground = (unheld ? a.origin() : a.target()).add(0, .06, 0);
            dent(c, ground, UP, 3.2F + width, smooth(0, 12, age), g);
            grit(c, ground, UP, 2F, age, g, seed);
        }
    }
}
