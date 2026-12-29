package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.overgrowth.BeforeYouKnowIt;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.item.RedSignalLampItem;
import com.jayptucker.heroesevolved.network.RoadPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Being a runner. There is no key and no setting: whoever sprints gathers speed over the ground, keeps it through wide
 * turns and loses half of it on a sharp one, and lays their road as they go ({@link Road}). Everything is read from where
 * the server really saw them, so a road is never somewhere they weren't. The speed itself is one modifier on their own
 * running, so they steer as they always do; the walls and the water are the ones Superspeed runs on
 * ({@code speed/SpeedMovement.runner}).
 */
public final class Run {
    public static final ResourceLocation STRIDE = id("redshift_stride"), RUNNER = id("redshift_runner"), WATER = id("redshift_water_run");
    private static final ResourceLocation STEP = id("redshift_step");
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }
    /** Ticks after the last sprinting step that a runner still counts as running (a jump, a clipped corner). */
    private static final int COASTS = 5;

    static final class Runner {
        ServerPlayer p;
        Road road;
        /** Times a sprint: 1 is nobody special. */
        double pace = 1, straight, ran, phase;
        /** The way they are going (smoothed), the line they have been running, and where they were. */
        Vec3 way = Vec3.ZERO, line = Vec3.ZERO, last;
        /** Ticks since they ran, since they moved, since a corner; how fast they went, blocks a tick. */
        int quiet = 100, still, corner = 100, stopped;
        double speed;
        double imageAt = -100;
        boolean draining, wasRunning;
        /** Ticks left for the body to catch up with where a pass laid the road to. */
        int catching;
        /** Until when something else is laying their road (Horizon, a climb): a second line laid from the body, a tick behind, would fold it back over itself. */
        long laid;
        /** How many ticks they have been going along beside a wall, off the ground (Banking). */
        int banked;
        /** With the Red Signal Lamp on them (item/RedSignalLampItem): what they had when they last ran, and what of it waits for them until when. */
        boolean lamp;
        double had = 1, kept = 1;
        long keptTill;
        /** Until when a pass's own speed holds without sprinting. */
        long carried;
    }
    private static final Map<UUID, Runner> RUNNERS = new HashMap<>();

    private Run() {}

    static Runner of(ServerPlayer p) {
        Runner r = RUNNERS.get(p.getUUID());
        if (r == null || r.p != p) {
            r = new Runner();
            r.p = p; r.last = p.position(); r.road = new Road(p);
            RUNNERS.put(p.getUUID(), r);
        }
        return r;
    }
    /** The road they are on now, or null for somebody who has never run. */
    static Road road(ServerPlayer p) { Runner r = RUNNERS.get(p.getUUID()); return r != null && r.p == p ? r.road : null; }
    /** Its images don't start for home yet. */
    static java.util.List<Road> roads() { return RUNNERS.isEmpty() ? java.util.List.of() : RUNNERS.values().stream().map(r -> r.road).filter(java.util.Objects::nonNull).toList(); }
    static void linger(ServerPlayer p) { Runner r = RUNNERS.get(p.getUUID()); if (r != null && r.p == p) r.quiet = Math.min(r.quiet, COASTS + 1); }
    static int out(ServerPlayer p) { Road road = road(p); return road == null ? 0 : road.images.size(); }
    /** How near flat out they are, 0 to 1. */
    static double share(ServerPlayer p) { Runner r = of(p); double top = top(level(p)); return Math.clamp((r.pace - 1) / (top - 1), 0, 1); }
    static double speed(ServerPlayer p) { return of(p).speed; }
    /** The way they are running, or facing when they aren't. */
    static Vec3 way(ServerPlayer p) { Vec3 w = of(p).way.multiply(1, 0, 1); return w.lengthSqr() < .01 || of(p).quiet > 12 ? StyleHits.level(p) : w.normalize(); }
    static boolean running(ServerPlayer p) { return of(p).quiet <= COASTS && of(p).pace > 1.12; }
    static boolean flatOut(ServerPlayer p) { return running(p) && share(p) >= FLAT_OUT; }
    static double straight(ServerPlayer p) { return of(p).straight; }

    /** Speed handed to them by a swing or a pass: never less than they had. */
    static void quicken(ServerPlayer p, double share) {
        Runner r = of(p);
        double top = top(level(p));
        r.pace = Math.min(top, Math.max(r.pace, 1 + (top - 1) * share));
        r.carried = Reserve.now(p) + 12; r.quiet = 0;
        stride(p, r);
    }
    /** Amplification's: at top speed from the first step, for as long as it holds. */
    public static void tuned(ServerPlayer p) { if (p.isSprinting()) quicken(p, 1); }
    static void gain(ServerPlayer p, double share) { quicken(p, Math.min(1, share(p) + share)); }

    // ---- The road

    /** A pass laid this much of its path: the road follows the path itself. */
    static void feed(Pass pass, double a, double b) {
        Runner r = of(pass.p);
        if (r.road.points.isEmpty()) start(r, pass.path.at(a));
        int n = Math.max(1, (int) Math.ceil((b - a) / .6));
        for (int i = 1; i <= n; i++) {
            double s = a + (b - a) * i / n;
            Vec3 way = pass.path.way(s);
            r.phase += RedshiftGeometry.stride((b - a) / n);
            r.road.step(pass.path.at(s), RedshiftGeometry.yaw(way), (float) r.phase, 1, false);
            if (way.lengthSqr() > 0) r.way = way;
            if (r.road.length() - r.imageAt >= spacing(pass.p)) leave(pass.p);
            BeforeYouKnowIt.ran(pass.p, r.road, r.road.end());
        }
        r.last = pass.path.at(b);
        r.catching = 6;
        r.quiet = 0; r.still = 0;
    }
    /** The road was just laid as far as {@code at} by a move that isn't a {@link Pass}. */
    static void laid(ServerPlayer p, Vec3 at, Vec3 way) {
        Runner r = of(p);
        r.last = at; r.way = way; r.catching = 6; r.quiet = 0; r.still = 0;
        r.laid = Reserve.now(p) + 1;
        BeforeYouKnowIt.ran(p, r.road, at);
    }
    private static double spacing(ServerPlayer p) { return IMAGES.surging(p) ? SPACING * 2 : SPACING; }
    private static void start(Runner r, Vec3 at) {
        r.road.step(at, r.p.yBodyRot, (float) r.phase, (float) share(r.p), false);
        r.imageAt = r.road.length() - spacing(r.p) + 1;
    }

    /** A late image left where the road ends now: every four blocks of a run, and one for a pass, a dodge or a lap. */
    static Road.Image leave(ServerPlayer p) {
        Runner r = of(p);
        // Held light isn't earned by running in it.
        if (Casts.running(p, SlowLight.class) != null) { r.imageAt = r.road.length(); return null; }
        if (r.road.points.isEmpty()) r.road.step(p.position(), p.yBodyRot, (float) r.phase, .5F, false);
        Road.Image i = r.road.leave(0, (float) (.55 + .45 * share(p)));
        r.imageAt = r.road.length();
        if (p.isOnFire() && flatOut(p)) RedshiftNodes.outOfTheFire(p, i);
        trim(p, r);
        return i;
    }
    /** An image where they stood, even with one close behind it: a dodge's, a lap's. */
    static Road.Image extra(ServerPlayer p) {
        Runner r = of(p);
        return r.road.images.isEmpty() || r.road.length() - r.road.images.getLast().s > .8 ? leave(p) : r.road.images.getLast();
    }

    private static void trim(ServerPlayer p, Runner r) {
        int most = IMAGES.surging(p) ? MOST : (int) IMAGES.capacity(p);
        while (r.road.images.size() > most) lose(r.road.images.removeFirst());
        if (!r.road.images.isEmpty()) r.road.trim(Math.max(r.road.images.getFirst().s - 1.6, r.road.length() - LONGEST));
    }
    private static void lose(Road.Image i) { if (i.light != null) i.light.discard(); }

    /** Takes the road out of their hands for its light to come down; they start another where they stand. */
    static Road take(ServerPlayer p) {
        Runner r = of(p);
        Road road = r.road;
        r.road = new Road(p);
        r.imageAt = -100;
        return road;
    }
    /** Lets it go: nothing comes of it. */
    static void drop(ServerPlayer p) {
        Road road = take(p);
        road.dark();
        if (!road.empty()) road.gone();
    }

    // ---- Each tick

    static void tick(ServerPlayer p) {
        Runner r = of(p);
        Vec3 at = p.position(), moved = at.subtract(r.last);
        boolean pass = Casts.running(p, Pass.class) != null || Reserve.now(p) <= r.laid, spent = IMAGES.spent(p);
        if (pass) { r.speed = 1.5; carry(p, r); return; }
        // A pass lays the road ahead of the body, which gets there a tick or two later: that is not turning back.
        if (r.catching > 0) {
            r.catching--;
            if (moved.horizontalDistanceSqr() > .01 && moved.dot(r.way) < 0 && moved.lengthSqr() < 49) { r.quiet = 0; carry(p, r); return; }
            r.catching = 0;
        }
        double flat = moved.horizontalDistance();
        boolean jumped = moved.lengthSqr() > 49;
        r.speed = jumped ? r.speed : flat;
        boolean able = p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.isSwimming()
                && !p.isInLava() && !spent && PowerRules.canAct(p) && !p.isShiftKeyDown()
                // (Somebody a film runs along a street runs like anybody.)
                && !com.jayptucker.heroesevolved.cutscene.CutsceneGuard.watching(p);
        long now = Reserve.now(p);
        Direction wall = able && level(p) >= Bank.LEVEL && r.pace > 1.3 ? Bank.seen(p, moved) : null;
        bank(p, r, wall, moved);
        boolean sprint = able && (p.isSprinting() || now < r.carried || r.banked >= 2);
        double top = top(level(p));
        if (sprint && flat > .02) {
            r.quiet = 0;
            Vec3 dir = new Vec3(moved.x / flat, 0, moved.z / flat);
            if (r.keptTill > 0) again(p, r, dir, now);
            if (!jumped) turned(p, r, dir);
            r.pace = Math.min(top, r.pace + flat / GATHER * (top - 1) * ground(p));
            r.had = r.pace;
            r.straight += flat;
            r.phase += RedshiftGeometry.stride(flat);
        } else if (++r.quiet > COASTS) { r.pace = 1; r.straight = 0; }
        else if (flat < .02) r.pace = 1 + (r.pace - 1) * .7;
        drag(p, r);
        r.still = flat < .04 ? r.still + 1 : 0;
        r.corner++;

        lay(p, r, at, moved, flat, sprint, jumped);
        r.last = at;
        boolean running = running(p);
        if (p.tickCount % 5 == 0) r.lamp = RedSignalLampItem.answers(p);
        if (r.wasRunning && !running) { stopped(p, r); keep(p, r, now); }
        r.wasRunning = running;
        carry(p, r);
    }

    /** Riding a wall: leaning out from it, and still at a run. */
    private static void bank(ServerPlayer p, Runner r, Direction wall, Vec3 moved) {
        r.banked = wall == null ? 0 : r.banked + 1;
        boolean on = r.banked >= 2, right = on && moved.x * wall.getStepZ() - moved.z * wall.getStepX() > 0;
        if (r.banked == 2) sound(p, p.position(), RedshiftSounds.SCUFF, .6F, 1.3F);
        flag(p, BANK_RIGHT, right);
        flag(p, BANK_LEFT, on && !right);
        if (on) p.resetFallDistance();
    }

    private static void turned(ServerPlayer p, Runner r, Vec3 dir) {
        double dot = r.way.lengthSqr() < .01 ? 1 : r.way.normalize().dot(dir);
        if (dot < .55 && r.corner > 6 && r.pace > 1.2) {
            r.corner = 0;
            Vec3 was = r.way.normalize();
            if (!(has(p, "lean_in") && beside(p))) {
                r.pace = 1 + (r.pace - 1) * .5;
                sound(p, p.position(), RedshiftSounds.SCUFF, .5F, .8F);
            }
            Wake.turned(p, was);
            r.way = dir;
        } else r.way = r.way.scale(.6).add(dir.scale(.4));
        r.line = r.line.scale(.9).add(dir.scale(.1));
        if (r.line.lengthSqr() < .01 || r.line.normalize().dot(dir) < .93) { r.straight *= .6; r.line = dir; }
    }
    /** Something solid to lean on within reach of a hand. */
    static boolean beside(ServerPlayer p) {
        for (double y : new double[]{.6, 1.3}) for (int i = 0; i < 8; i++) {
            BlockPos at = BlockPos.containing(p.position().add(Math.cos(i * Math.PI / 4) * 1.5, y, Math.sin(i * Math.PI / 4) * 1.5));
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty()) return true;
        }
        return false;
    }

    /** How fast this ground gathers speed: paths, rails and ice in half the distance. */
    private static double ground(ServerPlayer p) {
        BlockPos on = BlockPos.containing(p.getX(), p.getY() - .2, p.getZ());
        BlockState under = p.level().getBlockState(on);
        return under.is(Blocks.DIRT_PATH) || under.is(BlockTags.ICE) || p.level().getBlockState(p.blockPosition()).is(BlockTags.RAILS) ? 2 : 1;
    }
    /** Deep water, soul sand, powder snow and webs drag at every step. */
    private static void drag(ServerPlayer p, Runner r) {
        if (r.pace <= 1.01) return;
        BlockState in = p.level().getBlockState(p.blockPosition()), under = p.level().getBlockState(p.getOnPos());
        if (p.isInWater() && p.getFluidHeight(net.minecraft.tags.FluidTags.WATER) > .4 || in.is(Blocks.COBWEB) || in.is(Blocks.POWDER_SNOW) || in.is(Blocks.SWEET_BERRY_BUSH)
                || under.is(Blocks.SOUL_SAND) || under.is(Blocks.HONEY_BLOCK)) r.pace = 1 + (r.pace - 1) * .82;
    }

    private static void lay(ServerPlayer p, Runner r, Vec3 at, Vec3 moved, double flat, boolean sprint, boolean jumped) {
        Road road = r.road;
        boolean slow = Casts.running(p, SlowLight.class) != null, going = sprint && r.pace > 1.08;
        if (road.points.isEmpty()) {
            if (!going) return;
            start(r, r.last);
        }
        float yaw = flat > .05 ? RedshiftGeometry.yaw(moved) : p.yBodyRot;
        road.step(at, yaw, (float) r.phase, (float) share(p), jumped);
        if (going && road.length() - r.imageAt >= spacing(p)) leave(p);
        if (going && flat > .05) BeforeYouKnowIt.ran(p, road, at);
        if (road.images.isEmpty() && !going && !slow) { if (r.quiet > 20) drop(p); return; }
        trim(p, r);
        if (slow) return;
        // Left alone, they come home one at a time, softly, and hurt nobody.
        int linger = has(p, "old_light") ? 1200 : p.serverLevel().isRainingAt(p.blockPosition()) ? LINGER / 2 : LINGER;
        if (r.quiet > linger && (r.quiet - linger) % SOFT_EVERY == 0 && !road.images.isEmpty()) {
            lose(road.images.removeFirst());
            sound(p, p.position(), RedshiftSounds.HOME, .25F, 1.5F);
            com.jayptucker.heroesevolved.entropy.Stripped.home(p, false);
            if (road.images.isEmpty()) { road.trim(road.length() - 1); }
        }
        // Rain breaks a long road up: its far end goes first.
        if (r.quiet == 0 && road.images.size() > 2 && p.tickCount % 60 == 0 && p.serverLevel().isRainingAt(p.blockPosition()) && !IMAGES.surging(p)) lose(road.images.removeFirst());
        if (p.tickCount % 2 == 0) road.sync(RoadPayload.LIVE, 0);
    }

    /** They let go of Forward: until Dead Stop opens that alone brings the light home, at half its weight. */
    private static void stopped(ServerPlayer p, Runner r) {
        r.ran = 0;
        flag(p, LOADED, false);
        if (level(p) < 3 && !r.road.images.isEmpty() && !IMAGES.surging(p)) Arrival.start(p, Arrival.Kind.STOP, .5, BEHIND, null);
    }

    /** On red nothing arrives, and nothing leaves: they stand still, and what they had stands behind them. */
    private static void keep(ServerPlayer p, Runner r, long now) {
        if (!r.lamp || r.had <= 1.12 || !able(p)) return;
        r.kept = r.had;
        r.keptTill = now + RedSignalLampItem.KEEPS;
        RedSignalLampItem.burns(RedSignalLampItem.on(p), p.level(), RedSignalLampItem.KEEPS);
        sound(p, p.position(), RedshiftSounds.HOME, .7F, .6F);
    }
    /** They are off again, whichever way: as fast as they came, if it is still there. */
    private static void again(ServerPlayer p, Runner r, Vec3 dir, long now) {
        boolean there = r.lamp && now <= r.keptTill;
        r.keptTill = 0;
        RedSignalLampItem.burns(RedSignalLampItem.on(p), p.level(), 0);
        if (!there || r.kept <= r.pace) return;
        r.pace = Math.min(top(level(p)), r.kept);
        r.way = r.line = dir;
        r.corner = 0;
        sound(p, p.position(), RedshiftSounds.READY, .8F, 1.3F);
    }
    private static boolean able(ServerPlayer p) { return p.isAlive() && PowerRules.canAct(p) && !p.isPassenger() && !IMAGES.spent(p); }

    /** What running does to a body: its speed, its step, what holds it up, what it costs, and the Starbow closing. */
    private static void carry(ServerPlayer p, Runner r) {
        boolean running = running(p), flat = flatOut(p), free = IMAGES.surging(p) || Casts.running(p, SlowLight.class) != null || Casts.running(p, Pass.class) != null;
        stride(p, r);
        flag(p, RUNNING, running && share(p) > .12);
        flag(p, FLAT, flat);
        if (running && r.pace > 1.5) {
            StyleMotion.cushion(p, 14);
            if (r.speed > .01) SpeedService.easeHunger(p, r.speed);
        }
        if (flat != r.draining || flat && free) {
            r.draining = flat && !free;
            if (r.draining) StaminaDrain.start(p, "redshift_run", PowerBalance.drain("redshift_run", 3), false, () -> r.pace = 1);
            else StaminaDrain.stop(p, "redshift_run");
        }
        if (flat) {
            if (r.ran < 20 && (r.ran += r.speed) >= 20 && has(p, "running_start")) { flag(p, LOADED, true); sound(p, p.position(), RedshiftSounds.READY, .5F, 1.4F); }
            r.stopped = 0;
            if (out(p) >= IMAGES.capacity(p)) {
                boolean was = IMAGES.ready(p);
                IMAGES.glow(p, r.speed / (has(p, "wide_bow") ? STARBOW / 2 : STARBOW));
                if (!was && IMAGES.ready(p)) { say(p, "redshift.heroesevolved.starbow"); sound(p, p.position(), RedshiftSounds.READY, 1, .8F); }
            }
        } else if (++r.stopped > (has(p, "wide_bow") ? 200 : 20)) IMAGES.glow(p, -.012);
    }

    private static void stride(ServerPlayer p, Runner r) {
        double more = running(p) ? Math.round((r.pace - 1) * 4) / 4.0 : 0;
        if (more > 0 && r.lamp) more = (1 + more) * RedSignalLampItem.FASTER - 1;
        set(p, Attributes.MOVEMENT_SPEED, STRIDE, more, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p, Attributes.STEP_HEIGHT, STEP, more > .2 ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        SpeedService.syncMarker(p, RUNNER, more > .4);
        SpeedService.syncMarker(p, WATER, more > .4 && level(p) >= 3);
    }
    private static void set(ServerPlayer p, net.minecraft.core.Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation how) {
        var a = p.getAttribute(attribute);
        if (a == null) return;
        var was = a.getModifier(id);
        if (was != null && Math.abs(was.amount() - amount) < 1e-3 || was == null && amount == 0) return;
        if (was != null) a.removeModifier(id);
        if (amount != 0) a.addTransientModifier(new AttributeModifier(id, amount, how));
    }

    /** Dead still: no speed left in the body at all. */
    static void halt(ServerPlayer p) {
        Runner r = of(p);
        bank(p, r, null, Vec3.ZERO);
        // Stopped as of now: their light starts waiting from here. It isn't light that has been left alone.
        r.keptTill = 0;
        r.pace = 1; r.quiet = 21; r.straight = 0; r.ran = 0; r.wasRunning = false; r.carried = 0;
        p.setSprinting(false);
        com.jayptucker.heroesevolved.combat.PowerCombos.still(p);
        stride(p, r);
        carry(p, r);
    }

    static void forget(ServerPlayer p) {
        Runner r = RUNNERS.remove(p.getUUID());
        if (r == null) return;
        r.road.dark();
        if (!r.road.empty()) r.road.gone();
        StaminaDrain.stop(p, "redshift_run");
        for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.STEP_HEIGHT)) {
            var i = p.getAttribute(a);
            if (i != null) for (ResourceLocation id : List.of(STRIDE, STEP, RUNNER, WATER)) i.removeModifier(id);
        }
    }
    static void clear() { RUNNERS.clear(); }
}
