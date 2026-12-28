package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.heavyweight.Handholds;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.norm;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.HeavyweightShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * What a Heavyweight shows for as long as the server says so: every step pressed into the ground by what they carry, the
 * slabs behind a charge, chalk shed in One More, how light they are once it is gone, and the holds punched into walls. The
 * chalk on the skin itself is {@code client/ChalkArms}'s; what they hold is {@code HeftRenderer}'s and {@code HeftPoses}'.
 */
final class HeavyweightBody {
    /** One step: where, how heavy, when, and which foot. */
    private record Step(Vec3 at, float weight, long when) {}
    private static final class Walk { Vec3 last; int foot; long told; final List<Step> steps = new ArrayList<>(); }
    private static final Map<Integer, Walk> WALKS = new HashMap<>();

    private HeavyweightBody() {}

    static boolean live() { return HouseView.any() || ClientReserves.any("heavyweight") || !Handholds.known().isEmpty(); }

    static void drawLive(Canvas c) {
        float t = clock(c);
        long now = c.level.getGameTime();
        HouseView.marks(c);
        for (Handholds.Hold h : List.copyOf(Handholds.known())) if (h.until() > now && h.at().distanceToSqr(c.camera()) < 48 * 48) hold(c, h, Math.min(1, (h.until() - now - c.partial) / 30));
        for (Held held : ClientReserves.drawn("heavyweight")) {
            if (!(c.level.getEntity(held.entity) instanceof LivingEntity body) || !body.isAlive() || body.isSpectator() || body.isInvisible()
                    || body.position().distanceToSqr(c.camera()) > 200 * 200) continue;
            bearer(c, held, body, t, now);
        }
        WALKS.keySet().removeIf(id -> ClientReserves.get(id, "heavyweight") == null);
    }

    /** Four fingers and a thumb, gone into the wall, and chalk left round them. */
    private static void hold(Canvas c, Handholds.Hold h, float k) {
        if (!c.soft() || k <= 0) return;
        Vec3[] m = frame(h.out(), UP);
        palm(c, h.at(), h.out(), UP, .3, .5F * k);
        for (int i = 0; i < 4; i++) {
            Vec3 at = put(h.at(), m, .12 - .01 * i * i, .034, -.1 + .066 * i);
            WorldwalkingShapes.quad(c, put(at, m, -.05, 0, -.026), put(at, m, -.05, 0, .026), put(at, m, .06, 0, .024), put(at, m, .06, 0, -.024), mul(SLATE_D, .45F), .92F * k, .92F * k, .92F * k, .92F * k);
        }
    }

    private static void bearer(Canvas c, Held held, LivingEntity body, float t, long now) {
        Vec3 feet = body.getPosition(c.partial);
        float weight = held.away;
        boolean me = ConjureArt.self(body);
        Walk w = WALKS.computeIfAbsent(held.entity, k -> new Walk());
        if (w.told != now) {
            w.told = now;
            w.steps.removeIf(s -> now - s.when > 18);
            boolean charging = held.flag(HeavyweightService.BARGE) || held.flag(HeavyweightService.PLOUGH), heavy = weight >= 1.5F || held.surging() || charging;
            if (w.last == null || w.last.distanceToSqr(body.position()) > 64) w.last = body.position();
            double stride = charging ? 1.3 : body.isSprinting() ? 1.5 : 1.05;
            Vec3 gone = body.position().subtract(w.last).multiply(1, 0, 1);
            if (heavy && body.onGround() && gone.length() >= stride) {
                Vec3 side = norm(gone.cross(UP)).scale((w.foot++ & 1) == 0 ? .16 : -.16);
                w.last = body.position();
                w.steps.add(new Step(body.position().add(side), Math.min(4.5F, Math.max(charging ? 2 : 1, weight * .7F)), now));
            } else if (!body.onGround()) w.last = body.position();
        }
        for (Step s : w.steps) footfall(c, laid(c, s.at.x, s.at.y, s.at.z), s.weight * (me ? .8F : 1), now - s.when + c.partial);

        // The ground under them knows: bruise under the soles, more of it the more they hold.
        float load = unit(weight / Math.max(2, held.capacity)), surge = held.surging() ? 1 : 0, strain = held.eased(HeavyweightService.STRAIN, c.partial);
        if (c.soft() && body.onGround() && (load > .1F || surge > 0 || strain > 0))
            c.disc(feet.add(0, .035, 0), UP, .45F + .5F * load + .35F * surge + .3F * strain, dim(c, BRUISE), .5F * Math.max(load, Math.max(surge * (.85F + .15F * sin(t * .35F)), strain)), 0);

        // Behind the shoulder of a charge, everything they weigh, leaning in.
        float barge = held.eased(HeavyweightService.BARGE, c.partial), plough = held.eased(HeavyweightService.PLOUGH, c.partial);
        if (barge > .02F || plough > .02F) {
            Vec3 run = body.position().subtract(new Vec3(body.xo, body.yo, body.zo)), d = run.horizontalDistanceSqr() > 1e-4 ? norm(run) : Vec3.directionFromRotation(0, body.yBodyRot);
            int n = Math.clamp(Math.round(weight) + 1, 2, 6);
            for (int i = 0; i < n; i++) {
                double jog = .05 * sin(t * 1.4F + i);
                Vec3 at = feet.add(0, 1.02 + jog, 0).subtract(d.scale(.58 + .24 * i));
                slab(c, at, d, UP, .46 + .035 * i, .05, Math.max(barge, plough) * (1 - .1F * i) * clear(c, at, me ? 1.1F : .4F));
            }
            if (body.onGround()) for (int i = 0; i < 2; i++) {
                float e = (t + i * 4) % 8;
                Vec3 side = norm(d.cross(UP)).scale(i == 0 ? .5 : -.5);
                puff(c, feet.add(d.scale(.5 - .09 * e)).add(side.scale(1 + .22 * e)).add(0, .15 + .05 * e, 0), .22F + .06F * e, .45F * barge * (1 - e / 8), i + 3, CHALK_D);
            }
        }

        BodyTrace.Limbs l = me ? null : BodyTrace.of(body);
        // One More: the chalk can't stay on. It comes off the arms in plates and drops straight down.
        if (held.surging() && l != null && c.soft()) for (int i = 0; i < 12; i++) {
            float o = (t * .045F + hash(3, i)) % 1, s = .035F + .035F * hash(4, i);
            int side = i & 1, turn = (int) (t * .045F + hash(3, i));
            Vec3 at = l.shoulder[side].lerp(l.hand[side], hash(5 + turn, i)).add((hash(6 + turn, i) - .5) * .3, -1.5 * o * o, (hash(7 + turn, i) - .5) * .3);
            Vec3[] m = frame(new Vec3(cos(i + t * .2F), .6, sin(i + t * .15F)), null);
            WorldwalkingShapes.quad(c, put(at, m, -s, 0, -s), put(at, m, s, 0, -s * .7), put(at, m, s * .8, 0, s), put(at, m, -s * .9, 0, s * .8), dim(c, CHALK), .95F * (1 - o), .95F * (1 - o), .95F * (1 - o), .95F * (1 - o));
        }
        // Buckled: what came down on them is still on their back.
        if (held.spent() && !me) for (int i = 0; i < 3; i++) {
            Vec3 back = l != null ? l.chest.lerp(l.spine, .4) : feet.add(0, .9, 0);
            float breathe = .02F * sin(t * .22F);
            slab(c, back.add(0, .3 + .115 * i + breathe, 0), UP.add(.06 * (i - 1), 0, .05 * i), null, .4 - .03 * i, .045, held.since(HeavyweightService.BUCKLED, c.partial) > 0 ? held.eased(HeavyweightService.BUCKLED, c.partial) : .9F);
        }
        // Light on their feet: chalk hangs where each heel was.
        float light = held.eased(HeavyweightService.LIGHT, c.partial);
        if (light > .02F && held.trail.size() > 3 && c.soft()) {
            List<Vec3> trail = List.copyOf(held.trail);
            int n = Math.min(9, trail.size());
            for (int s = -1; s <= 1; s += 2) {
                List<Vec3> pts = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    Vec3 a = trail.get(i), b = trail.get(Math.min(trail.size() - 1, i + 1)), d = a.subtract(b);
                    Vec3 side = d.horizontalDistanceSqr() < 1e-4 ? Vec3.ZERO : norm(d.cross(UP)).scale(.14 * s);
                    pts.add(a.add(side).add(0, .1, 0));
                }
                if (pts.getFirst().distanceTo(pts.getLast()) > .6) c.ribbon(pts.toArray(new Vec3[0]), .07F, dim(c, CHALK), .55F * light, 0);
            }
        }
    }
    private static float clear(Canvas c, Vec3 at, float near) { return smooth(near, near + 1, (float) at.distanceTo(c.camera())); }
}
