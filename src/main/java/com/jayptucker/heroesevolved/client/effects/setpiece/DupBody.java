package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.DuplicationClient;
import com.jayptucker.heroesevolved.client.DuplicationPoses;
import com.jayptucker.heroesevolved.client.effects.setpiece.DupCrowd.Row;
import com.jayptucker.heroesevolved.duplication.DupGeometry;
import com.jayptucker.heroesevolved.duplication.DuplicationService;
import com.jayptucker.heroesevolved.duplication.GettingAround;
import com.jayptucker.heroesevolved.duplication.PaperSolids;
import com.jayptucker.heroesevolved.entity.client.ShapeDecoyRenderer;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.render.FightingStylePoseRenderer;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.DupCrowd.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.DupShapes.*;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.snap;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.yaw;

/**
 * What a Duplicator looks like all the time: whoever is still folded in peeking out behind them like the pages of a closed
 * book, the crowd of a Full House, the two who won't go back together after it, the one under their feet on a wall, and
 * the backs they cross a gap on. All of it is behind every one of them alike: nothing here says which one they are in.
 */
final class DupBody {
    private static final double FAR = 64 * 64, PAGES = 34 * 34;
    /** When each of a crowd opened out, by whose crowd it is. */
    private static final Map<Integer, double[]> CROWDS = new HashMap<>();

    private DupBody() {}

    static boolean live() {
        var level = Minecraft.getInstance().level;
        return level != null && (ClientReserves.any("duplication") || !PaperSolids.all(level).isEmpty());
    }

    static void drawLive(Canvas c) {
        for (PaperSolids.Bridge b : PaperSolids.all(c.level)) bridge(c, b);
        CROWDS.keySet().removeIf(id -> ClientReserves.get(id, "duplication") == null);
        for (Held h : ClientReserves.drawn("duplication")) {
            if (!(c.level.getEntity(h.entity) instanceof AbstractClientPlayer who) || !who.isAlive() || who.isSpectator() || who.isInvisible() || who.position().distanceToSqr(c.camera()) > FAR) continue;
            if (c.solid()) {
                pages(c, h, who, who);
                shadows(c, h, who);
                for (ShapeDecoy d : DuplicationClient.bodies(h.entity)) {
                    edgeOn(c, d);
                    if (!ShapeDecoyRenderer.opening(d, c.partial) && DuplicationClient.thinned(d.getId(), c.partial) < .3F && DuplicationClient.eyes() != d.getId() && ShapeDecoyRenderer.standIn(d) instanceof AbstractClientPlayer body) {
                        ShapeDecoyRenderer.sync(d, body);
                        pages(c, h, d, body);
                    }
                }
                crowd(c, h, who);
                beside(c, h, who);
                ladder(c, h, who);
            }
            shields(c, h, who);
            if (who == Minecraft.getInstance().player) told(c, h, who);
        }
    }

    /** One Each: an Aurora's field round one of them is round all of them, each in a small one of their own. */
    private static void shields(Canvas c, Held h, AbstractClientPlayer who) {
        float on = h.eased(DuplicationService.SHIELDED, c.partial);
        if (c.solid() || on < .02F) return;
        var over = new java.util.ArrayList<LivingEntity>(DuplicationClient.bodies(h.entity));
        over.add(who);
        for (LivingEntity one : over)
            AuroraShapes.corona(c, one.getPosition(c.partial).add(0, .1, 0), 1.45F, c.time() + one.getId() * 7, AuroraShapes.dome().rise(AuroraShapes.easeOut(on)).alpha(on * (one == who && ConjureArt.self(who) ? .4F : .8F)));
    }

    // ---- Those still folded in

    /** Whether a sheet can stand behind them: not when they are lying, riding, flying, or turning head over heels. */
    private static boolean upright(AbstractClientPlayer who) {
        return !who.isSleeping() && !who.isFallFlying() && !who.isVisuallySwimming() && !who.isPassenger() && FightingStylePoseRenderer.turn(who) == null && !ConjureArt.self(who);
    }
    private static void pages(Canvas c, Held h, LivingEntity on, AbstractClientPlayer who) {
        if (h.surging() || h.spent() || h.shown < .05F || !upright(who) || on.position().distanceToSqr(c.camera()) > PAGES) return;
        Vec3 at = on.getPosition(c.partial);
        int n = Mth.ceil(h.shown - .05F), all = Math.round(h.capacity);
        // At the last Level, whatever they reach for more arms than two reach for.
        double reach = all >= 4 ? Math.sin(Math.PI * unit(who.getAttackAnim(c.partial))) : 0;
        boolean idle = who.walkAnimation.speed(c.partial) < .05F && ClientArmPoseState.get(who.getId()) == null && !who.isCrouching();
        double time = (c.level.getGameTime() % 24000) + (double) c.partial;
        for (int i = n; i >= 1; i--) {
            double show = unit(h.shown - i + 1), breathing = 1 + .05 * Math.sin(time * .07 + i * 1.3);
            // Each of them turns a moment after the one in front of it.
            float yaw = DuplicationClient.facedYaw(on, 1.6F * i, c.partial);
            Vec3 way = Vec3.directionFromRotation(0, yaw), side = right(way);
            boolean looks = all >= 3 && i == 1 && idle;
            int page = i;
            Consumer<PlayerModel<?>> like = DuplicationPoses.like(who, c.partial), posing = m -> {
                like.accept(m);
                if (looks) { m.head.yRot = 2.3F + .25F * (float) Math.sin(time * .021); m.hat.yRot = m.head.yRot; }
                if (reach > 0) {
                    var arm = who.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? m.rightArm : m.leftArm;
                    arm.zRot += (float) (reach * .34 * page) * (arm == m.rightArm ? 1 : -1);
                    arm.xRot -= (float) (reach * .1 * page);
                    m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
                }
            };
            stand(c, who, at.add(side.scale((.085 * i * breathing + (looks ? .05 : 0) + .03 * reach) * show)).add(way.scale(-.17 - .05 * i)), yaw, posing).whole(.05).edge(1);
        }
    }

    /** From the second growth they throw a shadow for each of them still folded in, fanned out on the side away from the light. */
    private static void shadows(Canvas c, Held h, AbstractClientPlayer who) {
        if (h.capacity < 2 || h.surging() || h.shown < .05F || !who.onGround() || ConjureArt.self(who) && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        // The sun goes over from east to west, and the moon after it.
        double sun = c.level.getSunAngle(c.partial), high = Math.abs(Math.cos(sun)), west = Math.sin(sun) * (Math.cos(sun) < 0 ? -1 : 1);
        Vec3 at = who.getPosition(c.partial).add(0, .004, 0);
        int n = Mth.ceil(h.shown - .05F);
        for (int i = 0; i < n; i++) {
            double a = (west < 0 ? Math.PI : 0) + (i - (n - 1) / 2.0) * .62 + .3, show = unit(h.shown - i);
            DupCrowd.shade(c, at.add(0, .001 * i, 0), new Vec3(Math.cos(a), 0, Math.sin(a)).scale((1.5 + 1.1 * (1 - high)) * show), .19, .42 * show);
        }
    }
    /** One of theirs who has turned edge on to the eye to be out of the way: the cream edge they were cut out with, up both sides. */
    private static void edgeOn(Canvas c, ShapeDecoy d) {
        float thin = DuplicationClient.thinned(d.getId(), c.partial);
        if (thin < .3F || DuplicationClient.eyes() == d.getId()) return;
        Vec3 at = d.getPosition(c.partial), eye = flat(c.camera().subtract(at)), side = right(eye).scale(.03), near = eye.scale(.02), up = new Vec3(0, (d.getBbHeight() + .06) * unit((thin - .3) / .5), 0);
        float[] cream = mix(CREAM, CREAM_D, .2F + .8F * (1 - c.daylight));
        for (int s = -1; s <= 1; s += 2) {
            Vec3 a = at.add(near).add(side.scale(s)), b = at.add(near).add(side.scale(s * 1.7));
            quad(c, a, b, b.add(up), a.add(up), cream, 1, 1, 1, 1);
        }
    }

    // ---- A Full House

    private static void crowd(Canvas c, Held h, AbstractClientPlayer who) {
        int n = Math.round(h.away);
        double[] born = CROWDS.get(h.entity);
        if (n <= 0 && born == null) return;
        if (n <= 0 || !h.surging()) { CROWDS.remove(h.entity); return; }
        double now = c.level.getGameTime() + (double) c.partial;
        if (born == null) CROWDS.put(h.entity, born = new double[DupGeometry.CROWD]);
        Vec3 at = who.getPosition(c.partial);
        for (int i = 0; i < born.length; i++) {
            if (i >= n) { born[i] = 0; continue; }
            if (born[i] == 0) born[i] = now + (i % 4) * .8;
            double open = (now - born[i]) / 5;
            // In step, and a little behind: each stands where they were a moment ago.
            Vec3 lag = Vec3.ZERO;
            int ago = 1 + i % 4;
            if (h.trail.size() > ago) { int k = 0; for (Vec3 was : h.trail) if (k++ == ago) { lag = was.subtract(at); break; } }
            if (lag.lengthSqr() > 9) lag = Vec3.ZERO;
            Vec3 spot = DupArt.grounded(c, at.add(lag).add(DupGeometry.house(i, now)));
            if (spot.distanceToSqr(c.camera()) < .8) continue;
            var one = filled(c, who, spot, DuplicationClient.facedYaw(who, ago, c.partial), DuplicationPoses.like(who, c.partial), open, OUT);
            // Whoever would be standing in the way of the eye is only an edge.
            if (spot.add(0, 1.4, 0).distanceToSqr(c.camera()) < 3.2) one.whole(.05).edge(1);
        }
    }

    /** Two of them who won't line up: the other half a step to the side, jolting, and pleats between them that won't shut. */
    private static void beside(Canvas c, Held h, AbstractClientPlayer who) {
        float k = h.eased(DuplicationService.BESIDE_YOURSELF, c.partial);
        if (k <= .02F || ConjureArt.self(who)) return;
        double time = (c.level.getGameTime() % 24000) + (double) c.partial;
        int beat = (int) (time / 3);
        double jolt = (Canvas.hash(beat, 3) - .5) * .16 * unit(1 - (time / 3 - beat) * 1.4);
        float yaw = DuplicationClient.facedYaw(who, 3, c.partial);
        Vec3 at = who.getPosition(c.partial), way = Vec3.directionFromRotation(0, yaw), side = right(way), there = at.add(side.scale((.46 + jolt) * k)).add(way.scale((-.12 + jolt * .6) * k));
        stand(c, who, there, yaw + 9 * jolt * 8, DuplicationPoses.like(who, c.partial)).whole(1).edge(.6).halo(HOME.c(), HOME.d(), .8 * k);
        bellows(c, at.add(side.scale(.12)).add(way.scale(-.05)), there.subtract(side.scale(.12)).add(way.scale(-.05)), k);
    }

    // ---- Under their feet

    /** On a wall: the one below climbs over the top, and then they do, and there is always somebody to stand on. */
    private static void ladder(Canvas c, Held h, AbstractClientPlayer who) {
        float k = h.eased(DuplicationService.CLIMBING, c.partial);
        if (k <= .02F) return;
        double turn = 3.6 / GettingAround.CLIMB, u = (h.since(DuplicationService.CLIMBING, c.partial) % turn) / turn * 2, up = u < 1 ? -1.8 + 3.6 * u : 1.8 - 3.6 * (u - 1), out = u < 1 ? Math.sin(Math.PI * u) : 0;
        float yaw = Mth.rotLerp(c.partial, who.yBodyRotO, who.yBodyRot);
        Vec3 way = Vec3.directionFromRotation(0, yaw), at = who.getPosition(c.partial).add(0, up, 0).add(way.scale(-.42 * out)).add(right(way).scale(.62 * out));
        filled(c, who, at, yaw, DuplicationPoses.doing(who, ArmPose.DUP_LADDER, h.since(DuplicationService.CLIMBING, c.partial) + 5, 0, 0, false), k, h.flag(DuplicationService.CLIMBING) ? OUT : HOME);
    }

    /** Their own backs over a gap: each lies with its hands on the ankles of the one before. */
    private static void bridge(Canvas c, PaperSolids.Bridge b) {
        double now = c.level.getGameTime() + (double) c.partial, far = b.from().distanceTo(b.to()), there = b.out(now) * far, left = b.start() + b.ticks() - now;
        if (b.from().distanceToSqr(c.camera()) > FAR * 2) return;
        Vec3 way = b.to().subtract(b.from()).scale(1 / Math.max(.1, far));
        int n = Math.max(1, (int) Math.round(far / 1.75));
        if (!c.solid()) return;
        if (!(c.level.getEntity(b.owner()) instanceof AbstractClientPlayer who)) return;
        double each = far / n;
        for (int i = 0; i < n; i++) {
            double open = unit((there - i * each) / each), shut = unit((8 - left - (n - 1 - i) * .4) / 6);
            if (open <= 0 || shut >= 1) continue;
            // Face down, head toward the far side: lying, they are drawn from the feet up.
            Vec3 at = b.from().add(way.scale(i * each)).add(0, -.16, 0);
            double dip = 0;
            for (var over : c.level.players()) { Vec3 p = over.getPosition(c.partial); if (Math.abs(p.y - b.from().y) < .8) dip = Math.max(dip, .12 * Math.exp(-p.subtract(at.add(way.scale(each * .5))).horizontalDistanceSqr())); }
            stand(c, who, at.add(0, -dip, 0), yaw(way), m -> {
                m.rightArm.xRot = m.leftArm.xRot = -2.95F;
                m.rightLeg.xRot = .05F; m.leftLeg.xRot = -.05F;
                m.head.xRot = -.6F;
                m.hat.copyFrom(m.head); m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
            }).whole(open < 1 || shut > 0 ? Math.max(.05, snap(open) * (1 - unit(shut * 2))) : 1).wide(1 - smooth(.5, 1, shut)).edge(Math.max(1 - open, unit(shut * 3))).halo(shut > 0 ? HOME.c() : OUT.c(), shut > 0 ? HOME.d() : OUT.d(), Math.max(1 - open, unit(shut * 3))).tipped(Math.PI / 2, 0);
        }
    }

    // ---- Only for them to see

    /** What they do goes out to the others along the ground, and so does what they are about to tell one of them. */
    private static void told(Canvas c, Held h, AbstractClientPlayer who) {
        Vec3 at = who.getPosition(c.partial);
        float t = DuplicationClient.struck(c.partial);
        if (t < 9 && !h.surging()) for (ShapeDecoy d : DuplicationClient.bodies(h.entity)) {
            Vec3 to = d.getPosition(c.partial);
            if (to.distanceToSqr(at) < 18 * 18) strip(c, DupArt.grounded(c, at), DupArt.grounded(c, to), t / 2.5, (t - 3) / 5, OUT, .08);
        }
        float k = h.eased(DuplicationService.POINTING, c.partial);
        if (k <= .02F) return;
        Vec3 eye = who.getEyePosition(c.partial), aim = who.getViewVector(c.partial);
        Vec3 spot = c.level.clip(new ClipContext(eye, eye.add(aim.scale(62)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, who)).getLocation();
        LivingEntity mark = null;
        double least = eye.distanceToSqr(spot);
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(eye, spot).inflate(1), e -> e != who && e.isAlive() && !(e instanceof ShapeDecoy d && d.ownerId() == who.getId())))
            if (e.getBoundingBox().inflate(.6).clip(eye, spot).isPresent() && e.distanceToSqr(eye) < least) { least = e.distanceToSqr(eye); mark = e; }
        Vec3 to = DupArt.grounded(c, mark == null ? spot : mark.getPosition(c.partial)), way = flat(to.subtract(at));
        strip(c, DupArt.grounded(c, at).add(way.scale(.5)), to, k, 0, OUT, .12);
        feet(c, to, way, k, OUT, .9);
    }
}
