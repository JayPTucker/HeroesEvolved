package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.RedshiftRunPose;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.entity.client.SignalMesh;
import com.jayptucker.heroesevolved.entity.client.SignalmanRenderer;
import com.jayptucker.heroesevolved.entity.client.TrainRiders;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.signal.Aspect;
import com.jayptucker.heroesevolved.signal.HangingBlow;
import com.jayptucker.heroesevolved.signal.HungPayload;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalPose;
import com.jayptucker.heroesevolved.signal.SignalRig;
import com.jayptucker.heroesevolved.signal.SignalRig.Bone;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
import com.jayptucker.heroesevolved.signal.Steps;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TunnelArt.*;
import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;
import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * The Signalman's light, and all that hangs in it (docs/the-nine-fourteen.md; the sketches are tools/effect-sketches/signalman.js). One rule:
 * on red nothing arrives, on clear all of it does. So whatever is on its way is drawn as the thing itself, stopped and red: a hammer in the
 * air, a blow a hand from his coat, somebody a step ago; and it is teal while it comes home, and magenta as it lands, the three colours of
 * light that is late ({@code RedshiftShapes}). His body is {@link SignalmanRenderer}'s, the red of the hall {@code TunnelRed}'s.
 */
public final class SignalmanArt {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final float TAU = (float) (Math.PI * 2);
    private static final float[] WHITE = {1, .97F, .9F}, LEAD = rgb(0x6E6A62);
    /** How many of the steps left in the red are drawn as whole people: the nearest ones. */
    private static final int PEOPLE = 44;

    private SignalmanArt() {}

    /** Something that has just landed: where, which way it came, when, and how hard. */
    private record Landed(Vec3 at, Vec3 way, double when, float size, int seed) {}
    /** One of your own blows on its way home to him at last. */
    private record Homing(Vec3 at, double from, float size, int seed) {}
    private static final List<Landed> LANDED = new ArrayList<>();
    private static final List<Homing> HOMING = new ArrayList<>();
    private static HungPayload last = HungPayload.NOTHING;
    private static double lastNow;
    /** Where the blows that hang are, to know where one has come down. */
    private static final Map<Integer, Vec3> BLOWS = new HashMap<>();

    static boolean live() {
        return SignalmanEntity.client() != null || !HangingBlow.client().isEmpty() || HungPayload.now() != HungPayload.NOTHING && !empty(HungPayload.now()) || !LANDED.isEmpty() || !HOMING.isEmpty();
    }
    private static boolean empty(HungPayload p) { return p.steps().isEmpty() && p.hits().isEmpty() && p.caps().isEmpty() && p.carried().isEmpty(); }

    static void drawLive(Canvas c) {
        SignalmanEntity him = SignalmanEntity.client();
        if (him != null && (him.level() != c.level || him.distanceToSqr(c.camera()) > 110 * 110)) him = null;
        double now = c.now();
        HungPayload hung = HungPayload.now();
        if (c.solid()) news(c, him, hung, now);
        List<BodyCopies.Drawing> bodies = new ArrayList<>();
        if (him != null) his(c, him);
        blows(c, him, now, bodies);
        steps(c, hung, now, bodies);
        hits(c, him, hung, now);
        for (HungPayload.Cap cap : hung.caps()) cap(c, cap, now);
        people(c, hung, bodies);
        for (Landed l : LANDED) lands(c, l, (float) (now - l.when));
        // (All in one: only so many drawings of bodies are taken in a frame, and here a whole crowd of them can hang.)
        if (!bodies.isEmpty()) BodyCopies.figure((pose, buffers) -> { for (BodyCopies.Drawing d : bodies) d.draw(pose, buffers); });
    }

    /** What has come home since the last frame. */
    private static void news(Canvas c, @Nullable SignalmanEntity him, HungPayload hung, double now) {
        if (now < lastNow || now > lastNow + 60) { LANDED.clear(); HOMING.clear(); BLOWS.clear(); last = hung; }
        lastNow = now;
        LANDED.removeIf(l -> now - l.when > 18);
        if (last != hung) {
            for (Steps is : hung.steps()) for (Steps was : last.steps()) if (is.owner() == was.owner() && is.home() == was.home() && is.home() >= 0)
                for (int i = 0; i < is.steps().size(); i++) if (is.used(i) && !was.used(i)) {
                    double age = now - is.home();
                    Vec3 at = is.at(i, age);
                    LANDED.add(new Landed((at == null ? is.till() : at).add(0, 1, 0), is.way(i, age), now, .8F, i + is.owner()));
                }
            int n = 0;
            if (him != null) for (HungPayload.Hit was : last.hits()) if (!hung.hits().contains(was)) HOMING.add(new Homing(was.at(), now + Math.min(LANDS_FOR, .45 * n), was.size(), n++));
            for (HungPayload.Cap was : last.caps()) if (was.lit() >= 0 && now - was.lit() >= CAP_FUSE - 2 && hung.caps().stream().noneMatch(is -> is.at().distanceToSqr(was.at()) < .01))
                LANDED.add(new Landed(was.at().add(0, .3, 0), UP, now, 1.7F, (int) was.lit()));
            last = hung;
        }
        if (him == null) HOMING.clear();
        else {
            Vec3 body = him.getPosition(c.partial()).add(0, 2, 0);
            HOMING.removeIf(h -> { if (now - h.from < 3) return false; LANDED.add(new Landed(h.at.lerp(body, .55), body.subtract(h.at).normalize(), now, .45F + .5F * h.size, h.seed)); return true; });
        }
        Map<Integer, Vec3> there = new HashMap<>();
        for (HangingBlow b : HangingBlow.client()) if (b.level() == c.level && b.fallsAt() > 0) there.put(b.getId(), b.sent() && him != null ? him.getPosition(c.partial()).add(0, TALL, 0) : b.mark());
        BLOWS.forEach((id, at) -> { if (!there.containsKey(id)) LANDED.add(new Landed(at.add(0, .2, 0), UP, now, 1.5F, id)); });
        BLOWS.clear();
        BLOWS.putAll(there);
    }
    /** It arrives: magenta for a moment, and then it was only a blow, and stone. */
    private static void lands(Canvas c, Landed l, float e) {
        if (e < 0) return;
        if (l.way != UP) { RedshiftShapes.land(c, l.at, l.way, e, l.size, l.seed); return; }
        float k = Math.min(1, e / 10);
        if (c.glow() && k < 1) {
            c.ring(l.at, l.size * (.5F + 1.1F * AuroraShapes.easeOut(k)), .2F * (1 - k), HOT, .85F * (1 - k));
            c.glow(l.at.add(0, .3, 0), l.size * 1.3F, HOT, .7F * (1 - k) * (1 - k));
        }
        if (c.solid()) for (int i = 0; i < 12; i++) {
            double q = hash(l.seed, i) * TAU, out = l.size * .3 + e * (.05 + .1 * hash(l.seed, i + 20)), up = e * (.14 + .16 * hash(l.seed, i + 40)) - .019 * e * e;
            if (up < 0) continue;
            float s = (.03F + .04F * hash(l.seed, i + 60)) * Math.min(1, l.size);
            c.box(l.at.add(Math.cos(q) * out, up, Math.sin(q) * out), s, s * .6F, s, (float) (q + e * .3), e * .2F, 0, LEAD, 1);
        }
    }

    // ------------------------------------------------------------------ him and his lamp

    private static void his(Canvas c, SignalmanEntity him) {
        float partial = c.partial(), yaw = him.facing(partial);
        SignalPose p = SignalmanRenderer.pose(him, partial);
        Vec3 at = him.getPosition(partial);
        Map<Bone, GuyRig.Placed> bones = SignalRig.bones(p, him.clock(partial));
        Vec3 ahead = new Vec3(0, 0, 1).yRot((float) Math.toRadians(-yaw)), right = ahead.cross(UP).normalize(), lamp = SignalRig.world(at, yaw, bones, Bone.LAMP, 0, 0, 5);
        double t = him.drawn(partial);
        SignalAct act = him.act();
        // A cracked lamp isn't steady, and less so the longer he has had to hold it.
        float flick = (float) (1 - p.crack() * (.16 + .16 * Math.sin(c.now() % 24000 * 1.9) * Math.sin(c.now() % 24000 * .73 + 1)) * (him.part() == 3 ? 1.4 : 1)), bare = (float) p.bare();
        float red = (float) SignalPose.red(p.arm()), teal = (float) SignalPose.teal(p.arm()), red2 = p.two() ? (float) SignalPose.red(p.other()) : red, teal2 = p.two() ? (float) SignalPose.teal(p.other()) : teal;
        if (act.swings() && act != SignalAct.LETS_GO) red = teal = red2 = teal2 = 0;
        boolean split = p.two() && Math.abs(red - red2) + Math.abs(teal - teal2) > .2F;
        if (split) {
            shines(c, him, lamp, ahead.add(right.scale(.9)).normalize(), Math.max(red, teal) * flick, red > teal ? RED : TEAL, 1);
            shines(c, him, lamp, ahead.subtract(right.scale(.9)).normalize(), Math.max(red2, teal2) * flick, red2 > teal2 ? RED : TEAL, 2);
        } else if (Math.max(red, teal) > .02F) shines(c, him, lamp, ahead, Math.max(red, teal) * flick, red > teal ? RED : TEAL, 1);
        // With no glass before it, it is only a lamp, burning low; and with both of them knocked off, all of it.
        float low = (1 - Math.max(Math.max(red, teal), Math.max(red2, teal2))) * flick;
        if (c.soft()) {
            Radiance.lamp(c, lamp.add(ahead.scale(.5)), 7 + 9 * bare, mix(WARM, WHITE, bare), (.35F * low + 1.2F * bare) * flick, false, 0, 90);
            Radiance.glow(c, lamp, .7F + 1.9F * bare, mix(WARM, WHITE, bare), Math.min(1, .5F * low + .6F * bare), .5F, .05F, 91);
        }
        if (c.glow()) {
            if (bare > .02F) for (int i = 0; i < 7; i++) {
                double q = i * TAU / 7 + c.time() * .01;
                Radiance.rays(c, lamp, ahead.scale(.5).add(right.scale(Math.cos(q))).add(0, Math.sin(q), 0).normalize(), .2F, 3 + 2 * hash(5, i), .16F, WHITE, .3F * bare * flick, 3, .6F, i);
            }
            c.glow(lamp, .3F, mix(WARM, WHITE, bare), Math.min(1, .6F * low + bare));
        }
        // The glass before it, lit through: it is seen from the back of the hall which one it is.
        glass(c, lamp.add(right.scale(p.two() ? .09 : 0)), red, teal, flick);
        if (p.two()) glass(c, lamp.subtract(right.scale(.09)), red2, teal2, flick);
        if (p.crack() > .05 && c.glow()) for (int i = 0; i < 5; i++) {
            double q = i * TAU / 5 + .4;
            Vec3 from = lamp.add(right.scale(.05 * Math.cos(q))).add(0, .05 * Math.sin(q), 0), to = lamp.add(right.scale((.26 + .1 * hash(6, i)) * Math.cos(q + .3))).add(0, (.26 + .1 * hash(7, i)) * Math.sin(q + .3), 0);
            c.line(from, to, .02F, HOT, (float) p.crack() * flick, .2F);
        }
        rounds(c, him, at, yaw, bones, act, t);
        if (act == SignalAct.CRACKS || act == SignalAct.TAKES) breaks(c, act, t, lamp, at, right, ahead);
        if (act == SignalAct.KNEELS) under(c, him, at, yaw, bones, flick);
    }
    private static void glass(Canvas c, Vec3 at, float red, float teal, float flick) {
        float k = Math.max(red, teal) * flick;
        if (k <= .02F) return;
        float[] col = red > teal ? RED : TEAL;
        if (c.soft()) Radiance.glow(c, at, 1.15F, col, .95F * k, .7F, .04F, 92);
        if (c.glow()) { c.glow(at, .34F, mix(col, WHITE, .55F), k); c.glow(at, 1.6F, col, .3F * k); }
    }
    /** What comes out of the lamp through one glass: light on whatever is before him, and the air of the hall lit by it. */
    private static void shines(Canvas c, SignalmanEntity him, Vec3 lamp, Vec3 way, float k, float[] col, int seed) {
        if (k <= .02F) return;
        double floor = him.getY() + .06;
        if (c.soft()) Radiance.lamp(c, lamp.add(way.scale(.9)), 17, col, 1.25F * k, true, 0, 93 + seed);
        if (!c.glow()) return;
        Radiance.rays(c, lamp, way.add(0, -.12, 0).normalize(), .3F, 11, .42F, col, .3F * k, 5, .8F, 95 + seed);
        // On the floor: as far as the wall, brightest down the middle.
        double turn = Math.atan2(way.z, way.x), wide = .62, mz = middle(him);
        int n = 18;
        for (int i = 0; i < n; i++) {
            double q0 = turn - wide + 2 * wide * i / n, q1 = q0 + 2 * wide / n, f0 = far(lamp, q0, mz), f1 = far(lamp, q1, mz);
            float e0 = edge(i / (double) n), e1 = edge((i + 1) / (double) n);
            Vec3 a = round(lamp, q0, .8, floor), b = round(lamp, q1, .8, floor), d = round(lamp, q1, f1, floor), e = round(lamp, q0, f0, floor);
            c.tri(a, b, d, col, .34F * k * e0, .34F * k * e1, .34F * k * e1 * (float) (1 - f1 / 14));
            c.tri(a, d, e, col, .34F * k * e0, .34F * k * e1 * (float) (1 - f1 / 14), .34F * k * e0 * (float) (1 - f0 / 14));
        }
    }
    private static float edge(double u) { return (float) Math.sqrt(Math.max(0, 1 - Math.abs(u * 2 - 1))); }
    private static Vec3 round(Vec3 at, double way, double r, double y) { return new Vec3(at.x + Math.cos(way) * r, y, at.z + Math.sin(way) * r); }
    /** The middle of the hall, or of nowhere in particular in a film. */
    private static double middle(SignalmanEntity him) {
        BlockPos origin = Sealed.origin(him.level(), Tunnel.NAME);
        return origin == null ? Double.NaN : origin.getZ() - CZ + MZ;
    }
    private static double far(Vec3 from, double way, double mz) {
        double s = Math.sin(way), room = Double.isNaN(mz) || Math.abs(s) < 1e-3 ? 13 : (s > 0 ? mz + HALF - from.z : from.z - mz + HALF) / Math.abs(s);
        return Math.clamp(room, .9, 13);
    }

    /** Neck and knee: how high it comes is there to be seen before it does, all the way round, and then the arm goes along it. */
    private static void rounds(Canvas c, SignalmanEntity him, Vec3 at, float yaw, Map<Bone, GuyRig.Placed> bones, SignalAct act, double t) {
        if (act != SignalAct.NECK && act != SignalAct.KNEE) return;
        double high = act == SignalAct.NECK ? NECK_AT : KNEE_AT;
        float tell = (float) smooth(0, ROUND_TELL, t), goes = (float) Math.clamp((t - ROUND_TELL) / ROUND, 0, 1), gone = 1 - (float) smooth(ROUND_TELL + ROUND - 4, ROUND_TELL + ROUND, t);
        Vec3 mid = at.add(0, high, 0);
        if (c.soft()) {
            c.disc(mid, UP, (float) REACH * tell, RED, .06F * gone, .3F * gone);
            c.disc(at.add(0, .05, 0), UP, (float) REACH, RED, .05F * gone, .2F * tell * gone);
        }
        if (c.glow()) {
            c.ring(mid, (float) REACH, .08F, RED, .85F * Math.min(1, tell * 3) * gone);
            for (int i = 0; i < 24; i++) { Vec3 q = round(at, i * TAU / 24, REACH, at.y + high); c.line(q, q.with(net.minecraft.core.Direction.Axis.Y, at.y + .05), .025F, RED, .5F * tell * gone, .05F); }
        }
        if (goes <= 0 || goes >= 1 || c.solid()) return;
        Vec3 pin = SignalRig.world(at, yaw, bones, Bone.ARM, 0, 0, 0), tip = SignalRig.world(at, yaw, bones, Bone.ARM, 0, -44, 0);
        double now = spin(act, t);
        int n = 12;
        for (int i = 0; i < n; i++) {
            float q0 = (float) (spin(act, t - i * .45) - now), q1 = (float) (spin(act, t - (i + 1) * .45) - now), a0 = 1 - i / (float) n, a1 = 1 - (i + 1) / (float) n;
            Vec3 p0 = turned(pin.lerp(tip, .25), at, q0), p1 = turned(pin.lerp(tip, .25), at, q1), t0 = turned(tip, at, q0), t1 = turned(tip, at, q1);
            float[] col = mix(RED, HOT, a0 * a0);
            float k = c.soft() ? .55F : .5F;
            c.tri(p0, t0, t1, col, .1F * a0 * k, a0 * k, a1 * k);
            c.tri(p0, t1, p1, col, .1F * a0 * k, a1 * k, .1F * a1 * k);
        }
    }
    private static Vec3 turned(Vec3 p, Vec3 about, float by) { return about.add(p.subtract(about).yRot(-by)); }

    /** The other arm coming off its gantry; and, later, the glass of the lamp. */
    private static void breaks(Canvas c, SignalAct act, double t, Vec3 lamp, Vec3 at, Vec3 right, Vec3 ahead) {
        boolean cracks = act == SignalAct.CRACKS;
        double e = t - (cracks ? 12 : TAKES_IT);
        if (e < 0 || e > 34) return;
        Vec3 from = cracks ? lamp : at.add(right.scale(-.6)).add(0, 4.6, 0);
        if (c.solid()) for (int i = 0; i < 22; i++) {
            double q = hash(11, i) * TAU, up = e * (.1 + .16 * hash(12, i)) - .02 * e * e, out = e * (.04 + .1 * hash(13, i));
            Vec3 p = from.add(right.scale(Math.cos(q) * out)).add(ahead.scale((cracks ? .6 : 1) * Math.abs(Math.sin(q)) * out)).add(0, up, 0);
            if (p.y < at.y) p = new Vec3(p.x, at.y + .04, p.z);
            float s = .05F + .06F * hash(14, i);
            c.box(p, s, cracks ? .012F : s * .5F, s * .8F, (float) (q + e * .2), (float) (e * .3), 0, cracks ? i % 2 == 0 ? RED : TEAL : i % 3 == 0 ? BRASS : IRON, 1);
        }
        if (c.glow() && e < 12) { c.glow(from, 1.6F, cracks ? HOT : WARM, (float) (.9 * (1 - e / 12))); c.ring(from, ahead, (float) (.3 + .2 * e), .1F, 0, TAU, cracks ? HOT : WARM, (float) (.8 * (1 - e / 12))); }
    }

    /** The last of it: his arm, and under it a strip of floor where there is room for a hand. It is as bright as he is strong. */
    private static void under(Canvas c, SignalmanEntity him, Vec3 at, float yaw, Map<Bone, GuyRig.Placed> bones, float flick) {
        if (him.says() != Aspect.RED || c.solid()) return;
        Vec3 pin = SignalRig.world(at, yaw, bones, Bone.ARM, 0, 0, 0), tip = SignalRig.world(at, yaw, bones, Bone.ARM, 0, -46, 0), way = tip.subtract(pin).multiply(1, 0, 1).normalize(), side = way.cross(UP);
        float left = him.holds(), k = flick * (.35F + .65F * left);
        Vec3 a = pin.with(net.minecraft.core.Direction.Axis.Y, at.y + .06).subtract(way.scale(.2)), b = tip.with(net.minecraft.core.Direction.Axis.Y, at.y + .06).add(way.scale(.3));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 o = side.scale(s * UNDER * .6);
            float in = (c.soft() ? .4F : .3F) * k;
            c.tri(a, b, b.add(o), WARM, in, in, 0);
            c.tri(a, b.add(o), a.add(o), WARM, in, 0, 0);
            // Down from the arm to it, as thin as dust.
            if (c.glow()) { c.tri(pin, tip, b.add(o), WARM, .16F * k, .16F * k, 0); c.tri(pin, b.add(o), a.add(o), WARM, .16F * k, 0, 0); }
        }
        if (c.glow()) c.line(pin, tip, .05F + .05F * left, mix(HOT, WARM, left), .8F * k, .8F * k);
    }

    // ------------------------------------------------------------------ his blows, in the air

    private static void blows(Canvas c, @Nullable SignalmanEntity him, double now, List<BodyCopies.Drawing> bodies) {
        for (HangingBlow b : HangingBlow.client()) {
            if (b.level() != c.level || b.isRemoved()) continue;
            Vec3 mark = b.mark();
            double drop = b.fallsAt() > 0 ? Math.clamp((now - b.fallsAt()) / FALLS, 0, 1) : 0;
            drop *= drop;
            boolean red = him != null && him.red(west(him, mark));
            double age = b.tickCount + c.partial();
            // It fills as it comes: a little as it is swung, more as the arm goes down, and all of it as it lands.
            double full = drop > 0 ? .7 + .3 * drop : red ? him.says().red(west(him, mark)) ? .4 : .4 + .3 * Math.min(1, him.since(c.partial()) / GOES_DOWN) : .7 * Math.min(1, age / Math.max(1, b.warns()));
            if (!b.sent()) mark(c, mark, TAP, full, red ? RED : HOT);
            float held = red && drop == 0 ? 1 : .35F, shiver = (float) (b.left() < BREAKS ? .02 * Math.sin(age * 2.7) * (BREAKS - b.left()) : 0);
            Vec3 lean = new Vec3(0, 0, 1).yRot((float) Math.toRadians(-b.getYRot()));
            Vec3 head = mark.add(lean.scale(shiver)).add(0, b.weight() ? lerp(drop, 2.5, .42) : lerp(drop, 1.85, .2), 0);
            if (b.sent()) {
                through(c, mark.add(0, 1.15, 0), lean, now);
                if (drop > 0 && him != null) {
                    Vec3 over = him.getPosition(c.partial()).add(0, TALL + 1.9, 0);
                    through(c, over, lean, now);
                    head = over.add(0, -1.6 * drop, 0);
                } else head = head.add(0, .3, 0);
            }
            float[] tint = {lerp(held, .8F, 1), lerp(held, .72F, .42F), lerp(held, .7F, .4F)};
            if (b.weight()) weight(c, head, lean, tint, held, age); else hammer(c, head, lean, drop, tint, held, bodies);
            if (c.glow()) {
                c.glow(head, b.weight() ? 1.3F : .9F, RED, .4F * held);
                // Where it has been hit it lets the light out.
                for (int i = 0; i < (BREAKS - b.left()) * 3; i++) {
                    double q = hash(b.getId(), i) * TAU, v = hash(b.getId(), i + 9) - .5;
                    c.line(head, head.add(Math.cos(q) * .42, v * .8, Math.sin(q) * .42), .03F, HOT, .9F, .1F);
                }
            }
        }
    }
    private static boolean west(SignalmanEntity him, Vec3 at) {
        BlockPos origin = Sealed.origin(him.level(), Tunnel.NAME);
        return origin == null || at.x - (origin.getX() - MOUTH) < SEAM;
    }
    /** The hammer, at the end of its swing but for a yard, and the way it has come. */
    private static void hammer(Canvas c, Vec3 head, Vec3 lean, double drop, float[] tint, float held, List<BodyCopies.Drawing> bodies) {
        Vec3 way = lean.scale(.86).add(0, lerp(drop, -.36, -.62), 0).normalize(), grip = head.subtract(way.scale(2.3));
        if (c.solid()) {
            int light = LightTexture.pack(13, 0);
            Vec3 from = c.camera();
            bodies.add((pose, buffers) -> {
                pose.pushPose();
                pose.translate(grip.x - from.x, grip.y - from.y, grip.z - from.z);
                SignalMesh.alone(pose.last(), buffers, "hammer", SignalRig.hammer(Vec3.ZERO, way, 0), tint[0], tint[1], tint[2], 1, light);
                pose.popPose();
            });
            return;
        }
        // Over his shoulder and down: the light of it is still along there.
        Vec3 pivot = grip.subtract(way.scale(.9)).add(0, -.25, 0), arm = head.subtract(pivot), axis = lean.cross(UP);
        int n = 12;
        Vec3[] in = new Vec3[n + 1], out = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) { double q = i / (double) n * 1.9 * (1 - .8 * drop); out[i] = pivot.add(about(arm, axis, q)); in[i] = pivot.add(about(arm.scale(.62), axis, q)); }
        for (int i = 0; i < n; i++) {
            float a0 = (1 - i / (float) n) * held, a1 = (1 - (i + 1) / (float) n) * held, k = c.soft() ? .5F : .42F;
            c.tri(in[i], out[i], out[i + 1], RED, 0, k * a0 * a0, k * a1 * a1);
            c.tri(in[i], out[i + 1], in[i + 1], RED, 0, k * a1 * a1, 0);
        }
    }
    private static Vec3 about(Vec3 v, Vec3 axis, double q) { double cs = Math.cos(q), sn = Math.sin(q); return v.scale(cs).add(axis.cross(v).scale(sn)).add(axis.scale(axis.dot(v) * (1 - cs))); }
    /** A signal's counterweight, on its chain out of the dark. */
    private static void weight(Canvas c, Vec3 at, Vec3 lean, float[] tint, float held, double age) {
        float yaw = (float) Math.atan2(lean.x, lean.z) + .02F * Mth.sin((float) age * .1F);
        if (c.solid()) {
            float[] iron = mul(LEAD, tint), dark = mul(IRON_DARK, tint);
            for (int i = 0; i < 3; i++) c.box(at.add(0, -.22 + .24 * i, 0), .46F - .05F * i, .11F, .46F - .05F * i, yaw + i * .1F, 0, 0, i == 1 ? dark : iron, 1);
            c.box(at.add(0, .48, 0), .1F, .16F, .1F, yaw, 0, 0, mul(BRASS, tint), 1);
            for (int i = 0; i < 26; i++) c.box(at.add(0, .72 + i * .22, 0), i % 2 == 0 ? .075F : .02F, .13F, i % 2 == 0 ? .02F : .075F, yaw, 0, 0, dark, 1);
            return;
        }
        for (int i = 0; i < 4; i++) {
            Vec3 o = new Vec3(Math.cos(i * TAU / 4) * .4, .3, Math.sin(i * TAU / 4) * .4), p = at.add(o), q = at.add(new Vec3(-o.z, .3, o.x));
            c.tri(p, q, q.add(0, 2.4, 0), RED, .4F * held, .4F * held, 0);
            c.tri(p, q.add(0, 2.4, 0), p.add(0, 2.4, 0), RED, .4F * held, 0, 0);
        }
    }
    private static float[] mul(float[] a, float[] b) { return new float[] {a[0] * b[0], a[1] * b[1], a[2] * b[2]}; }
    /** A seam somebody has put under a blow, or over his head. */
    private static void through(Canvas c, Vec3 at, Vec3 along, double now) {
        if (c.solid()) return;
        WorldwalkingShapes.seam(c, WorldwalkingShapes.eye(c.camera(), at, along, UP, 2.2F, .7F, 1, 3), 1, (float) (now % 24000), 1, .2F, 3);
    }
    /** Where something is about to land: it fills exactly as it does. */
    private static void mark(Canvas c, Vec3 at, double r, double k, float[] col) {
        if (k <= 0) return;
        Vec3 p = at.add(0, .07, 0);
        if (c.soft()) { c.disc(p, UP, (float) r, mix(col, IRON_DARK, .6F), .34F, .5F); c.disc(p.add(0, .01, 0), UP, (float) (r * Math.min(1, k)), col, .4F, .62F); }
        if (c.glow()) c.ring(p.add(0, .02, 0), (float) r, .09F, col, .85F);
    }

    // ------------------------------------------------------------------ your own steps

    /** One image of somebody: where, which way, their stride, how red (-1) or teal (1), how much of it is there, and how far off it is. */
    private record Image(LivingEntity body, Vec3 at, float yaw, float phase, float h, float a, double far) {}

    private static void steps(Canvas c, HungPayload hung, double now, List<BodyCopies.Drawing> bodies) {
        List<Image> all = c.solid() ? new ArrayList<>() : List.of();
        for (Steps s : hung.steps()) {
            if (!(c.level.getEntity(s.owner()) instanceof LivingEntity body)) continue;
            double age = s.home() < 0 ? -1 : now - s.home();
            int n = s.steps().size();
            for (int i = 0; i < n; i++) {
                if (s.used(i)) continue;
                Steps.Step step = s.steps().get(i);
                Vec3 at = age < 0 ? step.at() : s.at(i, age);
                if (at == null) continue;
                Vec3 next = i + 1 < n ? s.steps().get(i + 1).at() : s.till();
                if (c.solid()) {
                    float yaw = step.yaw();
                    if (age >= 0) { Vec3 way = s.way(i, age); yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }
                    // (In the red they aren't quite still: a hair in a minute, like all the rest of it.)
                    float phase = step.stride() * 1.25F + (float) (age < 0 ? .04 * Math.sin((now + i * 40) % 24000 * .05) : age * 1.05);
                    all.add(new Image(body, at, yaw, phase, age < 0 ? -.4F : .95F, .95F, at.distanceToSqr(c.camera())));
                } else if (age < 0) {
                    way(c, step.at(), next, RED, .5F, .5F);
                    // (The hall is as red as they are: a little light about each of them, or they are lost in it.)
                    if (c.soft()) Radiance.glow(c, at.add(0, 1, 0), 1.25F, RED, .3F, .1F, .1F, 400 + i);
                }
                else {
                    // Behind each of them, red: they are going faster than the light of them can.
                    Vec3 tail = at.subtract(s.way(i, age).scale(2.2)), up = new Vec3(0, 1.7, 0), low = new Vec3(0, .1, 0);
                    float k = c.soft() ? .45F : .4F;
                    c.tri(at.add(low), at.add(up), tail.add(up), mix(TEAL, RED, .5F), k, k, 0);
                    c.tri(at.add(low), tail.add(up), tail.add(low), mix(TEAL, RED, .5F), k, 0, 0);
                    way(c, at, next, TEAL, .7F, .5F);
                }
            }
        }
        if (all.isEmpty()) return;
        all.sort(Comparator.comparingDouble(Image::far));
        float was = c.daylight;
        c.daylight = 1;
        for (Image i : all.size() > PEOPLE ? all.subList(0, PEOPLE) : all) {
            RedshiftRunPose.Stride stride = new RedshiftRunPose.Stride(.85F, i.phase, 0);
            BodyCopies.Drawing d = i.h < 0 ? RedshiftShapes.pale(c, i.body, i.at, i.yaw, stride, i.a, i.far < 24 * 24) : RedshiftShapes.drawn(c, i.body, i.at, i.yaw, stride, i.h, i.a, i.far < 24 * 24);
            if (d != null) bodies.add(d);
        }
        c.daylight = was;
    }
    /** The way they went, on the floor: that is the way they will come. */
    private static void way(Canvas c, Vec3 a, Vec3 b, float[] col, float k0, float k1) {
        Vec3 on = b.subtract(a).multiply(1, 0, 1);
        if (on.lengthSqr() < .01) return;
        Vec3 side = on.normalize().cross(UP).scale(c.soft() ? .4 : .07), up = new Vec3(0, .08, 0);
        float s = c.soft() ? .5F : 1;
        c.tri(a.add(side).add(up), b.add(side).add(up), b.subtract(side).add(up), col, k0 * s, k1 * s, k1 * s);
        c.tri(a.add(side).add(up), b.subtract(side).add(up), a.subtract(side).add(up), col, k0 * s, k1 * s, k0 * s);
    }

    // ------------------------------------------------------------------ what you have done to him, waiting

    private static void hits(Canvas c, @Nullable SignalmanEntity him, HungPayload hung, double now) {
        if (c.solid()) return;
        int i = 0;
        boolean many = hung.hits().size() > 26;
        for (HungPayload.Hit h : hung.hits()) {
            float size = h.size() * .62F;
            // A blow a hand from his coat, opened as far as it had got.
            if (!many || i % 3 == 0) RedshiftShapes.land(c, h.at(), h.way(), 1.6F + .25F * Mth.sin((float) (now % 24000) * .07F + i), size * .55F, 300 + i);
            if (c.glow()) { c.glow(h.at(), .12F + .12F * size, HOT, .75F); c.line(h.at().subtract(h.way().scale(1.3 + size)), h.at(), .05F + .04F * size, RED, 0, .8F); }
            i++;
        }
        if (him == null || !c.glow()) return;
        Vec3 body = him.getPosition(c.partial()).add(0, 2, 0);
        for (Homing h : HOMING) {
            double k = Math.clamp((now - h.from) / 3, 0, 1);
            Vec3 at = h.at.lerp(body, .55 * k * k), tail = at.subtract(body.subtract(h.at).normalize().scale(.6 + 1.2 * k));
            c.line(tail, at, .1F * h.size, mix(RED, TEAL, (float) k), .1F, 1);
            c.glow(at, .3F + .2F * h.size, mix(HOT, TEAL, (float) k), .9F);
        }
    }

    // ------------------------------------------------------------------ brass caps

    private static void cap(Canvas c, HungPayload.Cap cap, double now) {
        Vec3 at = cap.at().add(0, .34, 0);
        boolean lit = cap.lit() >= 0;
        double k = lit ? Math.clamp((now - cap.lit()) / CAP_FUSE, 0, 1) : 0;
        if (c.solid()) {
            for (int i = 0; i < 4; i++) c.box(at, .15F, .05F, .062F, i * TAU / 8, 0, 0, BRASS, 1);
            c.box(at.add(0, .05, 0), .07F, .025F, .07F, 0, 0, 0, CREAM, 1);
            // Two strips of lead hold it to the rail.
            for (int s = -1; s <= 1; s += 2) c.box(at.add(s * .19, -.06, 0), .03F, .012F, .13F, 0, 0, 0, LEAD, 1);
            return;
        }
        if (c.soft()) Radiance.glow(c, at.add(0, .06, 0), .5F + (float) k, lit ? HOT : WARM, lit ? .5F + .5F * (float) k : .28F, .4F, .05F, 70);
        if (!lit) { if (c.glow()) c.ring(cap.at().add(0, .08, 0), (float) CAP_NEAR, .035F, WARM, .3F); return; }
        mark(c, cap.at(), CAP, k, RED);
        if (c.glow()) for (int i = 0; i < 9; i++) {
            double q = hash((int) (now * 1.5), i) * TAU, r = .15 + .5 * hash((int) (now * 1.5) + 7, i);
            c.line(at, at.add(Math.cos(q) * r, .2 + .5 * hash(i, (int) now), Math.sin(q) * r), .025F, WARM, .95F, 0);
        }
    }

    // ------------------------------------------------------------------ the seven

    private static void people(Canvas c, HungPayload hung, List<BodyCopies.Drawing> bodies) {
        if (!c.solid() || hung.carried().isEmpty()) return;
        Vec3 eye = c.camera(), corner = corner();
        for (HungPayload.Carried who : hung.carried()) {
            TunnelGeometry.Aboard a = ABOARD.get(who.who());
            Vec3 at, forward, up;
            TrainRiders.Pose pose;
            if (who.by() >= 0) {
                if (!(c.level.getEntity(who.by()) instanceof Player p)) continue;
                // Over the left shoulder, face down behind them, their legs held in front.
                Vec3 on = Vec3.directionFromRotation(0, p.getPreciseBodyRotation(c.partial())), left = UP.cross(on);
                if (p == net.minecraft.client.Minecraft.getInstance().getCameraEntity() && net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson()) continue;
                float size = a.child() ? TrainRiders.SMALL : 1;
                up = on.scale(-.96).add(0, -.28, 0).normalize();
                forward = up.cross(left).normalize();
                if (forward.y > 0) forward = forward.scale(-1);
                at = p.getPosition(c.partial()).add(0, p.isCrouching() ? 1.3 : 1.52, 0).add(left.scale(.34)).subtract(up.scale(.72 * size));
                pose = TrainRiders.CARRIED;
            } else {
                if (corner == null) continue;
                // By the way out, looking back at the light.
                int n = who.who();
                at = corner.add(HALL + 1.6 + (n % 4) * 1.35, FEET, MZ + (n % 2 == 0 ? 5.7 : 6.5));
                forward = new Vec3(1, 0, -.12).normalize();
                up = UP;
                pose = TrainRiders.STANDS;
            }
            int light = Math.max(LightTexture.pack(8, 0), TrainRiders.light(c.level, at.add(0, 1, 0)));
            Vec3 feet = at, face = forward, over = up;
            bodies.add((poses, buffers) -> TrainRiders.draw(poses, buffers, eye, feet, face, over, 0, a.look(), a.child(), pose, light));
        }
    }
    private static float lerp(float k, float a, float b) { return a + (b - a) * k; }
    private static double lerp(double k, double a, double b) { return a + (b - a) * k; }
}
