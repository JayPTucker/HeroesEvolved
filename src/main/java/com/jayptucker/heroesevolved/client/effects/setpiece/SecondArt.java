package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientCuts;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.Folds;
import com.jayptucker.heroesevolved.time.TimeGeometry;
import com.jayptucker.heroesevolved.time.TimeMoves;
import com.jayptucker.heroesevolved.time.TimeNodes;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * Space-Time's rule, drawn ({@link TimeShapes} says what the colours mean): the seconds somebody has taken stand behind their
 * shoulders as the marks of a clock ({@link #dial}), a second flies as one of those marks from who it was to whose it is, and every
 * cut of Hiro's sword hangs in the air until the sword is put away ({@link #hang}). Live from {@link ClientReserves} and
 * {@link ClientCuts}; what a move does to the world is {@link TimeArt}'s.
 */
final class SecondArt {
    private static final String POWER = "time_manipulation";
    /** How far behind them the dial stands, how much lower than the neck, and how wide it is. */
    private static final double NECK = 1.4, BACK = .37, LOW = .27;
    private static final float DIAL = .69F;
    /** The other end of a gift: the blow it was for. */
    private static final Set<Piece> SPENT = Set.of(Piece.SECOND_SPENT, Piece.SECOND_GIVEN);

    private SecondArt() {}

    static boolean live() { return ClientCuts.any() || ClientReserves.any(POWER); }

    static void drawLive(Canvas c) {
        // (No film has anybody's dial in it, or a cut left hanging before it: it hung behind them all through Sylar's end.)
        if (com.jayptucker.heroesevolved.client.effects.TempestCamera.filming()) return;
        for (ClientCuts.Cut cut : ClientCuts.all()) hang(c, cut);
        for (Held held : ClientReserves.drawn(POWER))
            if (c.level.getEntity(held.entity) instanceof Player body && body.isAlive() && !body.isSpectator() && body.position().distanceToSqr(c.camera()) < 96 * 96) carried(c, held, body);
    }

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case SECOND_TAKEN -> taken(c, a, t);
            case SECOND_GIVEN -> given(c, a, t);
            case SECOND_SPENT -> spent(c, a, t);
            case TIME_TOUCH -> touch(c, a, t);
            case TIME_SLIP -> hole(c, a.origin().add(0, -1, 0), a.target().add(0, -1, 0), t, 1, 1);
            case TIME_THIRTEENTH -> thirteenth(c, a, t);
            case TIME_OWED -> owed(c, a, t);
            case TIME_CUTS_LAND -> landed(c, a, t);
            case TIME_THOUGHT -> thought(c, a, t);
            case TIME_DIAL -> theirs(c, a, t);
            default -> { }
        }
    }

    // ---- The dial

    static boolean first(Entity p) { Minecraft mc = Minecraft.getInstance(); return p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON; }

    /** Where the dial stands behind somebody: its middle, the way it faces (away from their back), its right and its up. */
    private record Back(Vec3 at, Vec3 axis, Vec3 right, Vec3 up) {
        Vec3 out(float angle) { return right.scale(cos(angle)).add(up.scale(sin(angle))); }
    }
    private static Back back(LivingEntity body, float partial) {
        Vec3 ahead = Vec3.directionFromRotation(0, rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        // Their right hand is on the right of whoever stands behind them, and a clock is read from there.
        return new Back(body.getPosition(partial).add(BodyAnchors.neck(body, partial)).subtract(ahead.scale(BACK)).add(0, NECK - LOW, 0), ahead.scale(-1), new Vec3(-ahead.z, 0, ahead.x), UP);
    }
    private static float turn(int slot, int of) { return HALF_PI - slot * TWO_PI / Math.max(1, of); }
    /** Where the {@code slot}th mark goes: behind them, or, through your own eyes, round your hand. */
    private static Vec3 place(Canvas c, LivingEntity body, int slot, int of) {
        if (first(body)) return watch(c, body);
        Back back = back(body, c.partial);
        return back.at.add(back.out(turn(slot, of)).scale(DIAL));
    }
    /** Your own hand, as you see it. */
    private static Vec3 watch(Canvas c, LivingEntity body) {
        Vec3 look = body.getViewVector(c.partial), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90);
        return c.camera().add(look.scale(.72)).add(right.scale(body.getMainArm() == HumanoidArm.RIGHT ? .36 : -.36)).subtract(right.cross(look).normalize().scale(.36));
    }

    private static void carried(Canvas c, Held held, Player body) {
        boolean mine = first(body);
        Vec3 feet = body.getPosition(c.partial);
        doing(c, held, body, feet, mine);
        if (body.isInvisible() && !mine || body.isSleeping()) return;
        int of = Math.max(1, Math.round(held.capacity)), now = Mth.floor(held.shown + .001F);
        float part = held.shown - now, faint = 1 - .7F * held.eased(TimeMoves.FAINT, c.partial);
        if (mine) { if (held.lit(c.partial) > .05F) wrist(c, body, held, of, held.lit(c.partial)); return; }
        dial(c, back(body, c.partial), held, of, now, part, faint);
    }

    /** The same dial behind Sylar, Peter or anyone else with this power: what they have taken from people, and where it went. */
    private static void theirs(Canvas c, Active a, float t) {
        if (com.jayptucker.heroesevolved.client.effects.TempestCamera.filming()) return;
        if (SetPieceClient.superseded(a, Piece.TIME_DIAL, 0) || !(a.bound(c) instanceof LivingEntity body) || !body.isAlive() || body.isInvisible()) return;
        float life = a.piece().ticks, f = fade(t, a.scale() < .5F ? 16 : life, a.scale() > 1.5F || a.scale() < .5F ? 0 : 5, a.scale() < .5F ? 14 : 24);
        if (f <= .02F) return;
        Back back = back(body, c.partial);
        int now = Math.round(a.scale()), of = 12;
        for (int i = 0; i < of; i++) {
            boolean big = i % 3 == 0;
            Vec3 out = back.out(turn(i, of)), at = back.at.add(out.scale(DIAL));
            // The newest gets there when the mark that was thrown does.
            float k = i < now - 1 ? 1 : i == now - 1 ? smooth(9, 13, t) : 0;
            if (k > .02F) bar(c, at, out, k * f, big, 1, false);
            else if (f > .5F) empty(c, at, out, big ? 1.25F : 1, mix(BRONZE, AMBER, .45F));
        }
    }

    /** The marks of a clock behind their shoulders, lit for as many seconds as they have. */
    private static void dial(Canvas c, Back back, Held held, int of, int now, float part, float alpha) {
        boolean surging = held.surging(), spent = held.spent();
        for (int i = 0; i < of; i++) {
            float angle = turn(i, of), k = i < now ? 1 : i == now ? part : 0;
            boolean big = i * 4 % of == 0;
            Vec3 out = back.out(angle), at = back.at.add(out.scale(DIAL));
            if (k > .02F) bar(c, at, out, k * alpha, big, 1, surging || held.glowShown >= .99F);
            else empty(c, at, out, big ? 1.25F : 1, spent ? DEEP : mix(BRONZE, AMBER, .45F));
        }
        // The thirteenth, in the middle, where there isn't an hour.
        float thirteenth = surging ? 1 : smooth(.05F, 1, held.glowShown);
        if (thirteenth > .02F && !spent) {
            bar(c, back.at, back.up, thirteenth * alpha, true, 1.4F, true);
            if (c.glow()) c.glow(back.at, .34F, PALE, .5F * thirteenth * alpha);
        }
        if (surging && !c.solid()) {
            // Everybody else has stopped; this one goes round.
            float t = c.time();
            arc(c, back.at, back.axis, DIAL * 1.24F, .05F, 1, true, .7F * alpha);
            for (int i = 0; i < 3; i++) {
                float from = -t * .16F + i * TWO_PI / 3;
                c.ring(back.at, back.axis, DIAL * 1.24F, c.soft() ? .13F : .1F, from, from + .8F, c.soft() ? BRONZE : PALE, .7F * alpha);
            }
        }
    }

    /** The same through your own eyes: a watch without the watch, round the hand that is busy. */
    private static void wrist(Canvas c, Player body, Held held, int of, float alpha) {
        if (c.solid()) return;
        Vec3 at = watch(c, body), axis = body.getViewVector(c.partial).scale(-1), right = Vec3.directionFromRotation(0, body.getViewYRot(c.partial) + 90), up = right.cross(axis.scale(-1)).normalize();
        int now = Mth.floor(held.shown + .001F);
        for (int i = 0; i < of; i++) {
            float angle = turn(i, of);
            Vec3 out = right.scale(cos(angle)).add(up.scale(sin(angle)));
            boolean lit = i < now;
            Vec3 a = at.add(out.scale(.155)), b = at.add(out.scale(i * 4 % of == 0 ? .205 : .19));
            if (c.soft()) c.line(a, b, lit ? .022F : .012F, BRONZE, .6F * alpha, .6F * alpha);
            else if (lit) { c.line(a, b, .014F, GOLD, alpha, alpha); c.line(a, b, .005F, PALE, alpha, alpha); }
            else c.line(a, b, .005F, AMBER, .35F * alpha, .35F * alpha);
        }
    }

    /** What they are doing for as long as they do it. */
    private static void doing(Canvas c, Held held, Player body, Vec3 feet, boolean mine) {
        if (c.solid()) return;
        float t = c.time(), p = c.partial;
        float faint = held.eased(TimeMoves.FAINT, p), hang = held.eased(TimeMoves.HANG, p), rain = held.eased(TimeMoves.RAIN, p), foot = held.eased(TimeMoves.FOOT, p),
                grip = held.eased(TimeMoves.GRIP, p), lift = held.eased(TimeMoves.LIFT, p);
        if (faint > .01F) {
            // Between where they were and where they are: the hole hasn't shut, and it won't until they decide.
            float a = faint * (mine ? .45F : 1);
            face(c, feet.add(0, .05, 0), UP, .8F, HOUR, MINUTE, false, .7F * a);
            for (int i = 0; i < 2; i++) {
                float r = .62F + .1F * i, from = t * (i == 0 ? .05F : -.07F);
                Vec3 at = feet.add(0, .35 + 1.15 * i, 0);
                for (int k = 0; k < 3; k++) c.ring(at, UP, r, c.soft() ? .09F : .05F, from + k * TWO_PI / 3, from + k * TWO_PI / 3 + 1.2F, c.soft() ? DUSK : i == 0 ? VIOLET : ICE, .7F * a);
            }
        }
        if (hang > .01F) { cage(c, feet, body.getBbHeight(), body.getBbWidth(), 9, -1, hang * (mine ? .6F : 1)); if (!mine) motes(c, feet, 1.1F, 2.1F, 12, body.getId(), 0, 0, false, .8F * hang); }
        if (rain + foot > .01F) {
            // What is under their feet: drops that stopped falling, one or two to each step.
            float a = Math.max(rain, foot);
            for (int i = 0; i < 7; i++) {
                float g = hash(body.getId(), i) * TWO_PI, far = .16F + .5F * hash(body.getId(), i + 20);
                Vec3 at = feet.add(cos(g) * far, -.04 - .12 * hash(body.getId(), i + 40), sin(g) * far);
                seam(c, at, at.add(0, .2, 0), .018F, false, .8F * a);
            }
            arc(c, feet.add(0, .02, 0), UP, .42F, .05F, 1, false, .8F * a);
        }
        if (grip > .01F) {
            // An open hand with somebody's whole day in it.
            Vec3 way = body.getViewVector(p), hand = mine ? watch(c, body).add(way.scale(.25)) : TimeGeometry.hand(body, way, p).add(way.scale(.12));
            face(c, hand, way, mine ? .12F : .3F, HOUR, MINUTE, false, grip);
        }
        if (lift > .01F && !mine) for (int i = 0; i < 3 && i * 2 + 2 < held.trail.size(); i++) {
            Vec3 at = List.copyOf(held.trail).get(i * 2 + 2);
            if (at.distanceToSqr(feet) > .1) c.ring(at.add(0, 1, 0), norm(feet.subtract(at), UP), .4F - .08F * i, c.soft() ? .08F : .04F, 0, TWO_PI, c.soft() ? BRONZE : GOLD, (.6F - .15F * i) * lift);
        }
    }

    // ---- Seconds on their way

    /** One leaves who it was and joins the dial of who took it: the {@code scale}th mark. */
    private static void taken(Canvas c, Active a, float t) {
        final float flies = 10;
        Vec3 to = a.target();
        if (a.bound(c) instanceof LivingEntity taker) {
            Held held = ClientReserves.get(taker.getId(), POWER);
            to = place(c, taker, Math.max(0, Math.round(a.scale()) - 1), held == null ? 12 : Math.max(1, Math.round(held.capacity)));
        }
        second(c, a.origin(), to, t, flies, a.seed());
        if (t < 8 && c.glow()) c.glow(a.origin(), .6F * (1 - t / 8), PALE, .8F * (1 - t / 8));
        if (t >= flies && !(a.bound(c) instanceof Entity e && first(e))) tick(c, to, toward(c, to), t - flies, true, .5F, 1);
    }

    /** One goes to a friend. What was meant to hit them next won't: it goes round them until then ({@code scale} seconds of it). */
    private static void given(Canvas c, Active a, float t) {
        final float flies = 9;
        Entity friend = a.bound(c);
        Vec3 to = friend == null ? a.target() : friend.getPosition(c.partial).add(0, friend.getBbHeight() * .6, 0);
        second(c, a.origin(), to, t, flies, a.seed());
        if (t < flies) return;
        float since = t - flies;
        if (friend == null || a.scale() < 1) { tick(c, to, toward(c, to), since, true, .8F, 1); return; }
        if (since < 12) tick(c, to, UP, since, true, 1.1F, clear(c, to, .6F, 2));
        float left = a.scale() * 20 - since, alpha = unit(since / 4) * unit(left / 20) * (first(friend) ? 0 : 1);
        if (alpha <= .01F || friend.isInvisible() || SetPieceClient.superseded(a, SPENT, a.start() + (long) t)) return;
        float r = friend.getBbWidth() * .6F + .36F, at = (float) (c.now() % 72) / 72 * TWO_PI;
        Vec3 out = new Vec3(cos(at), 0, sin(at)), chest = friend.getPosition(c.partial).add(0, friend.getBbHeight() * .58, 0);
        bar(c, chest.add(out.scale(r)), UP, alpha, true, 1.2F, false);
        if (!c.solid()) c.ring(chest, UP, r, c.soft() ? .07F : .035F, -at - .1F, -at + 1.3F, c.soft() ? BRONZE : AMBER, .45F * alpha);
    }

    /** A blow that isn't happening: the second takes it flat, an inch short, and slides off with it. */
    private static void spent(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), n = norm(a.target().subtract(at), UP), across = side(n), up = norm(across.cross(n), UP);
        float near = clear(c, at, .4F, 1.6F), size = clamp(a.scale(), .8F, 1.6F);
        if (t < 10) {
            float slide = in(clamp((t - 2) / 8, 0, 1));
            Vec3 where = at.add(across.scale(slide * 1.1)).add(up.scale(-slide * .5)), out = up.scale(cos(slide * 5)).add(across.scale(sin(slide * 5)));
            bar(c, where, out, near * (1 - slide * .8F), true, 1.9F * size, t < 3);
        }
        if (c.solid()) return;
        face(c, at, n, .46F * size * (.75F + .25F * out(t / 3)), HOUR, MINUTE, true, near * (1 - smooth(3, 12, t)));
        // The push of it goes on round the outside.
        float k = out(t / 9);
        c.ring(at, n, (.35F + 1.1F * k) * size, (c.soft() ? .16F : .09F) * (1 - k * .7F), 0, TWO_PI, c.soft() ? DUSK : VIOLET, near * (1 - k) * (c.soft() ? .6F : .85F));
        if (c.glow() && t < 5) c.glow(at, .8F * size, PALE, .85F * near * (1 - t / 5));
    }

    /** Two fingers stopped dead on somebody. The body does nothing about it, which is the frightening part. */
    private static void touch(Canvas c, Active a, float t) {
        Vec3 way = norm(a.origin().subtract(a.target()), UP);
        float size = clamp(a.scale(), .8F, 2), near = clear(c, a.origin(), .4F, 1.8F);
        tick(c, a.origin().subtract(way.scale(.06)), way, t, true, .85F * size, near);
        if (c.solid() || t > 9) return;
        // It goes through them and comes out of the other side as a ring, gone violet.
        float k = out(t / 8);
        c.ring(a.origin().add(way.scale(.25 + .75 * k)), way, (.22F + .5F * k) * size, (c.soft() ? .13F : .07F) * (1 - .6F * k), 0, TWO_PI, c.soft() ? DUSK : VIOLET, near * (1 - k) * (c.soft() ? .55F : .8F));
    }

    // ---- The hour that isn't there

    /** It strikes: every hour of a great clock goes off behind them one after another, then the one that isn't on it. */
    private static void thirteenth(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.at(c);
        boolean mine = a.bound(c) instanceof Entity e && first(e);
        Vec3 ahead = a.bound(c) instanceof LivingEntity body ? Vec3.directionFromRotation(0, rotLerp(c.partial, body.yBodyRotO, body.yBodyRot)) : new Vec3(0, 0, 1);
        float life = a.piece().ticks, going = 1 - smooth(life - 14, life, t), r = 2.7F, run = in(unit(t / 20)), all = going * unit(t / 3);
        Vec3 mid = feet.add(0, 2.2, 0).subtract(ahead.scale(1.1));
        if (!mine) {
            face(c, mid, ahead.scale(-1), r, run, run * 12 % 1, true, all * (t < 20 ? 1 : .8F));
            for (int i = 0; i < 12; i++) {
                float since = t - 20F * sqrt((i + 1) / 12F);
                if (since < 0) continue;
                Vec3 right = new Vec3(-ahead.z, 0, ahead.x), out = right.scale(cos(turn(i + 1, 12))).add(UP.scale(sin(turn(i + 1, 12))));
                float flare = Math.max(0, 1 - since / 6);
                seam(c, mid.add(out.scale(r * .88)), mid.add(out.scale(r * (1.04 + .16 * flare))), .06F + .05F * flare, true, all);
            }
        }
        if (t < 20) return;
        float since = t - 20, k = out(since / 16);
        // The thirteenth: in the middle, straight up, and everything that runs outward from it stops.
        if (!mine) { seam(c, mid.add(0, -.55, 0), mid.add(0, .55, 0), .12F, true, all); if (c.glow()) c.glow(mid, 1.9F * (1 - k) + .5F, PALE, .8F * all); }
        for (int i = 0; i < 3; i++) {
            float go = out((since - i * 4) / 18), f = (1 - go) * going;
            if (since < i * 4 || f <= .01F) continue;
            c.ring(feet.add(0, .08, 0), UP, 1 + 23 * go, (c.soft() ? .8F : .42F) * (1 - go * .5F), 0, TWO_PI, c.soft() ? DUSK : i == 0 ? ICE : VIOLET, f * (c.soft() ? .5F : .85F));
        }
        face(c, feet.add(0, .06, 0), UP, 1 + 3.4F * k, HOUR, MINUTE, false, going * .9F);
    }

    /** And stands still for them after, {@code scale} seconds: the same clock, with them on it. */
    private static void owed(Canvas c, Active a, float t) {
        float all = a.scale() * 20, left = 1 - t / all;
        if (left <= 0 || c.solid()) return;
        Entity body = a.bound(c);
        boolean mine = body != null && first(body);
        float f = unit(t / 3) * unit((all - t) / 5);
        cage(c, a.at(c), body == null ? 1.8F : body.getBbHeight(), body == null ? .6F : body.getBbWidth(), t, mine ? 0 : left, f);
        if (!mine) { motes(c, a.at(c), 1.1F, 2.1F, 14, a.seed(), 0, 0, false, .9F * f); for (int i = 0; i < 2; i++) arc(c, a.at(c).add(0, .5 + i, 0), UP, .7F, .06F, left, false, .8F * f); }
    }

    /** Nothing that hits this friend has yet: {@code TimeNodes.THOUGHT} ticks of theirs, kept back. */
    private static void thought(Canvas c, Active a, float t) {
        Entity friend = a.bound(c);
        float f = fade(t, TimeNodes.THOUGHT, 4, 8), left = 1 - t / TimeNodes.THOUGHT;
        if (f <= .01F) return;
        float tall = friend == null ? Math.max(1, a.scale()) : friend.getBbHeight(), r = (friend == null ? .6F : friend.getBbWidth()) * .6F + .42F, spin = (float) (c.now() % 90) / 90 * TWO_PI;
        Vec3 mid = a.at(c).add(0, tall * .58, 0);
        if (friend != null && first(friend)) f *= .3F;
        arc(c, mid, UP, r, .07F, left, true, f);
        for (int i = 0; i < 4; i++) bar(c, mid.add(cos(spin + i * HALF_PI) * r, 0, sin(spin + i * HALF_PI) * r), UP, f, i == 0, 1.1F, false);
        if (t < 12) tick(c, mid, UP, t, true, 1.3F, f);
    }

    // ---- Hiro's sword

    /**
     * A cut that was left: where the edge went, and it is still going there. Steel, with the dark of a stopped second under it, and once
     * in a while a glint that runs from one end to the other. When the sword goes home it happens, all of it, at once.
     */
    private static void hang(Canvas c, ClientCuts.Cut cut) {
        int n = Math.min(cut.inner.size(), cut.tip.size());
        if (n < 2 || cut.tip.get(n / 2).distanceToSqr(c.camera()) > 96 * 96) return;
        float now = (float) (c.level.getGameTime() - cut.made) + c.partial;
        float land = cut.landed < 0 ? -1 : (float) (c.level.getGameTime() - cut.landed) + c.partial, gone = cut.gone < 0 ? -1 : (float) (c.level.getGameTime() - cut.gone) + c.partial;
        float drawn = out((now + 1) / 3), a = land >= 0 ? 1 - smooth(1, ClientCuts.LANDING, land) : gone >= 0 ? 1 - unit(gone / ClientCuts.GOING) : 1;
        // When it happens it opens, once, and is over; till then it is as thin as the edge that made it.
        float open = land < 0 ? 0 : 1 - unit(land / 6), fresh = land < 0 && now < 5 ? 1 - now / 5 : 0, close = .35F + .65F * clear(c, cut.tip.get(n / 2), .6F, 2.4F);
        int upto = Math.max(2, Math.round(n * drawn));
        // A second that ran out: it comes apart from the ends, going violet.
        float shut = gone >= 0 ? .5F * unit(gone / ClientCuts.GOING) : 0;
        Vec3[] tip = new Vec3[upto], back = new Vec3[upto];
        float[] bell = new float[upto], fall = new float[upto];
        double grow = 1 + .1 * open;
        for (int i = 0; i < upto; i++) {
            float u = i / (n - 1F);
            bell[i] = cut.kind == ROUND ? 1 : (float) Math.pow(sin(PI * clamp(u * .96F + .02F, 0, 1)), .7);
            fall[i] = a * close * (u < shut || u > 1 - shut ? 0 : 1);
            Vec3 in = cut.inner.get(i);
            tip[i] = in.add(cut.tip.get(i).subtract(in).scale(grow));
            // The steel itself: a sliver as wide as a hand is thick, tapering to nothing at both ends.
            back[i] = tip[i].add(in.subtract(tip[i]).normalize().scale((.085 + .1 * open) * bell[i]));
        }
        if (c.solid()) {
            if (land > 2 || gone > 3) return;
            for (int i = 1; i < upto; i++) {
                if (fall[i] <= 0 || fall[i - 1] <= 0) continue;
                Vec3 flat = norm(tip[i].subtract(tip[i - 1]).cross(back[i].subtract(tip[i])), UP), see = norm(c.camera().subtract(tip[i]), UP);
                // Polished: it holds the light where it faces you, and goes dark where it turns away.
                float shine = (float) Math.pow(Math.abs(flat.dot(see)), 1.6), run = .5F + .5F * sin(i * .55F + cut.id * 1.7F);
                float[] steel = mix(mix(STEEL, DUSK, .42F), EDGE, unit(.2F + .55F * shine + .2F * run));
                quad(c, back[i - 1], tip[i - 1], tip[i], back[i], steel, 1, 1, 1, 1);
            }
            return;
        }
        // Behind it, the way the blade came: a sheen that is gone before it reaches the hand.
        float sheet = c.soft() ? .26F + .3F * open + .2F * fresh : .07F + .3F * open + .25F * fresh;
        float[] sheen = c.soft() ? DUSK : gone >= 0 ? VIOLET : open > 0 ? EDGE : STEEL;
        for (int i = 1; i < upto; i++) quad(c, cut.inner.get(i - 1), back[i - 1], back[i], cut.inner.get(i), sheen, 0, fall[i - 1] * bell[i - 1] * sheet, fall[i] * bell[i] * sheet, 0);
        float[] wide = new float[upto], thin = new float[upto];
        for (int i = 0; i < upto; i++) { wide[i] = (.05F + .22F * open + .06F * fresh) * bell[i] + .004F; thin[i] = (.011F + .05F * open + .012F * fresh) * bell[i] + .002F; }
        if (c.soft()) { c.ribbon(tip, wide, DUSK, scale(fall, unit(.3F * day(c)))); return; }
        c.ribbon(tip, wide, land >= 0 ? ICE : DEEP, scale(fall, .3F + .5F * open));
        c.ribbon(tip, thin, gone >= 0 ? VIOLET : EDGE, scale(fall, .8F));
        // The glint: each its own time, so a room of them never blinks together.
        float beat = ((float) (c.now() % 6000) + cut.id * 17) % 46 / 11;
        if (land < 0 && gone < 0 && beat < 1) {
            float at = beat * (n - 1);
            int i = Math.min(upto - 2, (int) at);
            if (i >= 0) c.glow(tip[i].lerp(tip[i + 1], unit(at - i)), .16F, EDGE, a * close * sin(PI * beat));
        }
    }
    private static final int ROUND = com.jayptucker.heroesevolved.time.HangingCuts.Kind.ROUND.ordinal();
    private static float[] scale(float[] of, float k) { float[] out = new float[of.length]; for (int i = 0; i < of.length; i++) out[i] = of[i] * k; return out; }

    /** Every cut that was hanging happens to this one: {@code scale} of them, in the same instant, from every way they came. */
    private static void landed(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity foe = a.bound(c);
        Vec3 mid = foe == null ? a.target() : foe.getPosition(c.partial).add(0, foe.getBbHeight() * .5, 0), axis = toward(c, mid), across = side(axis);
        int n = clamp(Math.round(a.scale()), 1, 12);
        float size = foe == null ? 1 : clamp(foe.getBbHeight() * .62F, .8F, 3), near = clear(c, mid, .6F, 2.2F);
        for (int i = 0; i < n; i++) {
            float angle = (i + .5F) / n * PI + (hash(a.seed(), i) - .5F) * .5F, late = i * .35F;
            Vec3 dir = across.scale(cos(angle)).add(0, sin(angle), 0);
            slash(c, mid.add((hash(a.seed(), i + 20) - .5) * .5 * size, (hash(a.seed(), i + 40) - .5) * .7 * size, (hash(a.seed(), i + 60) - .5) * .5 * size), dir, t - late, size, near);
        }
        tick(c, mid, axis, t, false, 1.1F * size, near);
        if (!minimal()) for (int i = 0; i < 4 + n; i++) {
            // Chips of the edge, thrown the way it went.
            float g = hash(a.seed(), i + 80) * TWO_PI, k = t * (.14F + .12F * hash(a.seed(), i + 100));
            Vec3 way = across.scale(cos(g)).add(0, sin(g), 0).add(axis.scale(hash(a.seed(), i + 120) - .3)), at = mid.add(way.scale(.3 * size + k)).add(0, -.012 * t * t, 0);
            float f = near * (1 - smooth(6, 17, t));
            if (f > .01F) c.line(at, at.add(way.scale(.13)), c.soft() ? .05F : .028F, c.soft() ? DUSK : EDGE, f * (c.soft() ? .5F : 1), 0);
        }
    }
}
