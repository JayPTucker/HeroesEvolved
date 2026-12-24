package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Breach in a fall that would hurt (the user, December 2026: "if they are falling to be able to open a breach under them to save
 * themselves"). A door tears open under their feet, they drop into it, and they walk out of another on the ground: the ledge or
 * roof they look at, else the ground right under them, else (lava, the void) the nearest safe ground or the last they stood on.
 *
 * <p>It has to work the one time it matters, so it asks for nothing: no cooldown, no level past Breach's own, and only what stamina
 * there is. The fall is cushioned from the key press, so a body that reaches the ground before its door does lands soft too.
 * A hop, a short drop or a look up at the sky is not this: that is {@link Doors#leap}, which throws them on at the speed they fell.
 */
public final class Falls {
    /** Ticks from the tear opening under them to going through it: long enough to be seen, short enough for any fall. */
    static final int THROUGH = 2;
    /** What it costs when there is that much; looking higher than this is a leap; and how far down it looks for ground. */
    static final int COST = 10, UP = -15, DEEP = 512;
    /** The eye comes out of the far door over this many ticks ({@code BreachWalkClient}). */
    static final int SETTLE = 6;

    private record Stood(ServerPlayer p, ServerLevel level, Vec3 at) {}
    private static final Map<UUID, Stood> STOOD = new HashMap<>();

    /** On the way through: the door is open under them and the other one is waiting. */
    static final class Catch extends VibeMoves.Busy {
        final Vec3 to;
        Catch(ServerPlayer p, Vec3 to) { super(p); this.to = to; }
        @Override protected boolean tick() {
            if (age < THROUGH) return true;
            Vec3 way = StyleHits.level(p);
            VibeBreaches.slip(p, to, way.scale(.26), -SETTLE);
            VibeMoves.sound(p, to, ModSounds.VIBE_SHUT.get(), .7F, 1.25F);
            StyleMotion.cushion(p, 20);
            VibeMoves.pose(p, ArmPose.VIBE_LAND, 14);
            return false;
        }
        @Override protected boolean loose() { return true; }
    }

    private Falls() {}

    /** Whether they are on their way down to something that will hurt. */
    static boolean falling(ServerPlayer p) {
        if (!Press.airborne(p) || p.isFallFlying() || p.getAbilities().flying || p.isNoGravity() || VibeMoves.pace(p).y > -.1) return false;
        if (p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING) || p.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)) return false;
        HitResult under = under(p);
        if (under.getType() == HitResult.Type.MISS) return true;
        if (p.level().getFluidState(BlockPos.containing(under.getLocation().subtract(0, .05, 0))).is(FluidTags.WATER)) return false;
        double safe = p.getAttribute(Attributes.SAFE_FALL_DISTANCE) == null ? 3 : p.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        return p.fallDistance + p.getY() - under.getLocation().y > safe + .5
                || p.level().getFluidState(BlockPos.containing(under.getLocation().subtract(0, .05, 0))).is(FluidTags.LAVA);
    }
    private static HitResult under(ServerPlayer p) {
        Vec3 feet = p.position().add(0, .1, 0);
        double deep = Math.min(DEEP, Math.max(1, feet.y - p.level().getMinBuildHeight()));
        return p.level().clip(new ClipContext(feet, feet.subtract(0, deep, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
    }

    /** The Breach key in a fall, before any cost or cooldown. False leaves the press to be a leap, or whatever else it was. */
    static boolean save(ServerPlayer p) {
        if (Casts.running(p, Catch.class) != null) return true;
        if (!falling(p) || !VibeBreaches.canOpen(p) || !VibeService.ready(p) || !VibeBreaches.breachWorld(p.serverLevel())) return false;
        Vec3 looked = looked(p);
        if (looked == null && p.getXRot() < UP) return false;
        Vec3 to = looked != null ? looked : ground(p);
        if (to == null) return false;
        PlayerEnergyService.consumeUpTo(p, COST);
        StyleMotion.cushion(p, 80);
        VibeMoves.pose(p, ArmPose.VIBE_LEAP, 16);
        Vec3 pace = VibeMoves.pace(p), way = StyleHits.level(p);
        // Where their feet will be when it takes them, never under the floor.
        double low = Math.max(under(p).getLocation().y + .08, p.getY() + pace.y * (THROUGH + .5));
        Vec3 in = new Vec3(p.getX() + pace.x * THROUGH, Math.min(p.getY() - .2, low), p.getZ() + pace.z * THROUGH);
        Doors.quick(p, in, new Vec3(0, -1, 0), to.subtract(way.scale(.55)).add(0, p.getBbHeight() * .5 + .15, 0), way, 1.5);
        Casts.start(new Catch(p, to));
        com.jayptucker.heroesevolved.progression.MasteryService.markPowerUse(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID);
        return true;
    }

    /** The top of something they look at, near enough for a door and safe to stand on. */
    private static Vec3 looked(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(VibeBreaches.aimRange(p))), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP ? stand(p, hit.getLocation()) : null;
    }
    private static Vec3 ground(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        HitResult under = under(p);
        if (under.getType() == HitResult.Type.BLOCK) {
            Vec3 right = stand(p, under.getLocation());
            if (right != null) return right;
            var near = BreachGround.nearest(p, level, under.getLocation(), spot -> p.getYRot(), null);
            if (near != null) return near.feet();
        }
        Stood stood = STOOD.get(p.getUUID());
        return stood == null || stood.p != p || stood.level != level ? null : stand(p, stood.at);
    }
    private static Vec3 stand(ServerPlayer p, Vec3 at) {
        Vec3 on = at.add(0, .01, 0);
        return VibeBreaches.standsAt(p, on) ? on : null;
    }

    /** Remembers the last safe ground under them: where a fall into nothing brings them back to. */
    static void walk(ServerPlayer p) {
        if (!p.onGround() || p.tickCount % 5 != 0) return;
        Stood was = STOOD.get(p.getUUID());
        if (was != null && was.p == p && was.level == p.level() && was.at.distanceToSqr(p.position()) < .5 || !SpaceTimeService.safe(p, p.position())) return;
        if (VibeBreaches.standsAt(p, p.position().add(0, .01, 0))) STOOD.put(p.getUUID(), new Stood(p, p.serverLevel(), p.position()));
    }

    static void forget(ServerPlayer p) { STOOD.remove(p.getUUID()); }
    static void clear() { STOOD.clear(); }
}
