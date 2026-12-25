package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.*;

/** How a Duplicator gets about, outside the tree: they climb on themselves. A Leg-Up, a Ladder, a Bridge, and Leapfrog. */
public final class GettingAround {
    public static final int LADDER = 3, BRIDGE = 6, LEAPFROG = 10;
    /** The ladder goes up as fast as anybody runs on the flat. */
    public static final double CLIMB = .28;
    /** How soon after landing a jump counts as in time. */
    private static final int IN_TIME = 5;

    private static final class Mover { Vec3 last; int leaps, landed, run; long legUp = -1000, bridge = -1000; boolean ground, climbs; }
    private static final Map<UUID, Mover> MOVERS = new HashMap<>();

    private GettingAround() {}

    private static Mover of(ServerPlayer p) { return MOVERS.computeIfAbsent(p.getUUID(), id -> new Mover()); }
    private static boolean may(ServerPlayer p) { return wields(p) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && PowerRules.canAct(p); }

    /** Leg-Up: a double tap of Jump. One makes a step of its hands, throws them up six blocks, and folds up after them. */
    public static boolean legUp(ServerPlayer p) {
        Mover m = of(p);
        long now = Reserve.now(p);
        Vec3 ground = StepOut.ground(p, p.position());
        if (!may(p) || now - m.legUp < 24 || p.getY() - ground.y > 2.4 || p.isInWaterOrBubble()) return false;
        if (!OverexertionService.drain(p, 4)) return false;
        m.legUp = now;
        Vec3 way = p.getKnownMovement().multiply(1, 0, 1);
        guest(p, ground.add(StyleHits.level(p).scale(.35)), p.position().add(StyleHits.level(p).scale(.2)).add(0, 2.4, 0), 0, ArmPose.DUP_LEG_UP, 15, 0);
        mine(p, ArmPose.DUP_STEP_UP, 14);
        Casts.launch(p, new Vec3(way.x * 1.2, LEG_UP, way.z * 1.2));
        show(p, Piece.DUP_FAN, ground.add(0, .1, 0), ground.add(0, 1.1, 0), .8, null, fan(1, 1, 3));
        sound(p, ground, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 1.2F);
        // It does the same for a friend who jumps beside them.
        for (LivingEntity f : Casts.friends(p, p.position(), 2.4, false)) if (Selves.whose(f) == null && !f.isPassenger()) {
            guest(p, f.position().add(.3, 0, 0), f.position().add(0, 2.4, 0), 0, ArmPose.DUP_LEG_UP, 15, 0);
            if (f instanceof ServerPlayer friend) Casts.launch(friend, new Vec3(way.x, LEG_UP, way.z)); else { StyleMotion.push(f, new Vec3(way.x, LEG_UP, way.z)); }
        }
        return true;
    }

    /** Ladder: their own client carries them up, and says when it starts and stops. */
    public static void climb(ServerPlayer p, boolean on) {
        Mover m = of(p);
        m.climbs = on && may(p) && level(p) >= LADDER && wall(p);
        flag(p, CLIMBING, m.climbs);
        if (m.climbs) sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, .8F, 1.2F);
        else com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.DUP_LADDER);
    }
    private static boolean wall(ServerPlayer p) {
        Vec3 way = StyleHits.level(p);
        for (double up : new double[]{.2, 1, 1.7}) for (Direction d : Direction.Plane.HORIZONTAL) {
            if (way.dot(Vec3.atLowerCornerOf(d.getNormal())) < .3) continue;
            BlockPos at = BlockPos.containing(p.getX() + d.getStepX() * .75, p.getY() + up, p.getZ() + d.getStepZ() * .75);
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty()) return true;
        }
        return false;
    }

    static void tick(MinecraftServer server) {
        for (Reserve.Pool pool : FullHouse.HOUSE.pools()) {
            ServerPlayer p = pool.player;
            Mover m = of(p);
            Vec3 at = p.position(), went = m.last == null ? Vec3.ZERO : at.subtract(m.last);
            m.last = at;
            if (m.climbs) {
                p.resetFallDistance();
                if (!may(p) || !wall(p) && !p.onGround() && Reserve.now(p) % 4 == 0 || !OverexertionService.drain(p, .3)) climb(p, false);
                else if (Reserve.now(p) % 10 == 0) { mine(p, ArmPose.DUP_LADDER, 16); sound(p, at, SoundEvents.LADDER_STEP, .5F, 1.2F); }
            }
            boolean runs = may(p) && p.isSprinting() && went.horizontalDistance() > .12;
            m.run = runs ? m.run + 1 : 0;
            if (!runs && p.onGround()) m.leaps = 0;
            if (p.onGround() && !m.ground) m.landed = 0; else m.landed++;
            m.ground = p.onGround();
            if (runs && p.onGround() && level(p) >= BRIDGE && Reserve.now(p) >= m.bridge) bridge(p, m, went.multiply(1, 0, 1).normalize());
        }
    }

    /** Bridge: a gap in front of them and somewhere to get to on the other side, four blocks for each of them. */
    private static void bridge(ServerPlayer p, Mover m, Vec3 way) {
        Vec3 at = p.position();
        if (!gap(p, at.add(way.scale(1.1))) || !gap(p, at.add(way.scale(1.9)))) return;
        double most = BRIDGE_EACH * Math.max(2, Selves.of(p).limit()) + 1;
        for (double d = 2.4; d <= most; d += .5) {
            Vec3 over = at.add(way.scale(d));
            // Something in the way at their own height: this isn't a gap, it is a wall.
            if (!p.level().noCollision(p, p.getBoundingBox().move(way.scale(d)).move(0, .7, 0))) return;
            Vec3 ground = StepOut.ground(p, over.add(0, .8, 0));
            if (Math.abs(ground.y - at.y) > 1.05 || p.level().getFluidState(BlockPos.containing(ground.subtract(0, .1, 0))).isEmpty() && p.level().getBlockState(BlockPos.containing(ground.subtract(0, .1, 0))).isAir()) continue;
            if (!OverexertionService.drain(p, 5)) return;
            m.bridge = Reserve.now(p) + BRIDGE_LASTS - 20;
            Vec3 from = at.add(way.scale(.2)), to = new Vec3(over.x, Math.max(at.y, ground.y), over.z).add(way.scale(.3));
            PaperSolids.add(p.level(), p.getId(), from, to, BRIDGE_LASTS);
            Told.bridge(p, from, to, BRIDGE_LASTS);
            sound(p, at, SoundEvents.BOOK_PAGE_TURN, 1.4F, .9F);
            return;
        }
    }
    private static boolean gap(ServerPlayer p, Vec3 at) {
        return p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())).expandTowards(0, -2.2, 0)) && p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position())));
    }

    /** Leapfrog: a jump in time at a sprint goes over their own back, and each leap is longer than the last. */
    static void jumped(ServerPlayer p) {
        Mover m = of(p);
        if (!may(p) || level(p) < LEAPFROG || m.run < 8 || m.landed > IN_TIME && m.leaps > 0 || m.leaps >= 3) { if (m.landed > IN_TIME) m.leaps = 0; return; }
        // The first one is any jump out of a good run; the rest have to be in time.
        if (m.leaps == 0 && m.run < 14 || !OverexertionService.drain(p, 2)) return;
        int k = m.leaps++;
        Vec3 way = StyleHits.level(p), at = p.position();
        guest(p, at.add(way.scale(1.25)), at.add(way.scale(1.35)), 0, ArmPose.DUP_BENT, 13, 0);
        mine(p, ArmPose.DUP_VAULT, 16);
        after(p, 1, () -> Casts.launch(p, way.scale(.62 + .2 * k).add(0, .5 + .08 * k, 0)));
        sound(p, at, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 1.2F + .2F * k);
        show(p, Piece.DUP_FAN, at.add(way.scale(1.25)).add(0, .9, 0), at.add(way.scale(1.25)).add(0, 1.9, 0), .55, null, fan(k + 1, 3, 3));
    }

    static void forget(ServerPlayer p) { MOVERS.remove(p.getUUID()); }
    static void clear() { MOVERS.clear(); PaperSolids.clear(); }
}
