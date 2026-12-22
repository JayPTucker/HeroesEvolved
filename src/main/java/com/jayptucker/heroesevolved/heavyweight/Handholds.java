package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Handholds: jump at a wall and go on into it, and it is climbed like a ladder, by punching fingers into it. The holds
 * stay for a while, and whoever comes after can use them. Read by both sides ({@code LivingEntity.onClimbable}): the
 * client moves the body, the server decides it was no fall.
 */
public final class Handholds {
    /** One hold: a point on a wall's face, and which way it faces. */
    public record Hold(Vec3 at, Vec3 out, long until) {}
    /** Set by the client: whether a body there is a Heavyweight's. */
    public static Predicate<Player> clientClimbs = p -> false;
    /** The holds a side knows about. */
    private static final List<Hold> SERVER = new ArrayList<>(), CLIENT = new ArrayList<>();
    /** Who was on a wall a moment ago: near its top there is nothing at their head any more. */
    private static final Map<Player, Integer> ON = java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<UUID, Vec3> LAST = new java.util.HashMap<>();
    static final double APART = .95;
    private Handholds() {}

    public static boolean climbs(LivingEntity body) {
        if (!(body instanceof Player p) || p.isSpectator() || p.getAbilities().flying || p.isPassenger() || p.isFallFlying() || p.isInWater() || p.onGround()) return false;
        Level level = p.level();
        List<Hold> holds = level.isClientSide ? CLIENT : SERVER;
        long now = level.getGameTime();
        for (Hold h : holds) if (h.until > now && h.at.distanceToSqr(p.getX(), Mth.clamp(h.at.y, p.getY() - .3, p.getY() + p.getBbHeight()), p.getZ()) < .85 * .85) return true;
        if (!(p instanceof ServerPlayer s ? NewPowers.wields(s, NewPowers.HEAVYWEIGHT) && !Weights.WEIGHTS.spent(s) : level.isClientSide && clientClimbs.test(p))) return false;
        Integer was = ON.get(p);
        boolean already = was != null && p.tickCount - was < 4;
        if (!already && !p.horizontalCollision) return false;
        // At first there has to be wall in front of the face, so a step or a fence is still only jumped.
        Direction wall = wall(p, already ? .1 : 1.1);
        if (wall == null) return false;
        ON.put(p, p.tickCount);
        return true;
    }
    /** The side of {@code p} that has something solid against it, {@code up} from their feet. */
    static Direction wall(Player p, double up) {
        AABB box = p.getBoundingBox();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            AABB beside = new AABB(box.minX + .08, box.minY + up, box.minZ + .08, box.maxX - .08, box.minY + up + .5, box.maxZ - .08).move(d.getStepX() * .3, 0, d.getStepZ() * .3);
            if (p.level().getBlockCollisions(p, beside).iterator().hasNext()) return d;
        }
        return null;
    }
    static boolean on(Player p) { Integer was = ON.get(p); return was != null && p.tickCount - was < 4 && !p.onGround(); }

    /** The server's tick for a Heavyweight: a new hold for every reach, and what climbing costs. */
    static void tick(ServerPlayer p) {
        boolean on = climbs(p) && on(p);
        HeavyweightService.flag(p, HeavyweightService.CLIMB, on);
        if (!on) { LAST.remove(p.getUUID()); return; }
        p.resetFallDistance();
        OverexertionService.drain(p, .06);
        Direction wall = wall(p, .1);
        if (wall == null) return;
        Vec3 out = Vec3.atLowerCornerOf(wall.getOpposite().getNormal());
        Vec3 last = LAST.get(p.getUUID()), at = p.position();
        if (last != null && last.distanceTo(at) < APART) return;
        LAST.put(p.getUUID(), at);
        int side = (int) Math.floor(at.y / APART) & 1;
        Vec3 hold = at.add(0, 1.75, 0).subtract(out.scale(.3)).add(new Vec3(-out.z, 0, out.x).scale(side == 0 ? .26 : -.26));
        SERVER.removeIf(h -> h.until <= p.level().getGameTime() || h.at.distanceToSqr(hold) < .2);
        SERVER.add(new Hold(hold, out, p.level().getGameTime() + HeavyweightGeometry.HOLDS_STAY));
        HeavyweightService.show(p, Piece.HEAVY_HOLDS, hold, hold.add(out), 1, null, HeavyweightGeometry.HOLDS_STAY);
        BlockPos cell = BlockPos.containing(hold.subtract(out.scale(.4)));
        HeavyweightService.sound(p, hold, p.level().getBlockState(cell).getSoundType().getHitSound(), .8F, .6F);
        HeavyweightService.sound(p, hold, SoundEvents.PLAYER_ATTACK_WEAK, .4F, .7F);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_CLIMB, 30);
    }
    /** What the client was told of. */
    public static void known(Hold hold, long now) { CLIENT.removeIf(h -> h.until <= now || h.at.distanceToSqr(hold.at) < .04); CLIENT.add(hold); if (CLIENT.size() > 400) CLIENT.remove(0); }
    public static List<Hold> known() { return CLIENT; }
    public static void forgetKnown() { CLIENT.clear(); }
    static void forget(ServerPlayer p) { ON.remove(p); LAST.remove(p.getUUID()); }
    static void clear() { SERVER.clear(); ON.clear(); LAST.clear(); }
}
