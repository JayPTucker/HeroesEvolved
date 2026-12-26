package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.ClientRoads;
import com.jayptucker.heroesevolved.client.ClientRoads.Mark;
import com.jayptucker.heroesevolved.client.ClientRoads.Step;
import com.jayptucker.heroesevolved.client.ClientRoads.Strand;
import com.jayptucker.heroesevolved.client.RedshiftRunPose.Stride;
import com.jayptucker.heroesevolved.redshift.Arrival;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.RedshiftShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * What lasts as long as the server says it does: every road in view with the images standing on it and the light coming
 * down it ({@link ClientRoads}), and what goes with a runner: the rings their feet leave, the light pressed up ahead of
 * them, the Starbow closing, the water thrown up behind. The glow on the body itself is {@code client/RedshiftLayer}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class RedshiftBody {
    private RedshiftBody() {}

    /** Where a foot fell: when, going which way, how fast, on water or not. */
    private record Print(Vec3 at, Vec3 way, long at2, float hard, boolean wet) {}
    private static final class Runner {
        final ArrayDeque<Print> prints = new ArrayDeque<>();
        Vec3 last, way = new Vec3(0, 0, 1), wayWas = way;
        /** The body went against its own way last tick. */
        boolean against;
        double ran;
        /** How fast they go, eased, 0 to 1; how much of the bow is up. */
        float fast, fastWas;
        /** Where their head's own light looks, degrees: it comes round after them. */
        float head;
        long stopped = -100;
        Vec3 stopWay = way, stopAt;
        float stopHard;
        float[][] bands;
        long bandsAt = -1000;
    }
    private static final Map<Integer, Runner> RUNNERS = new HashMap<>();

    static boolean live() { return ClientRoads.any() || ClientReserves.any("redshift"); }

    /** Their own colours up the body, looked up again every few seconds in case they change what they wear. */
    static float[][] bands(LivingEntity body) {
        Runner r = RUNNERS.computeIfAbsent(body.getId(), id -> new Runner());
        long now = body.level().getGameTime();
        if (r.bands == null || now - r.bandsAt > 60 || now < r.bandsAt) { r.bands = SkinColours.bands(body, ROWS); r.bandsAt = now; }
        return r.bands;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        if (!live()) { if (!RUNNERS.isEmpty()) RUNNERS.clear(); return; }
        long now = mc.level.getGameTime();
        for (Held held : ClientReserves.of("redshift")) {
            if (!(mc.level.getEntity(held.entity) instanceof LivingEntity body)) continue;
            Runner r = RUNNERS.computeIfAbsent(held.entity, id -> new Runner());
            Vec3 at = body.position(), moved = r.last == null ? Vec3.ZERO : at.subtract(r.last);
            r.last = at;
            double far = moved.horizontalDistance();
            if (far > 6) far = 0;
            r.head += wrapDegrees(body.getYHeadRot() - r.head) * .2F;
            boolean running = held.flag(RedshiftService.RUNNING);
            var pose = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(held.entity);
            boolean passing = pose != null && pose.name().startsWith("RS_") && far > .7;
            float was = r.fast;
            r.fastWas = r.fast;
            r.fast += ((running || passing ? Math.clamp((float) (far - .3) / 1.1F, .2F, 1) : 0) - r.fast) * (running || passing ? .3F : .55F);
            if (r.fast < .02F) r.fast = 0;
            r.wayWas = r.way;
            if (far > .1) {
                Vec3 to = moved.multiply(1, 0, 1).normalize();
                // One tick the other way is the server putting the body right, not a turn: the whole view would flash its other colour.
                if (r.way != null && r.fast > .1F && to.dot(r.way) < -.3 && !r.against) r.against = true;
                else { r.against = false; r.way = to; }
            }
            // The body stops first: what it was carrying with it goes on past.
            if (was > .45F && !running && !passing && far < .25) { if (SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.RS_STOP, held.entity) == null) r.stopped = now; r.stopWay = r.way; r.stopAt = at; r.stopHard = was; r.fast = r.fastWas = 0; }
            if (running || passing) {
                double before = r.ran;
                r.ran += far;
                // One foot, then the other: every half turn of a stride.
                if (Math.floor(before / 2.2) != Math.floor(r.ran / 2.2) && (body.onGround() || body.isInWater() || Math.abs(moved.y) < .05)) {
                    r.prints.addFirst(new Print(at, r.way, now, Math.max(.3F, r.fast), !mc.level.getFluidState(net.minecraft.core.BlockPos.containing(at.x, at.y - .2, at.z)).isEmpty()));
                    while (r.prints.size() > 14) r.prints.removeLast();
                }
            }
            r.prints.removeIf(p -> now - p.at2 > 14);
        }
        RUNNERS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) RUNNERS.clear(); }

    static void drawLive(Canvas c) {
        double now = c.level.getGameTime() + (double) c.partial;
        for (Strand r : ClientRoads.all()) {
            r.frame(now, c.partial);
            if (r.empty()) continue;
            LivingEntity body = r.body();
            if (body == null) continue;
            if (Math.min(r.end().distanceToSqr(c.camera()), r.at((r.tail() + r.length()) / 2).distanceToSqr(c.camera())) > 180 * 180) continue;
            Held held = ClientReserves.get(r.runner, "redshift");
            if (r.lit() && r.since(now) > 0) coming(c, r, body, now, true); else standing(c, r, body, held, now);
        }
        if (!com.jayptucker.heroesevolved.client.ClientTimeFlow.light().isEmpty()) com.jayptucker.heroesevolved.client.ClientProjectileTime.forEachShot(shot -> {
            Vec3 at = shot.getPosition(c.partial);
            if (com.jayptucker.heroesevolved.client.ClientTimeFlow.inLight(at.x, at.z) && at.distanceToSqr(c.camera()) < 96 * 96)
                shot(c, at.add(0, shot.getBbHeight() * .5, 0), com.jayptucker.heroesevolved.client.ClientProjectileTime.direction(shot), 1);
        });
        for (Held held : ClientReserves.drawn("redshift")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.position().distanceToSqr(c.camera()) > 180 * 180) continue;
            runner(c, held, body, now);
        }
    }

    // ---- Roads

    /** Every four blocks an image, and a little over. */
    private static double full(Strand r) { return Math.max(6, r.length() - r.tail()); }

    private static Stride stride(Step at, float k) { return new Stride((.35F + .6F * at.pace()) * k, at.phase(), at.turn() * k); }

    /** Run, and hanging where it was: the smear reddening back from their heels, the images standing on it. */
    private static void standing(Canvas c, Strand r, LivingEntity body, Held held, double now) {
        float there = r.left(now), a = there;
        double len = r.length(), tail = r.tail(), full = full(r);
        // Held light glows; an open road has gone cold already, all but where someone is carried.
        boolean slow = held != null && held.flag(RedshiftService.SLOW_LIGHT) && !r.open;
        if (r.open) { open(c, r, body, now, there); return; }
        // A road with nobody late on it is only what they have just run.
        if (r.images.isEmpty() && !r.lit()) { tail = Math.max(tail, len - 7); a *= .75F; full = 9; }
        road(c, track(r), tail, len, bands(body), Smear.of(a, full));
        for (Mark i : r.images) {
            Step at = r.step(i.s);
            float old = (float) Math.clamp((len - i.s) / full, 0, 1), in = i.in(now) * smooth(.3F, 1.5F, (float) (len - i.s));
            double left = i.left(now);
            if (left >= 0) {
                if (i.spent()) { spend(c, body, at.at(), at.yaw(), level(at.way()), stride(at, 1), (float) left); continue; }
                if (i.dropped()) { image(c, body, at.at(), at.yaw(), stride(at, 1), -1, a * .7F * (1 - (float) left / 8), true); continue; }
                // Nobody called it: it comes home by itself, softly.
                float k = (float) Math.min(1, left / RedshiftGeometry.SOFT);
                Step to = r.step(i.s + (len - i.s) * k * k);
                image(c, body, to.at(), to.yaw(), stride(to, 1 - smooth(.7F, 1, k)), lerp(k, -.6F, .8F), a * .8F * (1 - smooth(.75F, 1, k)), true);
                TogetherArt.worn(c, i, held, to.at(), to.yaw(), stride(to, 1 - smooth(.7F, 1, k)), a, now, k);
                continue;
            }
            image(c, body, at.at(), at.yaw(), stride(at, 1), -Math.clamp(.2F + .75F * old, 0, 1), in * a * (1 - .3F * old), true);
            TogetherArt.worn(c, i, held, at.at(), at.yaw(), stride(at, 1), in * a, now, -1);
            if (i.burning) flames(c, at.at(), at.way(), now + i.s, a * in);
            // In held light each one stands in a ring of its own: they are what the holding is paid with.
            if (slow) dring(c, at.at().add(0, .05, 0), .55F + .05F * sin(clock(c) * .2F + i.s), .14F, level(at.way()), .5F * a * in);
        }
    }

    /** Its light on the way home: each image runs the road from where it stood, going from red to teal as it turns to come. */
    private static void coming(Canvas c, Strand r, LivingEntity body, double now, boolean gear) {
        float there = r.left(now);
        double len = r.length(), d = r.come(now), full = full(r);
        float[][] own = bands(body);
        boolean leaves = r.kind == Arrival.Kind.ALL;
        double first = len;
        for (Mark i : r.images) if (i.left(now) < 0) first = Math.min(first, i.s + (leaves ? 0 : d));
        if (leaves) { road(c, track(r), r.tail(), len, own, Smear.of(.7F * there * (1 - smooth(4, 14, (float) r.since(now))), full)); }
        else if (first < len - .1) road(c, track(r), Math.max(r.tail(), first), len, own, Smear.of(.8F * there, full));
        Entity foe = leaves ? c.level.getEntity(r.foe) : null;
        for (Mark i : r.images) {
            if (i.left(now) >= 0) continue;
            if (leaves) {
                if (foe == null) continue;
                Vec3 from = r.at(i.s), to = foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5 - 1, 0);
                Track line = Track.between(from, to);
                double far = from.distanceTo(to);
                if (d >= far + .6) continue;
                road(c, line, Math.max(0, d - 3), Math.min(far, d), own, new Smear(there, full, smooth(0, 2, (float) d), 0, false));
                Vec3 way = to.subtract(from);
                image(c, body, line.at(d), yaw(way), new Stride(1, (float) (i.s + d) * .72F, 0), lerp(smooth(0, .5F, (float) (d / far)), -.7F, 1), .95F * there, gear);
                continue;
            }
            double y = i.s + d;
            if (y >= len) continue;
            // Whoever comes back for their light takes it where they meet it.
            if (r.kind == Arrival.Kind.LEFT && r.at(y).distanceToSqr(body.getPosition(c.partial)) < 2.6) continue;
            float h = lerp(smooth(0, .65F, (float) (d / Math.max(.5, len - i.s))), -.7F, 1);
            road(c, track(r), Math.max(i.s, y - 2.6), y, own, new Smear(there, full, smooth(0, 3, (float) d), 0, true));
            Step at = r.step(y);
            float k = 1 - smooth(2.4F, .5F, (float) (len - y));
            boolean stands = r.kind == Arrival.Kind.RUN;
            Stride s = new Stride(stands ? 1 : 1 - k * .999F, at.phase() + (float) d * .2F, at.turn());
            TogetherArt.worn(c, i, ClientReserves.get(r.runner, "redshift"), at.at(), at.yaw(), s, there, now, (float) (d / Math.max(.5, len - i.s)));
            image(c, body, at.at(), at.yaw(), s, h, .95F * there * (1 - smooth((float) len - .7F, (float) len, (float) y)), gear);
            if (i.burning) flames(c, at.at(), at.way(), now + i.s, there);
        }
    }

    /** Left open for friends: cold underfoot, with light running along it the way it carries them. */
    private static void open(Canvas c, Strand r, LivingEntity body, double now, float a) {
        double len = r.length(), tail = r.tail();
        float in = smooth(0, 8, r.opened(now));
        road(c, track(r), tail, len, bands(body), new Smear(.55F * a, len - tail, 0, .55F * in, true));
        if (c.solid()) return;
        // Rings bunched along it toward its end, running that way.
        double each = 3.2, run = (now * RedshiftGeometry.CARRIES * .6) % each;
        for (double s = tail + run; s < len - .4; s += each) {
            Vec3 at = r.at(s), way = r.way(s);
            if (at.distanceToSqr(c.camera()) > 70 * 70) continue;
            float edge = smooth(0, 2, (float) (s - tail)) * smooth(0, 2, (float) (len - s));
            for (int j = 0; j < 3; j++) chevron(c, at.add(way.scale(-.34 * j)), way, .95F, .8F * a * in * edge * (1 - .28F * j), j);
        }
    }
    /** One bend of light lying on the road, its point the way the road goes: teal at the point, red at the ends it leaves. */
    static void chevron(Canvas c, Vec3 at, Vec3 way, float half, float a, int j) {
        Vec3 f = norm(way), side = right(way), o = at.add(0, .06, 0);
        float w = .13F;
        Vec3 was = null;
        float[] colWas = null;
        float aWas = 0;
        for (int i = 0; i <= 10; i++) {
            float g = i / 5F - 1, e = 1 - Math.abs(g);
            Vec3 p = o.add(side.scale(g * half)).add(f.scale(-.62 * g * g * half));
            float[] col = mix(c.soft() ? RED_D : RED, c.soft() ? TEAL : mix(TEAL, MINT, .4F), smooth(0, .75F, e));
            float al = a * (c.soft() ? .6F : .7F) * smooth(0, .35F, e + .06F);
            if (was != null) {
                vq(c, was.subtract(f.scale(w)), p.subtract(f.scale(w)), p, was, colWas, col, col, colWas, 0, 0, al, aWas);
                vq(c, was, p, p.add(f.scale(w * .6)), was.add(f.scale(w * .6)), colWas, col, col, colWas, aWas, al, 0, 0);
            }
            was = p; colWas = col; aWas = al;
        }
    }

    /** An image that was on fire when it was left: it still is. */
    static void flames(Canvas c, Vec3 feet, Vec3 way, double t, float a) {
        if (c.solid()) return;
        for (int i = 0; i < 9; i++) {
            float life = (float) ((t * .06 + hash(77, i)) % 1), g = hash(78, i) * TWO_PI, r = .12F + .2F * hash(79, i), h = .3F + 1.2F * hash(80, i);
            Vec3 at = feet.add(cos(g) * r, h, sin(g) * r), top = at.add(way.scale(-.5 * life)).add(0, .3 + .5 * life, 0);
            float al = a * sin(PI * life) * (c.soft() ? .5F : .7F);
            c.ribbon(new Vec3[]{at, at.lerp(top, .5), top}, new float[]{.05F, .13F, .02F}, c.soft() ? new float[]{.85F, .3F, .05F} : new float[]{1, .5F, .12F}, new float[]{0, al, 0});
        }
    }

    static Track track(Strand r) {
        return new Track() {
            @Override public Vec3 at(double s) { return r.at(s); }
            @Override public Vec3 way(double s) { return r.way(s); }
            @Override public boolean broken(double a, double b) { return r.broken(a, b); }
        };
    }

    // ---- What goes with a runner

    private static void runner(Canvas c, Held held, LivingEntity body, double now) {
        Runner r = RUNNERS.get(held.entity);
        if (r == null) return;
        boolean unseen = held.flag(RedshiftService.UNSEEN), me = body == Minecraft.getInstance().player, inside = me && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        Vec3 feet = body.getPosition(c.partial), way = r.way;
        float fast = lerp(c.partial, r.fastWas, r.fast);
        if (!unseen) for (Print p : r.prints) {
            float e = (float) (now - p.at2);
            // Each opens from where it was made while they go on, so they bunch up ahead and spread out behind.
            if (e < 9) dring(c, p.at.add(0, .05, 0), .15F + .36F * e, .1F + .05F * e, p.way, .6F * p.hard * (1 - e / 9));
            if (p.wet && e < 14) wing(c, p, e);
        }
        if (!unseen && !inside) TogetherArt.printed(c, body, held);
        float bow = smooth(.55F, 1, fast) * (held.flag(RedshiftService.FLAT) ? 1 : .55F);
        if (bow > .01F && !unseen) {
            // Out of the runner's own eye it stands a little further off, so it never fills the view.
            Vec3 at = feet.add(way.scale(inside ? 2.1 : 1.05));
            bow(c, at, way, .95F, 2.15F, bow * (inside ? .34F : .9F));
        }
        float glow = held.glowShown;
        // Too little of it closed and it is only a scrap of colour hanging in the sky.
        if (glow > .14F && !unseen) {
            float up = (held.flag(RedshiftService.FLAT) || fast > .3F ? 1 : .6F) * smooth(.14F, .3F, glow);
            Vec3 f = inside ? body.getViewVector(c.partial) : way, at = inside ? body.getEyePosition(c.partial).add(f.scale(4.2)) : feet.add(way.scale(1.9)).add(0, 1, 0);
            starbow(c, at, f.scale(-1), inside ? 1.75F : 1.15F, glow, (inside ? .55F : .8F) * up, inside ? .2F : .3F);
        }
        // From Level 30 an arc of it stands behind their shoulders at rest, and goes ahead of them as they gather speed.
        float still = 1 - smooth(.05F, .4F, fast);
        if (held.growth >= 3 && still > .01F && glow < .5F && !unseen && !inside) {
            Vec3 facing = Vec3.directionFromRotation(0, rotLerp(c.partial, body.yBodyRotO, body.yBodyRot));
            starbow(c, feet.add(0, 1.32 * body.getBbHeight() / 1.8, 0).subtract(facing.scale(.42)), facing.scale(-1), .72F, .3F + .02F * sin(clock(c) * .06F), .62F * still * (1 - 2 * glow), .2F);
        }
        // From Level 10 their shadow is a step behind them, even at a walk.
        if (held.growth >= 1 && c.soft() && !unseen && body.onGround() && held.trail.size() > 8) {
            Vec3 old = java.util.List.copyOf(held.trail).get(8);
            double far = old.distanceTo(feet);
            if (far > .12 && far < 5) c.disc(old.add(0, .025, 0), UP, .5F, DARK, .5F * smooth(.12F, .8F, (float) far) * (1 - .6F * fast), 0);
        }
        // The wind and the dust get there after them, in that order.
        float e = (float) (now - r.stopped);
        if (r.stopAt != null && e < 28) {
            rush(c, r.stopAt, r.stopWay, e - 1, 5 + (int) (9 * r.stopHard), ground(c, r.stopAt), (int) (r.stopped % 997));
            for (int i = 0; i < 4; i++) { float q = e - 4 - i * 2; if (q > 0 && q < 14) dring(c, r.stopAt.add(0, .05, 0), .3F + .24F * q, .12F, r.stopWay, .6F * r.stopHard * (1 - q / 14)); }
        }
        // Flat out they carry their next blow's light with them.
        if (held.eased(RedshiftService.LOADED, c.partial) > .01F && !unseen) {
            float k = held.eased(RedshiftService.LOADED, c.partial);
            for (int i = 0; i < 3; i++) dring(c, feet.add(way.scale(.55 + .16 * i)).add(0, 1.25, 0), .3F + .05F * i, .07F, UP, .5F * k * (1 - .25F * i), way);
        }
    }

    /** A shot in slow light: the light ahead of it pressed into a stack of teal rings, the light behind it drawn out in red ones. */
    static void shot(Canvas c, Vec3 at, Vec3 dir, float k) {
        if (c.solid() || k <= .02F) return;
        k *= smooth(.7F, 2.2F, (float) Math.sqrt(at.distanceToSqr(c.camera())));
        for (int i = 0; i < 4; i++) c.ring(at.add(dir.scale(.08 + .075 * i + .016 * i * i)), dir, .09F + .055F * i, .05F, 0, TWO_PI, c.soft() ? TEAL_D : i > 0 ? TEAL : MINT, k * (c.soft() ? .75F : .9F) * (1 - .17F * i));
        for (int i = 0; i < 6; i++) c.ring(at.subtract(dir.scale(1.05 + .34 * i + .13 * i * i)), dir, .11F + .06F * i, .07F + .012F * i, 0, TWO_PI, c.soft() ? RED_D : RED, k * (c.soft() ? .8F : .62F) * (1 - i / 6.5F));
    }

    /** Water thrown up in two wings, opening behind the feet. */
    private static void wing(Canvas c, Print p, float e) {
        if (c.solid()) return;
        Vec3 side = right(p.way);
        float y = Math.max(.02F, .3F * e - .021F * e * e), out = .22F + .1F * e, a = smooth(0, 1.5F, e) * (1 - e / 14) * (.5F + .5F * p.hard);
        float[] col = c.soft() ? new float[]{.86F, .94F, .97F} : MINT;
        float m = c.soft() ? .55F : .16F;
        for (int g = -1; g <= 1; g += 2) {
            Vec3 was = null, top = null;
            for (int i = 0; i <= 6; i++) {
                float k = i / 6F, tall = y * (.45F + .75F * vn(47 + g, p.at.x + i * .8)) * sin(PI * (.12F + .76F * k));
                Vec3 o = p.at.add(p.way.scale(-1.3 + 2.6 * k)), lo = o.add(side.scale(g * out * .5)).add(0, .02, 0), hi = o.add(side.scale(g * out)).add(0, tall, 0);
                if (was != null) vq(c, was, lo, hi, top, col, col, col, col, a * m, a * m, 0, 0);
                was = lo; top = hi;
            }
        }
        c.ring(p.at.add(0, .04, 0), .3F + .14F * e, .2F, new float[]{.85F, .95F, .95F}, (c.soft() ? .4F : .12F) * a);
    }

    /** How fast somebody is going, for the light on their own body, 0 to 1. */
    static float fast(int id, float partial) { Runner r = RUNNERS.get(id); return r == null ? 0 : lerp(partial, r.fastWas, r.fast); }
    /** How far round their head's own light still has to come after it, degrees. */
    static float headBehind(LivingEntity body, float partial) { Runner r = RUNNERS.get(body.getId()); return r == null ? 0 : wrapDegrees(r.head - rotLerp(partial, body.yHeadRotO, body.yHeadRot)); }
    static Vec3 way(int id) { Runner r = RUNNERS.get(id); return r == null ? null : r.way; }
    /** The way they go between one tick and the next, so a turn sweeps the view instead of jumping it. */
    static Vec3 way(int id, float partial) {
        Runner r = RUNNERS.get(id);
        if (r == null) return null;
        Vec3 between = r.wayWas.lerp(r.way, partial);
        return between.lengthSqr() < .05 ? r.way : between.normalize();
    }
}
